package ca.vinaitsolution.telesoin;

import java.sql.Connection;
import java.sql.ResultSet;
import java.sql.SQLException;
import java.sql.Statement;
import java.util.List;
import java.util.Locale;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;

/**
 * Refuse de démarrer une application dont la connexion à PostgreSQL n'est pas chiffrée et authentifiée
 * (Devis 16.9, ADR-0116).
 *
 * <p>Deux conditions, exigées ensemble : chaque adresse JDBC — celle de l'application et celle des migrations —
 * demande {@code sslmode=verify-full} (certificat vérifié contre l'autorité, nom d'hôte compris), et la connexion
 * effectivement ouverte est chiffrée en TLS 1.2 ou plus ({@code pg_stat_ssl}). Un pilote réglé autrement, ou une base
 * qui accepterait le clair, ne se découvre pas en production : elle empêche le démarrage.
 */
public class GardeDuTransportVersLaBase implements ApplicationRunner, Ordered {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GardeDuTransportVersLaBase.class);
    private static final List<String> PROTOCOLES_ADMIS = List.of("TLSv1.2", "TLSv1.3");

    private final DataSource source;
    private final List<String> adresses;
    private final boolean exige;

    public GardeDuTransportVersLaBase(DataSource source, List<String> adresses, boolean exige) {
        this.source = source;
        this.adresses = List.copyOf(adresses);
        this.exige = exige;
    }

    @Override
    public int getOrder() {
        return Ordered.HIGHEST_PRECEDENCE;
    }

    @Override
    public void run(ApplicationArguments arguments) throws SQLException {
        if (!exige) {
            return;
        }
        adresses.stream().filter(adresse -> !verifieLeNom(adresse)).findFirst().ifPresent(adresse -> {
            throw new IllegalStateException("La connexion à la base doit vérifier son certificat et son nom : ajoutez "
                    + "« sslmode=verify-full » et « sslrootcert » à l'adresse JDBC (Devis 16.9, ADR-0116).");
        });
        try (Connection connexion = source.getConnection()) {
            String protocole = protocoleDeLaConnexion(connexion);
            if (protocole == null || !PROTOCOLES_ADMIS.contains(protocole)) {
                throw new IllegalStateException("La connexion à la base n'est pas chiffrée en TLS 1.2 ou plus : "
                        + "l'application refuse de démarrer (Devis 16.9, ADR-0116).");
            }
            JOURNAL.info("Connexion à la base chiffrée ({}), certificat et nom vérifiés.", protocole);
        }
    }

    /**
     * Le protocole TLS de cette connexion, ou {@code null} si elle est en clair. La connexion porte le rôle applicatif
     * (ADR-0090), qui ne voit pas la ligne de {@code pg_stat_ssl} de la session ouverte par le compte d'exécution
     * (ADR-0114) : la lecture se fait sous le compte de connexion, le temps d'une transaction annulée
     * ({@code set local role none}), et la connexion retrouve son rôle aussitôt.
     */
    private static String protocoleDeLaConnexion(Connection connexion) throws SQLException {
        boolean validationAutomatique = connexion.getAutoCommit();
        connexion.setAutoCommit(false);
        try (Statement instruction = connexion.createStatement()) {
            instruction.execute("set local role none");
            try (ResultSet resultat = instruction.executeQuery(
                    "select ssl, version from pg_stat_ssl where pid = pg_backend_pid()")) {
                return resultat.next() && resultat.getBoolean(1) ? resultat.getString(2) : null;
            }
        } finally {
            connexion.rollback();
            connexion.setAutoCommit(validationAutomatique);
        }
    }

    static boolean verifieLeNom(String adresse) {
        return adresse != null && adresse.toLowerCase(Locale.ROOT).matches(".*[?&]sslmode=verify-full(&.*)?");
    }
}
