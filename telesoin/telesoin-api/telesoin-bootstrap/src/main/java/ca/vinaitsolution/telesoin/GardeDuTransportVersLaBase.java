package ca.vinaitsolution.telesoin;

import java.sql.Connection;
import java.sql.SQLException;
import java.util.List;
import java.util.Optional;
import javax.sql.DataSource;
import org.slf4j.Logger;
import org.slf4j.LoggerFactory;
import org.springframework.boot.ApplicationArguments;
import org.springframework.boot.ApplicationRunner;
import org.springframework.core.Ordered;

/**
 * Refuse de démarrer une application dont la connexion à la base n'est pas chiffrée et authentifiée
 * (Devis 16.9, ADR-0116).
 *
 * <p>Deux conditions, exigées ensemble : chaque adresse JDBC — celle de l'application et celle des migrations —
 * exige un certificat vérifié contre l'autorité, nom d'hôte compris, et la connexion effectivement ouverte est
 * chiffrée en TLS 1.2 ou plus. Un pilote réglé autrement, ou une base qui accepterait le clair, ne se découvre pas en
 * production : elle empêche le démarrage. Ce qui se vérifie, et comment, dépend du SGBD servi
 * ({@link TransportVersLaBase}, US-609-g).
 */
public class GardeDuTransportVersLaBase implements ApplicationRunner, Ordered {

    private static final Logger JOURNAL = LoggerFactory.getLogger(GardeDuTransportVersLaBase.class);

    private final DataSource source;
    private final List<String> adresses;
    private final boolean exige;
    private final TransportVersLaBase transport;

    public GardeDuTransportVersLaBase(DataSource source, List<String> adresses, boolean exige,
                                     TransportVersLaBase transport) {
        this.source = source;
        this.adresses = List.copyOf(adresses);
        this.exige = exige;
        this.transport = transport;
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
        adresses.stream().filter(adresse -> !transport.verifieLeNom(adresse)).findFirst()
                .ifPresent(adresse -> {
                    throw new IllegalStateException("La connexion à la base doit vérifier son certificat et son nom : "
                            + "ajoutez " + transport.consigne() + " à l'adresse JDBC (Devis 16.9, ADR-0116).");
                });
        try (Connection connexion = source.getConnection()) {
            Optional<String> protocole = transport.protocole(connexion);
            if (protocole.isEmpty()) {
                throw new IllegalStateException("La connexion à la base n'est pas chiffrée en TLS 1.2 ou plus : "
                        + "l'application refuse de démarrer (Devis 16.9, ADR-0116).");
            }
            JOURNAL.info("Connexion à la base chiffrée ({}), certificat et nom vérifiés.", protocole.get());
        }
    }
}
