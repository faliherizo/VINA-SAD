package ca.vinaitsolution.telesoin.bdd.plateforme;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.ConfigurationAntivirus;
import ca.vinaitsolution.telesoin.ConfigurationDesLiensInternes;
import ca.vinaitsolution.telesoin.ConfigurationDesRoutes;
import ca.vinaitsolution.telesoin.ConfigurationDuCourtierTempsReel;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.CourtierDesDiffusions;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.CourtierEnMemoire;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RelaisVersUnCourtierExterne;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Et;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.GeneralSecurityException;
import java.security.KeyStore;
import java.time.Duration;
import java.util.Base64;

/**
 * Étapes de « l'antivirus et le courtier temps réel ne se joignent qu'en TLS » (US-511, CE-06 à CE-08), des moteurs des
 * routes joints en TLS (US-656, CE-01 et CE-02, ADR-0277) et du choix du courtier des diffusions (US-510, CE-07 et
 * CE-08) — ADR-0131.
 */
public class EtapesDesLiensInternes {

    private ConfigurationAntivirus.ServiceClamAv antivirus;
    private ConfigurationDuCourtierTempsReel.CourtierTempsReel courtier =
            new ConfigurationDuCourtierTempsReel.CourtierTempsReel("", 61613, "", "", "");
    private final ConfigurationDesLiensInternes configuration = new ConfigurationDesLiensInternes();
    private ConfigurationDesRoutes.Adresses routes = configuration.adressesDesRoutes("", "", "");
    private Exception refus;
    private CourtierDesDiffusions retenu;

    /** Une autorité réelle (premier certificat du magasin de la JVM), écrite en PEM. */
    private static String autorite() throws IOException, GeneralSecurityException {
        KeyStore magasin = KeyStore.getInstance(KeyStore.getDefaultType());
        try (var flux = Files.newInputStream(Path.of(System.getProperty("java.home"), "lib", "security", "cacerts"))) {
            magasin.load(flux, null);
        }
        Path fichier = Files.createTempFile("autorite-liens-internes", ".crt");
        fichier.toFile().deleteOnExit();
        Files.writeString(fichier, "-----BEGIN CERTIFICATE-----\n" + Base64.getMimeEncoder(64, "\n".getBytes())
                .encodeToString(magasin.getCertificate(magasin.aliases().nextElement()).getEncoded())
                + "\n-----END CERTIFICATE-----\n");
        return fichier.toString();
    }

    private static ConfigurationAntivirus.ServiceClamAv antivirus(String hote, String autorite) {
        return new ConfigurationAntivirus.ServiceClamAv(hote, 3311, Duration.ofSeconds(2), Duration.ofSeconds(30),
                26_214_400, autorite);
    }

    @Etantdonné("l'antivirus désigné par l'hôte {string} sans autorité des liens internes")
    public void antivirusEnClair(String hote) {
        antivirus = antivirus(hote, "");
    }

    @Etantdonné("l'antivirus désigné par l'hôte {string} avec l'autorité des liens internes")
    public void antivirusChiffre(String hote) throws Exception {
        antivirus = antivirus(hote, autorite());
    }

    @Et("aucun courtier temps réel externe")
    @Etantdonné("aucun hôte de courtier temps réel configuré")
    public void sansCourtier() {
        courtier = new ConfigurationDuCourtierTempsReel.CourtierTempsReel("", 61613, "", "", "");
    }

    @Et("le courtier temps réel externe {string} sans autorité des liens internes")
    public void courtierEnClair(String hote) {
        courtier = new ConfigurationDuCourtierTempsReel.CourtierTempsReel(hote, 61613, "telesoin", "secret", "");
    }

    @Et("le courtier temps réel externe {string} avec l'autorité des liens internes")
    @Etantdonné("l'hôte de courtier temps réel {string} avec l'autorité des liens internes")
    public void courtierChiffre(String hote) throws Exception {
        courtier = new ConfigurationDuCourtierTempsReel.CourtierTempsReel(hote, 61614, "telesoin", "secret",
                autorite());
    }

    @Et("les moteurs des routes joints à {string}, {string} et {string}")
    public void moteursDesRoutes(String geocodeur, String itineraires, String optimiseur) {
        routes = configuration.adressesDesRoutes(geocodeur, itineraires, optimiseur);
    }

    @Quand("l'application démarre en exigeant TLS vers les liens internes")
    public void demarrer() {
        try {
            configuration.gardeDesLiensInternes(antivirus, courtier, routes, true).run(null);
        } catch (Exception leve) {
            refus = leve;
        }
    }

    @Quand("la voie temps réel choisit son courtier")
    public void choisir() {
        retenu = new ConfigurationDuCourtierTempsReel().courtierDesDiffusions(courtier);
    }

    @Alors("le démarrage est refusé en nommant {string}")
    public void refuse(String service) {
        assertThat(refus).isInstanceOf(IllegalStateException.class).hasMessageContaining(service)
                .hasMessageContaining("TLS 1.2");
    }

    @Alors("le démarrage est admis")
    public void admis() {
        assertThat(refus).isNull();
    }

    @Alors("le courtier retenu est {string}")
    public void courtierRetenu(String nature) {
        assertThat(retenu).isInstanceOf("en mémoire".equals(nature) ? CourtierEnMemoire.class
                : RelaisVersUnCourtierExterne.class);
    }
}
