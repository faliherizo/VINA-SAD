package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.questionnaire.DepotRetraitsDeVersions;
import ca.vinaitsolution.telesoin.domain.questionnaire.RetraitDeVersion;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des retraits de versions (critère 4.10, Liquibase 079), en ajout seul — la base le
 * garantit par déclencheur sous PostgreSQL.
 */
@Repository
public class DepotRetraitsDeVersionsJdbc implements DepotRetraitsDeVersions {

    private final NamedParameterJdbcTemplate jdbc;

    public DepotRetraitsDeVersionsJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void consigner(RetraitDeVersion retrait) {
        jdbc.update("insert into questionnaire_retrait (identifiant, etablissement, code_questionnaire, numero_version, "
                        + "effectif_a, consigne_a, auteur, motif) values (:identifiant, :etablissement, :code, :numero, "
                        + ":effectif, :consigne, :auteur, :motif)",
                new MapSqlParameterSource("identifiant", UUID.randomUUID())
                        .addValue("etablissement", retrait.etablissement().code())
                        .addValue("code", retrait.code())
                        .addValue("numero", retrait.numeroVersion())
                        .addValue("effectif", InstantsEnBase.versBase(retrait.effectifA()))
                        .addValue("consigne", InstantsEnBase.versBase(retrait.consigneA()))
                        .addValue("auteur", retrait.auteur())
                        .addValue("motif", retrait.motif()));
    }

    @Override
    @Transactional(readOnly = true)
    public List<RetraitDeVersion> retraits(ContexteAutorisation contexte, String code) {
        return jdbc.query("select * from questionnaire_retrait where etablissement = :etablissement "
                        + "and code_questionnaire = :code order by numero_version",
                new MapSqlParameterSource("etablissement", contexte.etablissement().code())
                        .addValue("code", code == null ? null : code.trim().toUpperCase()),
                (ligne, rang) -> new RetraitDeVersion(ligne.getString("code_questionnaire"),
                        ligne.getInt("numero_version"), new IdentifiantEtablissement(ligne.getString("etablissement")),
                        InstantsEnBase.lire(ligne, "effectif_a"), InstantsEnBase.lire(ligne, "consigne_a"),
                        ligne.getString("auteur"), ligne.getString("motif")));
    }

    /** La version est-elle retirée, pour cet établissement, à cet instant ? */
    @Transactional(readOnly = true)
    public boolean estRetiree(IdentifiantEtablissement etablissement, String code, int numero, Instant aLaDate) {
        Integer retraitsEffectifs = jdbc.queryForObject("select count(*) from questionnaire_retrait "
                        + "where etablissement = :etablissement and code_questionnaire = :code "
                        + "and numero_version = :numero and effectif_a <= :date",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("code", code)
                        .addValue("numero", numero).addValue("date", InstantsEnBase.versBase(aLaDate)),
                Integer.class);
        return retraitsEffectifs != null && retraitsEffectifs > 0;
    }
}
