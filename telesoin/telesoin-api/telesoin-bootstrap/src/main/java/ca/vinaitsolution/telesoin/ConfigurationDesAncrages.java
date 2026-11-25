package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.journal.AncrerLeJournal;
import ca.vinaitsolution.telesoin.application.journal.VerifierLesAncragesDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.ChaineDuJournal;
import ca.vinaitsolution.telesoin.domain.journal.CoffreDesAncrages;
import ca.vinaitsolution.telesoin.domain.journal.RegistreDesAncres;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.infrastructure.journal.CoffreDesAncragesAbsent;
import ca.vinaitsolution.telesoin.infrastructure.journal.CoffreDesAncragesS3;
import java.io.IOException;
import java.io.InputStream;
import java.net.URI;
import java.net.http.HttpClient;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.security.cert.CertificateFactory;
import java.time.Clock;
import java.time.Duration;
import java.time.Period;
import javax.net.ssl.SSLContext;
import javax.net.ssl.TrustManagerFactory;
import org.springframework.boot.context.properties.ConfigurationProperties;
import org.springframework.boot.context.properties.EnableConfigurationProperties;
import org.springframework.boot.context.properties.bind.DefaultValue;
import org.springframework.context.annotation.Bean;
import org.springframework.context.annotation.Configuration;

/**
 * Témoins externes du journal (Devis 16.14, ADR-0115). Sans adresse, aucun coffre : rien n'est déposé et l'écran le
 * dit; avec une adresse, un stockage S3 à verrou d'objet. Un coffre en clair ({@code http}) fait échouer le démarrage.
 */
@Configuration
@EnableConfigurationProperties(ConfigurationDesAncrages.Coffre.class)
public class ConfigurationDesAncrages {

    @ConfigurationProperties(prefix = "telesoin.journal.ancrage")
    public record Coffre(@DefaultValue("") String adresse, @DefaultValue("telesoin-temoins-du-journal") String seau,
                         @DefaultValue("ca-central-1") String region, @DefaultValue("") String cle,
                         @DefaultValue("") String secret, @DefaultValue("") String autorite,
                         @DefaultValue("P366D") Period verrouMinimal) {
    }

    @Bean
    public CoffreDesAncrages coffreDesAncrages(Coffre coffre, Clock horloge)
            throws IOException, GeneralSecurityException {
        if (coffre.adresse().isBlank()) {
            return new CoffreDesAncragesAbsent();
        }
        URI adresse = URI.create(coffre.adresse().strip());
        if (!"https".equals(adresse.getScheme())) {
            throw new IllegalStateException("Le coffre des témoins du journal se joint en TLS (« https ») : Devis 16.9.");
        }
        if (coffre.cle().isBlank() || coffre.secret().isBlank()) {
            throw new IllegalStateException("Le coffre des témoins du journal exige sa clé d'accès et son secret.");
        }
        return new CoffreDesAncragesS3(new CoffreDesAncragesS3.Reglages(adresse, coffre.seau(), coffre.region(),
                coffre.cle(), coffre.secret(), Duration.ofDays(coffre.verrouMinimal().getDays()
                        + coffre.verrouMinimal().toTotalMonths() * 30)), client(coffre.autorite()), horloge);
    }

    private static HttpClient client(String autorite) throws IOException, GeneralSecurityException {
        HttpClient.Builder client = HttpClient.newBuilder().connectTimeout(Duration.ofSeconds(10))
                .followRedirects(HttpClient.Redirect.NEVER);
        return autorite.isBlank() ? client.build() : client.sslContext(confianceEn(Path.of(autorite))).build();
    }

    private static SSLContext confianceEn(Path autorite) throws IOException, GeneralSecurityException {
        KeyStore magasin = KeyStore.getInstance(KeyStore.getDefaultType());
        magasin.load(null, null);
        try (InputStream certificat = Files.newInputStream(autorite)) {
            magasin.setCertificateEntry("coffre", CertificateFactory.getInstance("X.509").generateCertificate(certificat));
        }
        TrustManagerFactory confiance = TrustManagerFactory.getInstance(TrustManagerFactory.getDefaultAlgorithm());
        confiance.init(magasin);
        SSLContext contexte = SSLContext.getInstance("TLS");
        contexte.init(null, confiance.getTrustManagers(), null);
        return contexte;
    }

    @Bean
    public AncrerLeJournal ancrerLeJournal(CoffreDesAncrages coffre, ChaineDuJournal chaine, RegistreDesAncres ancres,
                                           DepotEtablissements etablissements) {
        return new AncrerLeJournal(coffre, chaine, ancres, etablissements);
    }

    @Bean
    public VerifierLesAncragesDuJournal verifierLesAncragesDuJournal(CoffreDesAncrages coffre, ChaineDuJournal chaine,
                                                                     RegistreDesAncres ancres) {
        return new VerifierLesAncragesDuJournal(coffre, chaine, ancres);
    }
}
