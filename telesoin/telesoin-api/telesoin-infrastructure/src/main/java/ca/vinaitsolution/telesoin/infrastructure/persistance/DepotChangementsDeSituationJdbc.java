package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.time.Instant;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Changements de situation reçus et leurs décisions (critère 5.4, ADR-0063, Liquibase 107), en ajout seul. */
@Repository
public class DepotChangementsDeSituationJdbc implements DepotChangementsDeSituation {

    private static final String LECTURE = "select c.identifiant, c.etablissement, c.usager_id, c.nature, c.survenue, "
            + "c.message_id, c.source, c.signale_le, d.issue, d.suspension_id, d.motif, d.par, d.le "
            + "from changement_de_situation c left join decision_sur_changement d on d.changement_id = c.identifiant "
            + "where c.etablissement = :etablissement ";

    private final NamedParameterJdbcTemplate jdbc;

    public DepotChangementsDeSituationJdbc(NamedParameterJdbcTemplate jdbc) {
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void signaler(ChangementDeSituation changement) {
        jdbc.update("insert into changement_de_situation (identifiant, etablissement, usager_id, nature, survenue, "
                        + "message_id, source, signale_le) values (:changement, :etablissement, :usager, :nature, "
                        + ":survenue, :message, :source, :signale)",
                communs(changement).addValue("nature", changement.nature().name())
                        .addValue("survenue", utc(changement.survenue()))
                        .addValue("message", changement.signalement().message())
                        .addValue("source", changement.signalement().source())
                        .addValue("signale", utc(changement.signalement().le())));
    }

    @Override
    @Transactional
    public void decider(ChangementDeSituation decide) {
        ChangementDeSituation.Decision decision = decide.decision().orElseThrow();
        jdbc.update("insert into decision_sur_changement (changement_id, etablissement, usager_id, issue, "
                        + "suspension_id, motif, par, le) values (:changement, :etablissement, :usager, :issue, "
                        + ":suspension, :motif, :par, :le)",
                communs(decide).addValue("issue", decision.issue().name())
                        .addValue("suspension", decision.suspension().orElse(null))
                        .addValue("motif", decision.motif()).addValue("par", decision.par())
                        .addValue("le", utc(decision.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChangementDeSituation> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(LECTURE + "and c.identifiant = :changement",
                new MapSqlParameterSource("changement", identifiant)
                        .addValue("etablissement", contexte.etablissement().code()),
                DepotChangementsDeSituationJdbc::lire).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChangementDeSituation> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite) {
        String filtre = aDeciderSeulement ? "and d.changement_id is null order by c.signale_le, c.identifiant "
                : "order by d.changement_id is not null, c.signale_le desc, c.identifiant ";
        return jdbc.query(LECTURE + filtre + "limit :limite", new MapSqlParameterSource("limite", limite)
                .addValue("etablissement", contexte.etablissement().code()), DepotChangementsDeSituationJdbc::lire);
    }

    private static MapSqlParameterSource communs(ChangementDeSituation changement) {
        return new MapSqlParameterSource("changement", changement.identifiant())
                .addValue("etablissement", changement.etablissement().code())
                .addValue("usager", changement.usager().valeur());
    }

    private static ChangementDeSituation lire(ResultSet ligne, int rang) throws SQLException {
        String issue = ligne.getString("issue");
        Optional<ChangementDeSituation.Decision> decision = issue == null ? Optional.empty()
                : Optional.of(new ChangementDeSituation.Decision(ChangementDeSituation.Issue.valueOf(issue),
                        Optional.ofNullable(ligne.getObject("suspension_id", UUID.class)), ligne.getString("motif"),
                        ligne.getString("par"), instant(ligne, "le")));
        return new ChangementDeSituation(ligne.getObject("identifiant", UUID.class),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(ligne.getObject("usager_id", UUID.class)),
                NatureDeSituation.valueOf(ligne.getString("nature")), instant(ligne, "survenue"),
                new ChangementDeSituation.Signalement(ligne.getObject("message_id", UUID.class),
                        ligne.getString("source"), instant(ligne, "signale_le")), decision);
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
