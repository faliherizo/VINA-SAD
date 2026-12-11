package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.infrastructure.sgbd.DialecteSql;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.Sgbd;
import ca.vinaitsolution.telesoin.infrastructure.sgbd.SqlParSgbd;
import java.util.Map;
import java.util.Objects;
import org.springframework.session.config.SessionRepositoryCustomizer;
import org.springframework.session.jdbc.JdbcIndexedSessionRepository;

/**
 * Écriture des attributs des sessions partagées par un upsert, dans la langue du SGBD servi (ADR-0049, ADR-0224).
 *
 * <p>Deux requêtes simultanées d'une même session ajoutent parfois le même attribut : un {@code insert} simple ferait
 * heurter la seconde sur la clé de l'attribut. PostgreSQL : {@code insert … on conflict}, l'instruction même de
 * {@code PostgreSqlJdbcIndexedSessionRepositoryCustomizer}, que cette classe remplace. SQL Server : le {@code merge} de
 * {@code SqlServerJdbcIndexedSessionRepositoryCustomizer}, plus {@code with (holdlock)} — sans lui, deux {@code merge}
 * concurrents passent tous deux la branche « absente », et le second heurte la clé primaire. Constaté le 2026-12-11 :
 * privé du verrou, {@code ContratDesSessionsPartagees.ajoutsConcurrents} échoue sur SQL Server réel par violation de
 * {@code SPRING_SESSION_ATTRIBUTES_PK} (ADR-0224).
 *
 * <p>{@code %TABLE_NAME%} est remplacé par la bibliothèque par le nom de table configuré, jamais par une valeur.
 */
public final class EcritureDesAttributsDeSession implements SessionRepositoryCustomizer<JdbcIndexedSessionRepository> {

    static final SqlParSgbd ECRIRE_UN_ATTRIBUT = SqlParSgbd.selon("écrire un attribut de session", Map.of(
            Sgbd.POSTGRESQL, """
                    INSERT INTO %TABLE_NAME%_ATTRIBUTES (SESSION_PRIMARY_ID, ATTRIBUTE_NAME, ATTRIBUTE_BYTES)
                    VALUES (?, ?, ?)
                    ON CONFLICT (SESSION_PRIMARY_ID, ATTRIBUTE_NAME)
                    DO UPDATE SET ATTRIBUTE_BYTES = EXCLUDED.ATTRIBUTE_BYTES
                    """,
            Sgbd.SQL_SERVER, """
                    MERGE INTO %TABLE_NAME%_ATTRIBUTES WITH (HOLDLOCK) SA
                    USING (VALUES (?, ?, ?)) A (SESSION_PRIMARY_ID, ATTRIBUTE_NAME, ATTRIBUTE_BYTES)
                       ON (SA.SESSION_PRIMARY_ID = A.SESSION_PRIMARY_ID AND SA.ATTRIBUTE_NAME = A.ATTRIBUTE_NAME)
                    WHEN MATCHED THEN UPDATE SET ATTRIBUTE_BYTES = A.ATTRIBUTE_BYTES
                    WHEN NOT MATCHED THEN INSERT (SESSION_PRIMARY_ID, ATTRIBUTE_NAME, ATTRIBUTE_BYTES)
                         VALUES (A.SESSION_PRIMARY_ID, A.ATTRIBUTE_NAME, A.ATTRIBUTE_BYTES);
                    """));

    private final DialecteSql dialecte;

    public EcritureDesAttributsDeSession(DialecteSql dialecte) {
        this.dialecte = Objects.requireNonNull(dialecte);
    }

    @Override
    public void customize(JdbcIndexedSessionRepository magasin) {
        magasin.setCreateSessionAttributeQuery(dialecte.instruction(ECRIRE_UN_ATTRIBUT));
    }
}
