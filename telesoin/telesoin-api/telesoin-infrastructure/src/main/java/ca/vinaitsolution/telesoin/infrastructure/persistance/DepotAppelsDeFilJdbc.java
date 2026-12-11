package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.communication.echanges.AppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.DepotAppelsDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.EtatDeLAppelDeFil;
import ca.vinaitsolution.telesoin.domain.communication.echanges.EtatDeLInvite;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Appels lancés depuis les fils d'échanges (ADR-0182, Liquibase 224) : la session — état, présents, depuis quand — se
 * range en entier à chaque geste. Rien n'y est enregistré de la voix ni de l'image.
 */
@Repository
public class DepotAppelsDeFilJdbc implements DepotAppelsDeFil {

    private static final String APPELS = "select identifiant, etablissement, fil_id, lance_par, lance_le, avec_video, "
            + "etat, debute_le, termine_le from appel_de_fil where etablissement = :etab ";

    private static final Upsert APPEL = Upsert.dans("appel_de_fil").colonne("identifiant", ":id")
            .colonne("etablissement", ":etab").colonne("fil_id", ":fil").colonne("lance_par", ":par")
            .colonne("lance_le", ":le").colonne("avec_video", ":video").colonne("etat", ":etat")
            .colonne("debute_le", ":debut").colonne("termine_le", ":fin").surLaCle("identifiant")
            .remplacer("etat", "debute_le", "termine_le");
    private static final Upsert INVITE = Upsert.dans("invite_a_un_appel_de_fil").colonne("appel_id", ":appel")
            .colonne("compte", ":compte").colonne("etablissement", ":etab").colonne("etat", ":etat")
            .colonne("rejoint_le", ":rejoint").colonne("parti_le", ":parti").surLaCle("appel_id", "compte")
            .remplacer("etat", "rejoint_le", "parti_le");

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotAppelsDeFilJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public void enregistrer(AppelDeFil appel) {
        AppelDeFil.Lancement lancement = appel.lancement();
        jdbc.update(dialecte.upsert(APPEL),
                new MapSqlParameterSource("id", lancement.identifiant())
                        .addValue("etab", lancement.etablissement().code()).addValue("fil", lancement.fil())
                        .addValue("par", lancement.lancePar()).addValue("le", utc(lancement.lanceLe()))
                        .addValue("video", lancement.avecVideo()).addValue("etat", appel.etat().name())
                        .addValue("debut", appel.debuteLe().map(DepotAppelsDeFilJdbc::utc).orElse(null))
                        .addValue("fin", appel.termineLe().map(DepotAppelsDeFilJdbc::utc).orElse(null)));
        for (AppelDeFil.Invite invite : appel.invites()) {
            jdbc.update(dialecte.upsert(INVITE),
                    new MapSqlParameterSource("appel", lancement.identifiant()).addValue("compte", invite.compte())
                            .addValue("etab", lancement.etablissement().code()).addValue("etat", invite.etat().name())
                            .addValue("rejoint", invite.rejointLe().map(DepotAppelsDeFilJdbc::utc).orElse(null))
                            .addValue("parti", invite.partiLe().map(DepotAppelsDeFilJdbc::utc).orElse(null)));
        }
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<AppelDeFil> appel(ContexteAutorisation contexte, UUID identifiant) {
        return appels(contexte, APPELS + "and identifiant = :id", etab(contexte).addValue("id", identifiant))
                .stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<AppelDeFil> appelsVivants(ContexteAutorisation contexte, List<UUID> fils) {
        if (fils.isEmpty()) {
            return List.of();
        }
        return appels(contexte, APPELS + "and fil_id in (:fils) and etat in ('SONNE', 'EN_COURS') order by lance_le",
                etab(contexte).addValue("fils", fils));
    }

    private record Ligne(AppelDeFil.Lancement lancement, EtatDeLAppelDeFil etat, Optional<Instant> debuteLe,
                         Optional<Instant> termineLe) {
    }

    private List<AppelDeFil> appels(ContexteAutorisation contexte, String requete, MapSqlParameterSource parametres) {
        List<Ligne> lignes = jdbc.query(requete, parametres, (ligne, rang) -> new Ligne(new AppelDeFil.Lancement(
                dialecte.lireUuid(ligne, "identifiant"), dialecte.lireUuid(ligne, "fil_id"),
                new IdentifiantEtablissement(ligne.getString("etablissement")), ligne.getString("lance_par"),
                instant(ligne, "lance_le").orElseThrow(), ligne.getBoolean("avec_video")),
                EtatDeLAppelDeFil.valueOf(ligne.getString("etat")), instant(ligne, "debute_le"),
                instant(ligne, "termine_le")));
        if (lignes.isEmpty()) {
            return List.of();
        }
        Map<UUID, List<AppelDeFil.Invite>> invites = new HashMap<>();
        jdbc.query("select appel_id, compte, etat, rejoint_le, parti_le from invite_a_un_appel_de_fil where "
                        + "etablissement = :etab and appel_id in (:appels) order by compte",
                etab(contexte).addValue("appels", lignes.stream().map(ligne -> ligne.lancement().identifiant()).toList()),
                ligne -> {
                    invites.computeIfAbsent(dialecte.lireUuid(ligne, "appel_id"), cle -> new ArrayList<>())
                            .add(new AppelDeFil.Invite(ligne.getString("compte"),
                                    EtatDeLInvite.valueOf(ligne.getString("etat")), instant(ligne, "rejoint_le"),
                                    instant(ligne, "parti_le")));
                });
        return lignes.stream().map(ligne -> AppelDeFil.reconstituer(ligne.lancement(), new AppelDeFil.Deroulement(
                ligne.etat(), ligne.debuteLe(), ligne.termineLe(),
                invites.getOrDefault(ligne.lancement().identifiant(), List.of())))).toList();
    }

    private static MapSqlParameterSource etab(ContexteAutorisation contexte) {
        return new MapSqlParameterSource("etab", contexte.etablissement().code());
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static Optional<Instant> instant(ResultSet ligne, String colonne) throws SQLException {
        return Optional.ofNullable(ligne.getObject(colonne, LocalDateTime.class))
                .map(le -> le.toInstant(ZoneOffset.UTC));
    }
}
