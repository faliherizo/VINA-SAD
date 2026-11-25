package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEquipe;
import ca.vinaitsolution.telesoin.domain.planification.AnomalieRelevee;
import ca.vinaitsolution.telesoin.domain.planification.DepotAnomaliesRelevees;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Collection;
import java.util.List;
import java.util.Optional;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Anomalies relevées par la veille de l'agenda (critère 6.7, ADR-0117, Liquibase 158). Un seul passage à la fois,
 * sous le verrou des tâches planifiées (ADR-0049) : une ligne ne se dispute pas.
 */
@Repository
public class AnomaliesReleveesJdbc implements DepotAnomaliesRelevees {

    private final NamedParameterJdbcTemplate jdbc;

    public AnomaliesReleveesJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public List<AnomalieRelevee> deLEquipe(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        return jdbc.query("select empreinte, rang, resolue_le, en_cours, intervention_le from anomalie_relevee "
                + "where etablissement = :etab and equipe_id = :equipe", parametres(contexte, equipe),
                AnomaliesReleveesJdbc::anomalie);
    }

    @Override
    @Transactional
    public void retenir(ContexteAutorisation contexte, IdentifiantEquipe equipe,
                        Collection<AnomalieRelevee> anomalies) {
        jdbc.batchUpdate("insert into anomalie_relevee (etablissement, equipe_id, empreinte, rang, resolue_le, "
                        + "en_cours, intervention_le) values (:etab, :equipe, :empreinte, :rang, :resolue, :enCours, "
                        + ":le) on conflict (etablissement, equipe_id, empreinte) do update set rang = excluded.rang, "
                        + "resolue_le = excluded.resolue_le, en_cours = excluded.en_cours, "
                        + "intervention_le = excluded.intervention_le",
                anomalies.stream().map(anomalie -> parametres(contexte, equipe)
                                .addValue("empreinte", anomalie.empreinte()).addValue("rang", anomalie.rang())
                                .addValue("resolue", anomalie.resolueLe().map(AnomaliesReleveesJdbc::utc).orElse(null))
                                .addValue("enCours", anomalie.enCours()).addValue("le", utc(anomalie.interventionLe())))
                        .toArray(MapSqlParameterSource[]::new));
    }

    @Override
    @Transactional
    public void oublierJusquA(ContexteAutorisation contexte, IdentifiantEquipe equipe, Instant instant) {
        jdbc.update("delete from anomalie_relevee where etablissement = :etab and equipe_id = :equipe "
                + "and intervention_le <= :le", parametres(contexte, equipe).addValue("le", utc(instant)));
    }

    private static MapSqlParameterSource parametres(ContexteAutorisation contexte, IdentifiantEquipe equipe) {
        return new MapSqlParameterSource("etab", contexte.etablissement().code())
                .addValue("equipe", equipe.valeur());
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }

    private static AnomalieRelevee anomalie(ResultSet ligne, int rang) throws SQLException {
        return new AnomalieRelevee(ligne.getString("empreinte"), ligne.getInt("rang"),
                Optional.ofNullable(ligne.getObject("resolue_le", LocalDateTime.class))
                        .map(le -> le.toInstant(ZoneOffset.UTC)),
                ligne.getBoolean("en_cours"),
                ligne.getObject("intervention_le", LocalDateTime.class).toInstant(ZoneOffset.UTC));
    }
}
