package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.interfacage.ChangementDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.DepotChangementsDeSituation;
import ca.vinaitsolution.telesoin.domain.interfacage.NatureDeSituation;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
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

/** Changements de situation reçus et leurs décisions (critère 5.4, ADR-0063, Liquibase 107 et 150), en ajout seul. */
@Repository
public class DepotChangementsDeSituationJdbc implements DepotChangementsDeSituation {

    private static final String LECTURE = "select c.identifiant, c.etablissement, c.usager_id, c.nature, c.survenue, "
            + "c.message_id, c.source, c.signale_le, m.type_de_message, c.sejour, d.issue, d.suspension_id, d.motif, d.par, d.le, "
            + "a.message_id as annule_par, a.source as annule_source, a.le as annule_le, p.motif as acte_motif, "
            + "p.par as acte_par, p.le as acte_le "
            + "from changement_de_situation c left join decision_sur_changement d on d.changement_id = c.identifiant "
            + "left join message_d_interface m on m.identifiant = c.message_id "
            + "left join annulation_de_changement a on a.changement_id = c.identifiant "
            + "left join prise_en_acte_d_annulation p on p.changement_id = c.identifiant "
            + "where c.etablissement = :etablissement ";

    /** Pas décidé, ou annulé sans prise en acte : la même règle que ChangementDeSituation.estADecider. */
    private static final String A_DECIDER = "(case when a.changement_id is null then d.changement_id is null "
            + "else p.changement_id is null end)";

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotChangementsDeSituationJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional
    public void signaler(ChangementDeSituation changement) {
        jdbc.update("insert into changement_de_situation (identifiant, etablissement, usager_id, nature, survenue, "
                        + "message_id, source, signale_le, sejour) values (:changement, :etablissement, :usager, :nature, "
                        + ":survenue, :message, :source, :signale, :sejour)",
                communs(changement).addValue("nature", changement.nature().name())
                        .addValue("survenue", utc(changement.survenue()))
                        .addValue("message", changement.signalement().message())
                        .addValue("source", changement.signalement().source())
                        .addValue("sejour", changement.signalement().sejour())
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
    @Transactional
    public void annuler(ChangementDeSituation annule) {
        ChangementDeSituation.Annulation annulation = annule.annulation().orElseThrow();
        jdbc.update("insert into annulation_de_changement (changement_id, etablissement, usager_id, message_id, source, "
                        + "le) values (:changement, :etablissement, :usager, :message, :source, :le)",
                communs(annule).addValue("message", annulation.message()).addValue("source", annulation.source())
                        .addValue("le", utc(annulation.le())));
    }

    @Override
    @Transactional
    public void prendreActe(ChangementDeSituation pris) {
        ChangementDeSituation.PriseEnActe acte = pris.annulation().orElseThrow().acte().orElseThrow();
        jdbc.update("insert into prise_en_acte_d_annulation (changement_id, etablissement, usager_id, motif, par, le) "
                        + "values (:changement, :etablissement, :usager, :motif, :par, :le)",
                communs(pris).addValue("motif", acte.motif()).addValue("par", acte.par())
                        .addValue("le", utc(acte.le())));
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChangementDeSituation> annulables(ContexteAutorisation contexte, IdentifiantUsager usager,
                                                  String source, String evenement) {
        return jdbc.query(LECTURE + "and c.usager_id = :usager and c.source = :source and m.type_de_message = :evenement "
                        + "and a.changement_id is null order by c.signale_le desc, c.identifiant",
                new MapSqlParameterSource("usager", usager.valeur()).addValue("source", source)
                        .addValue("evenement", "ADT^" + evenement).addValue("etablissement", contexte.etablissement().code()),
                this::lire);
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ChangementDeSituation> parIdentifiant(ContexteAutorisation contexte, UUID identifiant) {
        return jdbc.query(LECTURE + "and c.identifiant = :changement",
                new MapSqlParameterSource("changement", identifiant)
                        .addValue("etablissement", contexte.etablissement().code()),
                this::lire).stream().findFirst();
    }

    @Override
    @Transactional(readOnly = true)
    public List<ChangementDeSituation> recents(ContexteAutorisation contexte, boolean aDeciderSeulement, int limite) {
        String filtre = aDeciderSeulement ? "and " + A_DECIDER + " order by c.signale_le, c.identifiant "
                : "order by " + A_DECIDER + " desc, c.signale_le desc, c.identifiant ";
        return jdbc.query(LECTURE + filtre + dialecte.limiter(":limite"), new MapSqlParameterSource("limite", limite)
                .addValue("etablissement", contexte.etablissement().code()), this::lire);
    }

    private static MapSqlParameterSource communs(ChangementDeSituation changement) {
        return new MapSqlParameterSource("changement", changement.identifiant())
                .addValue("etablissement", changement.etablissement().code())
                .addValue("usager", changement.usager().valeur());
    }

    private ChangementDeSituation lire(ResultSet ligne, int rang) throws SQLException {
        String issue = ligne.getString("issue");
        Optional<ChangementDeSituation.Decision> decision = issue == null ? Optional.empty()
                : Optional.of(new ChangementDeSituation.Decision(ChangementDeSituation.Issue.valueOf(issue),
                        Optional.ofNullable(dialecte.lireUuid(ligne, "suspension_id")), ligne.getString("motif"),
                        ligne.getString("par"), instant(ligne, "le")));
        return new ChangementDeSituation(dialecte.lireUuid(ligne, "identifiant"),
                new IdentifiantEtablissement(ligne.getString("etablissement")),
                new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                NatureDeSituation.valueOf(ligne.getString("nature")), instant(ligne, "survenue"),
                new ChangementDeSituation.Signalement(dialecte.lireUuid(ligne, "message_id"),
                        ligne.getString("source"), instant(ligne, "signale_le"), evenement(ligne),
                        ligne.getString("sejour")), decision, annulation(ligne));
    }

    /** A01, A03… : l'événement du message qui a dit le changement. */
    private static String evenement(ResultSet ligne) throws SQLException {
        String type = ligne.getString("type_de_message");
        return type == null ? "" : type.substring(type.indexOf('^') + 1);
    }

    private Optional<ChangementDeSituation.Annulation> annulation(ResultSet ligne) throws SQLException {
        UUID message = dialecte.lireUuid(ligne, "annule_par");
        if (message == null) {
            return Optional.empty();
        }
        String motif = ligne.getString("acte_motif");
        Optional<ChangementDeSituation.PriseEnActe> acte = motif == null ? Optional.empty()
                : Optional.of(new ChangementDeSituation.PriseEnActe(motif, ligne.getString("acte_par"),
                        instant(ligne, "acte_le")));
        return Optional.of(new ChangementDeSituation.Annulation(message, ligne.getString("annule_source"),
                instant(ligne, "annule_le"), acte));
    }

    private static Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }

    private static LocalDateTime utc(Instant instant) {
        return LocalDateTime.ofInstant(instant, ZoneOffset.UTC);
    }
}
