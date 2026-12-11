package ca.vinaitsolution.telesoin;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.Map;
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
 *
 * <p>Sur SQL Server (ADR-0228), le compte de connexion est l'utilisateur membre de {@code telesoin_application} : ni
 * administrateur du serveur, ni membre de {@code db_owner} ou {@code db_ddladmin}, sans droit de créer une table, de
 * modifier un schéma ou de lever la Security Policy du cloisonnement. Une base que la garde ne connaît pas passe.
 */
public class GardeDuCompteDExecution implements ApplicationRunner, Ordered {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GardeDuCompteDExecution.class);

    /** Par produit de base de données : compte de connexion, puis la liste de ses droits en trop (vide sinon). */
    private static final Map<String, String> DROITS_EN_TROP = Map.of(
            "PostgreSQL", """
                    select session_user, concat_ws(', ',
                      case when compte.rolsuper then 'super-utilisateur' end,
                      case when compte.rolbypassrls then 'BYPASSRLS' end,
                      case when compte.rolcreaterole then 'création de rôles' end,
                      case when compte.rolcreatedb then 'création de bases' end,
                      case when compte.rolreplication then 'réplication' end,
                      case when exists (select 1 from pg_class objet
                            join pg_namespace espace on espace.oid = objet.relnamespace
                            where espace.nspname in ('public', 'analytique')
                              and pg_has_role(session_user, objet.relowner, 'MEMBER'))
                           then 'propriété du schéma' end,
                      case when has_schema_privilege(session_user, 'public', 'CREATE') then 'création d''objets' end,
                      case when has_database_privilege(session_user, current_database(), 'CREATE')
                           then 'création de schémas' end,
                      case when has_database_privilege(session_user, current_database(), 'TEMPORARY')
                           then 'tables temporaires' end)
                    from pg_roles compte where compte.rolname = session_user""",
            "Microsoft SQL Server", """
                    select suser_sname(), concat_ws(', ',
                      case when is_srvrolemember('sysadmin') = 1 then 'administrateur du serveur' end,
                      case when is_member('db_owner') = 1 then 'propriété de la base' end,
                      case when is_member('db_ddladmin') = 1 then 'administration du schéma' end,
                      case when has_perms_by_name(db_name(), 'DATABASE', 'CREATE TABLE') = 1
                           then 'création de tables' end,
                      case when has_perms_by_name(db_name(), 'DATABASE', 'ALTER ANY SCHEMA') = 1
                           then 'modification des schémas' end,
                      case when has_perms_by_name(db_name(), 'DATABASE', 'ALTER ANY SECURITY POLICY') = 1
                           then 'levée du cloisonnement' end)""");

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
            String droitsEnTrop = DROITS_EN_TROP.get(connexion.getMetaData().getDatabaseProductName());
            if (droitsEnTrop == null) {
                return;
            }
            verifier(connexion, droitsEnTrop);
        }
    }

    private static void verifier(Connection connexion, String droitsEnTrop) throws SQLException {
        try (Statement instruction = connexion.createStatement();
             ResultSet resultat = instruction.executeQuery(droitsEnTrop)) {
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
