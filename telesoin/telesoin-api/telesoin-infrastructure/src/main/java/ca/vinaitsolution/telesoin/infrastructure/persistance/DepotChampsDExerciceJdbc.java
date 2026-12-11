package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.exercice.DepotChampsDExercice;
import ca.vinaitsolution.telesoin.domain.exercice.MouvementDExercice;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC du registre des champs d'exercice (critère 4.1, Liquibase 085), en ajout seul. Le rang
 * ordonne les mouvements d'un compte : deux mouvements inscrits dans la même milliseconde se rejouent dans
 * l'ordre où ils ont été inscrits, et la contrainte d'unicité refuse un rang disputé.
 */
@Repository
public class DepotChampsDExerciceJdbc implements DepotChampsDExercice {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotChampsDExerciceJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void inscrire(MouvementDExercice mouvement) {
        jdbc.update("insert into champ_d_exercice_mouvement (identifiant, etablissement, compte, champ_valeur_id, "
                        + "attribution, inscrit_par, inscrit_a, rang) select :identifiant, :etablissement, :compte, "
                        + ":champ, :attribution, :par, :le, coalesce(max(rang), 0) + 1 from champ_d_exercice_mouvement "
                        + "where etablissement = :etablissement and compte = :compte",
                new MapSqlParameterSource("identifiant", UUID.randomUUID())
                        .addValue("etablissement", mouvement.etablissement().code())
                        .addValue("compte", mouvement.compte())
                        .addValue("champ", mouvement.champ().valeur())
                        .addValue("attribution", mouvement.attribution())
                        .addValue("par", mouvement.signature().par())
                        .addValue("le", InstantsEnBase.versBase(mouvement.signature().le())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<MouvementDExercice> mouvements(IdentifiantEtablissement etablissement, String compte) {
        return jdbc.query("select * from champ_d_exercice_mouvement where etablissement = :etablissement "
                        + "and compte = :compte order by rang",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("compte", compte),
                (ligne, rang) -> new MouvementDExercice(new IdentifiantEtablissement(ligne.getString("etablissement")),
                        ligne.getString("compte"), new IdentifiantValeur(dialecte.lireUuid(ligne, "champ_valeur_id")),
                        ligne.getBoolean("attribution"),
                        new SignatureDeVersion(ligne.getString("inscrit_par"), InstantsEnBase.lire(ligne, "inscrit_a"))));
    }
}
