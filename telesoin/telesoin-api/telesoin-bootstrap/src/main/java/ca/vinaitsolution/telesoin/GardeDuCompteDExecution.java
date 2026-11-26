package ca.vinaitsolution.telesoin;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;

/**
 * Refuse de démarrer une application dont le compte de connexion peut modifier le schéma (critère 18.11, ADR-0114).
 *
 * <p>Le rôle endossé ({@code telesoin_application}, {@link GardeDuCloisonnement}) ne suffit pas : une injection SQL
 * rendrait par {@code reset role} les droits du compte de <strong>connexion</strong>. C'est donc lui
 * ({@code session_user}) qu'on éprouve : aucun attribut d'administration, propriétaire de rien, membre d'aucun
 * propriétaire, sans droit de créer ni objet ni table temporaire.
 */
public class GardeDuCompteDExecution implements ApplicationRunner, Ordered {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GardeDuCompteDExecution.class);

    private static final String DROITS_EN_TROP = """
            select session_user, concat_ws(', ',
              case when compte.rolsuper then 'super-utilisateur' end,
              case when compte.rolbypassrls then 'BYPASSRLS' end,
              case when compte.rolcreaterole then 'création de rôles' end,
              case when compte.rolcreatedb then 'création de bases' end,
              case when compte.rolreplication then 'réplication' end,
              case when exists (select 1 from pg_class objet join pg_namespace espace on espace.oid = objet.relnamespace
                    where espace.nspname in ('public', 'analytique') and pg_has_role(session_user, objet.relowner, 'MEMBER'))
                   then 'propriété du schéma' end,
              case when has_schema_privilege(session_user, 'public', 'CREATE') then 'création d''objets' end,
              case when has_database_privilege(session_user, current_database(), 'CREATE') then 'création de schémas' end,
              case when has_database_privilege(session_user, current_database(), 'TEMPORARY')
                   then 'tables temporaires' end)
            from pg_roles compte where compte.rolname = session_user""";

    private final DataSource source;
    private final boolean separationExigee;

    public GardeDuCompteDExecution(DataSource source, boolean separationExigee) {
        this.source = source;
        this.separationExigee = separationExigee;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void run(ApplicationArguments arguments) throws SQLException {
        if (!separationExigee) {
            return;
        }
        try (Connection connexion = source.getConnection()) {
            if (!"PostgreSQL".equals(connexion.getMetaData().getDatabaseProductName())) {
                return;
            }
            verifier(connexion);
        }
    }

    private static void verifier(Connection connexion) throws SQLException {
        try (Statement instruction = connexion.createStatement();
             ResultSet resultat = instruction.executeQuery(DROITS_EN_TROP)) {
            resultat.next();
            String compte = resultat.getString(1);
            String enTrop = resultat.getString(2);
            if (!enTrop.isEmpty()) {
                throw new IllegalStateException("Le compte de connexion « " + compte + " » a des droits en trop ("
                        + enTrop + ") : l'application refuse de démarrer (critère 18.11, ADR-0114). Créez le compte "
                        + "d'exécution (outils/sauvegarde/base/compte-d-execution.sh) et réservez le propriétaire du "
                        + "schéma aux migrations (TELESOIN_BD_MIGRATION_UTILISATEUR).");
            }
            JOURNAL.info("Compte d'exécution « {} » séparé du propriétaire du schéma.", compte);
        }
    }
}
