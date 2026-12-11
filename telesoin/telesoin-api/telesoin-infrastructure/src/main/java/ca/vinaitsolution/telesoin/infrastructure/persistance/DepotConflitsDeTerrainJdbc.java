package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.tournee.ConflitDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.DecisionDeReconciliation;
import ca.vinaitsolution.telesoin.domain.tournee.DepotConflitsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Emetteur;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.dao.DuplicateKeyException;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC des saisies de terrain en conflit et de leurs décisions (critère 6.9, ADR-0084, Liquibase 125).
 * La saisie se lit au journal des opérations (094); la décision s'inscrit à côté, une fois — la clé primaire de la
 * base le garantit même entre deux décisions simultanées —, et ne s'y modifie jamais.
 */
@Repository
public class DepotConflitsDeTerrainJdbc implements DepotConflitsDeTerrain {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotConflitsDeTerrainJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<ConflitDeTerrain> deLaTache(IdentifiantEtablissement etablissement, UUID tache) {
        return jdbc.query("select o.identifiant, o.intervenant, o.identifiant_client, o.nature, o.occurrence_id, "
                        + "o.version_attendue, o.saisie_a, o.usager_id, o.issue, o.motif, o.tache_id, o.contenu, "
                        + "o.saisie_rejouable, o.recue_a, r.sens, r.version_du_service, r.motif as motif_decision, "
                        + "r.decide_par, r.decide_le from operation_de_terrain o left join reconciliation_de_terrain r "
                        + "on r.operation_id = o.identifiant where o.etablissement = :etablissement "
                        + "and o.tache_id = :tache and o.issue = 'EN_CONFLIT' and o.usager_id is not null "
                        + "order by o.recue_a, o.identifiant",
                new MapSqlParameterSource("etablissement", etablissement.code()).addValue("tache", tache),
                (ligne, rang) -> conflit(etablissement, ligne)).stream().findFirst();
    }

    @Override
    @Transactional
    public void decider(DecisionDeReconciliation decision) {
        try {
            jdbc.update("insert into reconciliation_de_terrain (operation_id, etablissement, usager_id, sens, "
                            + "version_du_service, motif, decide_par, decide_le) values (:operation, :etablissement, "
                            + ":usager, :sens, :version, :motif, :par, :le)",
                    new MapSqlParameterSource("operation", decision.reception())
                            .addValue("etablissement", decision.etablissement().code())
                            .addValue("usager", decision.usager().valeur())
                            .addValue("sens", decision.sens().name())
                            .addValue("version", decision.versionDuService().orElse(null), Types.INTEGER)
                            .addValue("motif", decision.motif().orElse(null), Types.VARCHAR)
                            .addValue("par", decision.decidePar())
                            .addValue("le", LocalDateTime.ofInstant(decision.decideeA(), ZoneOffset.UTC)));
        } catch (DuplicateKeyException devancee) {
            throw new RegleMetierViolee("refus.infrastructure.persistance.saisie-vient-etre-appliquee-ecartee-quelqu-autre",
                    "Cette saisie vient d'être appliquée ou écartée par quelqu'un d'autre : "
                    + "relisez-la.");
        }
    }

    private ConflitDeTerrain conflit(IdentifiantEtablissement etablissement, ResultSet ligne)
            throws SQLException {
        var recue = DepotOperationsDeTerrainJdbc.lire(dialecte,
                new Emetteur(etablissement, ligne.getString("intervenant")), ligne);
        Optional<DecisionDeReconciliation> decision = Optional.empty();
        if (ligne.getString("sens") != null) {
            decision = Optional.of(new DecisionDeReconciliation(recue.identifiant(), etablissement,
                    new IdentifiantUsager(dialecte.lireUuid(ligne, "usager_id")),
                    DecisionDeReconciliation.Sens.valueOf(ligne.getString("sens")),
                    Optional.ofNullable(ligne.getObject("version_du_service", Integer.class)),
                    Optional.ofNullable(ligne.getString("motif_decision")), ligne.getString("decide_par"),
                    ligne.getObject("decide_le", LocalDateTime.class).toInstant(ZoneOffset.UTC)));
        }
        return new ConflitDeTerrain(recue, decision);
    }
}
