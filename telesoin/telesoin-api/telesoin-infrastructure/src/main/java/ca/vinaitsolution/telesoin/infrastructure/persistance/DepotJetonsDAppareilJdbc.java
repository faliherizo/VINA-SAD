package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.notification.DepotJetonsDAppareil;
import ca.vinaitsolution.telesoin.domain.notification.JetonDAppareil;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Appareils mobiles enregistrés pour les notifications poussées (ADR-0095, Liquibase 136). */
@Repository
public class DepotJetonsDAppareilJdbc implements DepotJetonsDAppareil {

    private static final Upsert ENREGISTRER = Upsert.dans("jeton_d_appareil").colonne("etablissement", ":etab")
            .colonne("jeton", ":jeton").colonne("utilisateur", ":utilisateur").colonne("plateforme", ":plateforme")
            .colonne("enregistre_le", ":le").surLaCle("etablissement", "jeton")
            .remplacer("utilisateur", "plateforme", "enregistre_le");

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotJetonsDAppareilJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional
    public void enregistrer(JetonDAppareil jeton) {
        jdbc.update(dialecte.upsert(ENREGISTRER), new MapSqlParameterSource("etab",
                jeton.etablissement().code()).addValue("jeton", jeton.jeton())
                .addValue("utilisateur", jeton.utilisateur()).addValue("plateforme", jeton.plateforme().name())
                .addValue("le", LocalDateTime.ofInstant(jeton.enregistreLe(), ZoneOffset.UTC)));
    }

    @Override
    @Transactional(readOnly = true)
    public List<JetonDAppareil> deLUtilisateur(IdentifiantEtablissement etablissement, String utilisateur) {
        return jdbc.query("select etablissement, jeton, utilisateur, plateforme, enregistre_le from jeton_d_appareil "
                        + "where etablissement = :etab and utilisateur = :utilisateur order by enregistre_le, jeton",
                new MapSqlParameterSource("etab", etablissement.code()).addValue("utilisateur", utilisateur),
                (ligne, rang) -> new JetonDAppareil(new IdentifiantEtablissement(ligne.getString("etablissement")),
                        ligne.getString("utilisateur"), ligne.getString("jeton"),
                        JetonDAppareil.Plateforme.valueOf(ligne.getString("plateforme")),
                        ligne.getObject("enregistre_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
    }

    @Override
    @Transactional
    public void retirer(IdentifiantEtablissement etablissement, String jeton) {
        jdbc.update("delete from jeton_d_appareil where etablissement = :etab and jeton = :jeton",
                new MapSqlParameterSource("etab", etablissement.code()).addValue("jeton", jeton));
    }
}
