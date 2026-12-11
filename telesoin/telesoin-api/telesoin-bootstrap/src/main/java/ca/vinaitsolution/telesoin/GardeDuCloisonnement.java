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
 * Refuse de démarrer une application dont la connexion échappe au cloisonnement de la base (critère 13.9, ADR-0090;
 * SQL Server : ADR-0223, ADR-0228).
 *
 * <p>Une connexion de super-utilisateur, de rôle {@code BYPASSRLS} ou du propriétaire des tables lirait tous les
 * établissements sans que rien ne le signale : le cloisonnement en profondeur serait une intention, non un fait. La
 * garde le vérifie sur une connexion de l'application, sans portée : le cloisonnement doit être actif sur la table des
 * usagers ({@code row_security_active} sur PostgreSQL; prédicat de filtre d'une Security Policy active sur SQL Server),
 * et cette table ne rien rendre. Une base que la garde ne connaît pas (H2 du poste de développement) passe.
 */
public class GardeDuCloisonnement implements ApplicationRunner, Ordered {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GardeDuCloisonnement.class);

    /** Par produit de base de données : rôle de la connexion, cloisonnement actif sur usager, lignes d'usager lues. */
    private static final Map<String, String> VERIFICATIONS = Map.of(
            "PostgreSQL", "select current_user, row_security_active('usager'), (select count(*) from usager)",
            // Le catalogue des politiques est fermé au rôle applicatif : la 308 lui en dit l'état, sans plus.
            "Microsoft SQL Server", """
                    select user_name(), dbo.filtre_de_cloisonnement_actif(N'dbo.usager'),
                           (select count(*) from usager)""");

    private final DataSource source;

    public GardeDuCloisonnement(DataSource source) {
        this.source = source;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void run(ApplicationArguments arguments) throws SQLException {
        try (Connection connexion = source.getConnection()) {
            String verification = VERIFICATIONS.get(connexion.getMetaData().getDatabaseProductName());
            if (verification == null) {
                return;
            }
            try (Statement instruction = connexion.createStatement();
                 ResultSet resultat = instruction.executeQuery(verification)) {
                resultat.next();
                if (!resultat.getBoolean(2) || resultat.getLong(3) != 0) {
                    throw new IllegalStateException("Le rôle « " + resultat.getString(1) + " » échappe à la sécurité "
                            + "au niveau des lignes (cloisonnement actif : " + resultat.getBoolean(2) + ", usagers lus "
                            + "sans portée : " + resultat.getLong(3) + ") : l'application refuse de démarrer (critère "
                            + "13.9, ADR-0090). Vérifiez telesoin.cloisonnement.role-applicatif et la migration 130 "
                            + "(SQL Server : 270 et 308).");
                }
                JOURNAL.info("Cloisonnement de la base actif pour le rôle « {} ».", resultat.getString(1));
            }
        }
    }
}
