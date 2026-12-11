package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.intervention.DepotRetraitsDeGabarits;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des retraits de versions de gabarits de notes (critère 4.10, US-615, Liquibase 258,
 * ADR-0219), en ajout seul — la base le garantit par déclencheur sous PostgreSQL, et n'admet qu'un retrait
 * par version.
 */
@Repository
public class DepotRetraitsDeGabaritsJdbc implements DepotRetraitsDeGabarits {

    private final NamedParameterJdbcTemplate jdbc;

    public DepotRetraitsDeGabaritsJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(RetraitDeVersion retrait) {
        jdbc.update("insert into gabarit_de_note_retrait (identifiant, etablissement, code, version, effectif_a, "
                        + "consigne_a, auteur, motif) values (:identifiant, :etablissement, :code, :version, "
                        + ":effectif, :consigne, :auteur, :motif)",
                new MapSqlParameterSource("identifiant", UUID.randomUUID())
                        .addValue("etablissement", retrait.etablissement().code())
                        .addValue("code", retrait.code())
                        .addValue("version", retrait.numeroVersion())
                        .addValue("effectif", InstantsEnBase.versBase(retrait.effectifA()))
                        .addValue("consigne", InstantsEnBase.versBase(retrait.consigneA()))
                        .addValue("auteur", retrait.auteur())
                        .addValue("motif", retrait.motif()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RetraitDeVersion> retraits(IdentifiantEtablissement etablissement) {
        return jdbc.query("select * from gabarit_de_note_retrait where etablissement = :etablissement "
                        + "order by code, version",
                new MapSqlParameterSource("etablissement", etablissement.code()),
                (ligne, rang) -> retrait(ligne));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RetraitDeVersion> retraits(IdentifiantEtablissement etablissement, String code) {
        return jdbc.query("select * from gabarit_de_note_retrait where etablissement = :etablissement "
                        + "and code = :code order by version",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("code", code),
                (ligne, rang) -> retrait(ligne));
    }

    private static RetraitDeVersion retrait(ResultSet ligne) throws SQLException {
        return new RetraitDeVersion(ligne.getString("code"), ligne.getInt("version"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                InstantsEnBase.lire(ligne, "effectif_a"), InstantsEnBase.lire(ligne, "consigne_a"),
                ligne.getString("auteur"), ligne.getString("motif"));
    }
}
