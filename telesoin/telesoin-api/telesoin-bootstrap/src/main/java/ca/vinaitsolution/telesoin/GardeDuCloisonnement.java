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
 * Refuse de démarrer une application dont la connexion à PostgreSQL échappe à la sécurité au niveau des lignes
 * (critère 13.9, ADR-0090).
 *
 * <p>Une connexion de super-utilisateur, de rôle {@code BYPASSRLS} ou du propriétaire des tables lirait tous les
 * établissements sans que rien ne le signale : le cloisonnement en profondeur serait une intention, non un fait. La
 * garde le vérifie sur une connexion de l'application, sans portée : {@code row_security_active} doit être vrai, et la
 * table des usagers ne rien rendre.
 */
public class GardeDuCloisonnement implements ApplicationRunner, Ordered {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GardeDuCloisonnement.class);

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
            if (!"PostgreSQL".equals(connexion.getMetaData().getDatabaseProductName())) {
                return;
            }
            try (Statement instruction = connexion.createStatement();
                 ResultSet resultat = instruction.executeQuery("select current_user, row_security_active('usager'), "
                         + "(select count(*) from usager)")) {
                resultat.next();
                if (!resultat.getBoolean(2) || resultat.getLong(3) != 0) {
                    throw new IllegalStateException("Le rôle « " + resultat.getString(1) + " » échappe à la sécurité "
                            + "au niveau des lignes : l'application refuse de démarrer (critère 13.9, ADR-0090). "
                            + "Vérifiez telesoin.cloisonnement.role-applicatif et la migration 130.");
                }
                JOURNAL.info("Cloisonnement de la base actif pour le rôle « {} ».", resultat.getString(1));
            }
        }
    }
}
