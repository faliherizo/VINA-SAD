package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.questionnaire.CorrectionDeFiche;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotCorrectionsDeFiches;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.List;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des corrections de fiches de formulaire (critères 4.6 et 4.7, Liquibase 085), en ajout
 * seul — la base le garantit par déclencheur sous PostgreSQL.
 */
@Repository
public class DepotCorrectionsDeFichesJdbc implements DepotCorrectionsDeFiches {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotCorrectionsDeFichesJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(CorrectionDeFiche correction) {
        jdbc.update("insert into fiche_correction (identifiant, etablissement, usager_id, fiche_corrigee, "
                        + "fiche_corrective, motif, auteur, consignee_a) values (:identifiant, :etablissement, :usager, "
                        + ":corrigee, :corrective, :motif, :auteur, :le)",
                new MapSqlParameterSource("identifiant", correction.identifiant())
                        .addValue("etablissement", correction.etablissement().code())
                        .addValue("usager", correction.usager().valeur())
                        .addValue("corrigee", correction.ficheCorrigee())
                        .addValue("corrective", correction.ficheCorrective())
                        .addValue("motif", correction.motif())
                        .addValue("auteur", correction.auteur())
                        .addValue("le", InstantsEnBase.versBase(correction.consigneeA())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<CorrectionDeFiche> correctionsDe(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return jdbc.query("select * from fiche_correction where etablissement = :etablissement and usager_id = :usager "
                        + "order by consignee_a, identifiant",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("usager", usager.valeur()),
                (ligne, rang) -> new CorrectionDeFiche(dialecte.lireUuid(ligne, "identifiant"),
                        new IdentifiantEtablissement(ligne.getString("etablissement")),
                        new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                        dialecte.lireUuid(ligne, "fiche_corrigee"), dialecte.lireUuid(ligne, "fiche_corrective"),
                        ligne.getString("motif"), ligne.getString("auteur"), InstantsEnBase.lire(ligne, "consignee_a")));
    }
}
