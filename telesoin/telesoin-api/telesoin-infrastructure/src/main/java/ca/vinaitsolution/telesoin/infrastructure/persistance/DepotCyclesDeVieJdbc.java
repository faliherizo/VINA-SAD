package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.DepotCyclesDeVie;
import ca.vinaitsolution.telesoin.domain.cyclevie.EtatDuCycle;
import ca.vinaitsolution.telesoin.domain.cyclevie.TransitionDuCycle;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Upsert;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.simple.JdbcClient;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Versions publiées des cycles de vie (DYN-08), en ajout seul : la base refuse toute modification
 * ou suppression (déclencheurs de la migration 048).
 */
@Repository
public class DepotCyclesDeVieJdbc implements DepotCyclesDeVie {

    private static final String VERSIONS = "select id, objet, version, etat_initial, publie_par, publie_a "
            + "from cycle_de_vie_version where etablissement = ? and objet = ?";

    private static final Upsert PUBLIER = Upsert.dans("cycle_de_vie_version").colonne("id", "?")
            .colonne("etablissement", "?").colonne("objet", "?").colonne("version", "?").colonne("etat_initial", "?")
            .colonne("publie_par", "?").colonne("publie_a", "?")
            .surChaqueCle(List.of("id"), List.of("etablissement", "objet", "version")).neRienFaire();

    private final JdbcClient jdbc;
    private final DialecteSql dialecte;

    public DepotCyclesDeVieJdbc(JdbcClient jdbc, DialecteSql dialecte) {
        this.jdbc = jdbc;
        this.dialecte = dialecte;
    }

    @Override
    @Transactional(readOnly = true)
    public List<DefinitionDeCycleDeVie> versions(IdentifiantEtablissement etablissement, String objet) {
        return jdbc.sql(VERSIONS + " order by version desc").params(etablissement.code(), objet)
                .query(this::versDomaine).list();
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<DefinitionDeCycleDeVie> version(IdentifiantEtablissement etablissement, String objet,
                                                    int version) {
        return jdbc.sql(VERSIONS + " and version = ?").params(etablissement.code(), objet, version)
                .query(this::versDomaine).optional();
    }

    @Override
    @Transactional
    public boolean publier(IdentifiantEtablissement etablissement, DefinitionDeCycleDeVie definition) {
        UUID id = UUID.randomUUID();
        int inseree = jdbc.sql(dialecte.upsert(PUBLIER))
                .params(id, etablissement.code(), definition.objet(), definition.version(),
                        definition.contenu().etatInitial(), definition.publiePar(),
                        LocalDateTime.ofInstant(definition.publieA(), ZoneOffset.UTC))
                .update();
        if (inseree == 0) {
            return false;
        }
        List<EtatDuCycle> etats = definition.contenu().etats();
        for (int rang = 0; rang < etats.size(); rang++) {
            EtatDuCycle etat = etats.get(rang);
            jdbc.sql("insert into cycle_de_vie_etat (version_id, rang, code, libelle, nature) values (?, ?, ?, ?, ?)")
                    .params(id, rang, etat.code(), etat.libelle(), etat.nature()).update();
        }
        List<TransitionDuCycle> transitions = definition.contenu().transitions();
        for (int rang = 0; rang < transitions.size(); rang++) {
            TransitionDuCycle transition = transitions.get(rang);
            jdbc.sql("insert into cycle_de_vie_transition (version_id, rang, code, libelle, de, vers, permission, "
                            + "motif_exige) values (?, ?, ?, ?, ?, ?, ?, ?)")
                    .params(id, rang, transition.code(), transition.libelle(), transition.de(), transition.vers(),
                            transition.permission(), transition.motifExige()).update();
        }
        return true;
    }

    private DefinitionDeCycleDeVie versDomaine(ResultSet ligne, int rang) throws SQLException {
        UUID id = dialecte.lireUuid(ligne, "id");
        List<EtatDuCycle> etats = jdbc.sql("select code, libelle, nature from cycle_de_vie_etat where version_id = ? "
                        + "order by rang").param(id)
                .query((etat, n) -> new EtatDuCycle(etat.getString("code"), etat.getString("libelle"),
                        etat.getString("nature"))).list();
        List<TransitionDuCycle> transitions = jdbc.sql("select code, libelle, de, vers, permission, motif_exige "
                        + "from cycle_de_vie_transition where version_id = ? order by rang").param(id)
                .query((t, n) -> new TransitionDuCycle(t.getString("code"), t.getString("libelle"), t.getString("de"),
                        t.getString("vers"), t.getString("permission"), t.getBoolean("motif_exige"))).list();
        return new DefinitionDeCycleDeVie(ligne.getString("objet"), ligne.getInt("version"),
                new DefinitionDeCycleDeVie.Contenu(ligne.getString("etat_initial"), etats, transitions),
                ligne.getString("publie_par"),
                ligne.getObject("publie_a", LocalDateTime.class).toInstant(ZoneOffset.UTC));
    }
}
