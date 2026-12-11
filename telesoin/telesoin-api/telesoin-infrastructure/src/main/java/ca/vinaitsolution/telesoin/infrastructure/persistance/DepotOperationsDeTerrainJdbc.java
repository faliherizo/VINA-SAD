package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.tournee.DepotOperationsDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.IssueDeLOperation;
import ca.vinaitsolution.telesoin.domain.tournee.NatureDOperation;
import ca.vinaitsolution.telesoin.domain.tournee.OperationDeTerrain;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Emetteur;
import ca.vinaitsolution.telesoin.domain.tournee.OperationRecue.Issue;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Types;
import java.time.LocalDateTime;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.springframework.jdbc.core.namedparam.MapSqlParameterSource;
import org.springframework.jdbc.core.namedparam.NamedParameterJdbcTemplate;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/**
 * Adaptateur JDBC du journal des saisies de terrain (critère 6.9, ADR-0050, Liquibase 094). Une saisie s'y
 * inscrit une fois par intervenant et par identifiant client — la contrainte d'unicité de la base le garantit
 * même entre deux requêtes simultanées —, et ne s'y modifie jamais.
 */
@Repository
public class DepotOperationsDeTerrainJdbc implements DepotOperationsDeTerrain {

    private final NamedParameterJdbcTemplate jdbc;
    private final DialecteSql dialecte;

    public DepotOperationsDeTerrainJdbc(NamedParameterJdbcTemplate jdbc, DialecteSql dialecte) {
        this.dialecte = dialecte;
        this.jdbc = jdbc;
    }

    @Override
    @Transactional(readOnly = true)
    public Optional<OperationRecue> recue(Emetteur emetteur, UUID identifiantClient) {
        return jdbc.query("select identifiant, identifiant_client, nature, occurrence_id, version_attendue, saisie_a, "
                        + "usager_id, issue, motif, tache_id, contenu, saisie_rejouable, recue_a from operation_de_terrain "
                        + "where etablissement = :etablissement and intervenant = :intervenant "
                        + "and identifiant_client = :client",
                new MapSqlParameterSource("etablissement", emetteur.etablissement().code())
                        .addValue("intervenant", emetteur.intervenant()).addValue("client", identifiantClient),
                (ligne, rang) -> lire(dialecte, emetteur, ligne)).stream().findFirst();
    }

    @Override
    @Transactional
    public void consigner(OperationRecue recue) {
        OperationDeTerrain operation = recue.operation();
        Issue issue = recue.issue();
        jdbc.update("insert into operation_de_terrain (identifiant, etablissement, intervenant, identifiant_client, "
                        + "nature, occurrence_id, version_attendue, saisie_a, usager_id, issue, motif, tache_id, contenu, "
                        + "saisie_rejouable, recue_a) values (:identifiant, :etablissement, :intervenant, :client, :nature, "
                        + ":occurrence, :version, :saisieA, :usager, :issue, :motif, :tache, :contenu, :rejouable, :recueA)",
                new MapSqlParameterSource("identifiant", recue.identifiant())
                        .addValue("etablissement", recue.emetteur().etablissement().code())
                        .addValue("intervenant", recue.emetteur().intervenant())
                        .addValue("client", operation.identifiantClient())
                        .addValue("nature", operation.nature().name())
                        .addValue("occurrence", operation.occurrence())
                        .addValue("version", operation.versionAttendue())
                        .addValue("saisieA", LocalDateTime.ofInstant(operation.saisieA(), ZoneOffset.UTC))
                        .addValue("usager", recue.usager().map(IdentifiantUsager::valeur).orElse(null))
                        .addValue("issue", issue.nature().name())
                        .addValue("motif", issue.motif().orElse(null), Types.VARCHAR)
                        .addValue("tache", issue.tache().orElse(null))
                        .addValue("contenu", issue.contenu().orElse(null), Types.VARCHAR)
                        .addValue("rejouable", issue.rejouable().orElse(null), Types.VARCHAR)
                        .addValue("recueA", LocalDateTime.ofInstant(recue.recueA(), ZoneOffset.UTC)));
    }

    /** Une ligne du journal, relue telle qu'elle a été inscrite; la réconciliation la relit aussi (ADR-0084). */
    static OperationRecue lire(DialecteSql dialecte, Emetteur emetteur, ResultSet ligne) throws SQLException {
        OperationDeTerrain operation = new OperationDeTerrain(dialecte.lireUuid(ligne, "identifiant_client"),
                NatureDOperation.valueOf(ligne.getString("nature")), dialecte.lireUuid(ligne, "occurrence_id"),
                ligne.getInt("version_attendue"), instant(ligne, "saisie_a"));
        Issue issue = new Issue(IssueDeLOperation.valueOf(ligne.getString("issue")),
                Optional.ofNullable(ligne.getString("motif")),
                Optional.ofNullable(dialecte.lireUuid(ligne, "tache_id")),
                Optional.ofNullable(ligne.getString("contenu")),
                Optional.ofNullable(ligne.getString("saisie_rejouable")));
        return new OperationRecue(dialecte.lireUuid(ligne, "identifiant"), emetteur, operation,
                Optional.ofNullable(dialecte.lireUuid(ligne, "usager_id")).map(IdentifiantUsager::new), issue,
                instant(ligne, "recue_a"));
    }

    private static java.time.Instant instant(ResultSet ligne, String colonne) throws SQLException {
        return ligne.getObject(colonne, LocalDateTime.class).toInstant(ZoneOffset.UTC);
    }
}
