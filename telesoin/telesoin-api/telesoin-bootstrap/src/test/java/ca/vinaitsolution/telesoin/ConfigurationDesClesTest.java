package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.ConfigurationDesCles.OpenBao;
import ca.vinaitsolution.telesoin.ConfigurationDesCles.ReglagesDesCles;
import ca.vinaitsolution.telesoin.application.cles.SelsAuCoffre;
import ca.vinaitsolution.telesoin.application.evaluation.SelUniqueDeDeveloppement;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesAzureKeyVault;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesIndisponible;
import ca.vinaitsolution.telesoin.infrastructure.cles.ServiceDeClesOpenBao;
import com.azure.core.credential.BasicAuthenticationCredential;
import java.io.IOException;
import java.nio.file.Files;
import java.nio.file.Path;
import java.security.SecureRandom;
import java.time.Clock;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.io.TempDir;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.core.env.StandardEnvironment;

/**
 * Choix du service de clés par configuration (ADR-0060, ADR-0161) : Azure Key Vault (coffre réel ou bac à sable) ou
 * OpenBao, indisponible sans réglage, démarrage refusé — propriété nommée — quand le coffre est obligatoire ou le
 * réglage partiel. Les clients se construisent sans joindre le coffre; le comportement contre le coffre est éprouvé
 * par le contrat du port, sur l'émulateur Lowkey Vault et sur OpenBao.
 */
@DisplayName("Choix du service de clés (ADR-0060, ADR-0161)")
class ConfigurationDesClesTest {

    private static final Clock HORLOGE = Clock.systemUTC();
    private static final OpenBao SANS_OPENBAO = new OpenBao("", "", "transit", "approle", "", "");

    @TempDir
    Path dossier;

    private final ConfigurationDesCles configuration = new ConfigurationDesCles();

    private static ReglagesDesCles azure(String coffre, boolean bacASable, boolean obligatoire) {
        return new ReglagesDesCles("azure", coffre, bacASable, obligatoire, SANS_OPENBAO);
    }

    private static ReglagesDesCles openBao(OpenBao coffre, boolean obligatoire) {
        return new ReglagesDesCles("openbao", "", false, obligatoire, coffre);
    }

    /** Une autorité PEM lisible : celle de la JVM ne convient pas, il faut un fichier. */
    private Path autorite() throws IOException {
        Path fichier = dossier.resolve("ca.crt");
        Files.writeString(fichier, AutoriteDEssai.PEM);
        return fichier;
    }

    private OpenBao openBaoComplet(String adresse) throws IOException {
        return new OpenBao(adresse, autorite().toString(), "transit", "approle", "role", "secret");
    }

    @Test
    @DisplayName("sans coffre, le service se dit indisponible plutôt que de chiffrer par une clé de fortune")
    void sansCoffre() {
        assertThat(configuration.serviceDeCles(azure("", false, false), HORLOGE))
                .isInstanceOf(ServiceDeClesIndisponible.class);
        assertThat(configuration.serviceDeCles(azure(null, true, false), HORLOGE))
                .isInstanceOf(ServiceDeClesIndisponible.class);
        assertThat(configuration.serviceDeCles(openBao(SANS_OPENBAO, false), HORLOGE))
                .isInstanceOf(ServiceDeClesIndisponible.class);
    }

    @Test
    @DisplayName("un coffre réel ou le bac à sable donnent l'adaptateur Azure Key Vault; le fournisseur par défaut est Azure")
    void avecCoffre() {
        assertThat(configuration.serviceDeCles(azure("https://telesoin-cn.vault.azure.net", false, true), HORLOGE))
                .isInstanceOf(ServiceDeClesAzureKeyVault.class);
        assertThat(configuration.serviceDeCles(azure("https://coffre:8443", true, false), HORLOGE))
                .isInstanceOf(ServiceDeClesAzureKeyVault.class);
        assertThat(configuration.serviceDeCles(new ReglagesDesCles(" ", "https://coffre:8443", true, false,
                SANS_OPENBAO), HORLOGE)).isInstanceOf(ServiceDeClesAzureKeyVault.class);
        assertThat(configuration.serviceDeCles(new ReglagesDesCles(null, "", false, false, SANS_OPENBAO), HORLOGE))
                .isInstanceOf(ServiceDeClesIndisponible.class);
    }

    @Test
    @DisplayName("coffre obligatoire (profil prod) et Azure sans adresse : démarrage refusé, propriété nommée")
    void azureObligatoire() {
        assertThatThrownBy(() -> configuration.serviceDeCles(azure("", false, true), HORLOGE))
                .isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.cles.coffre").hasMessageContaining("TELESOIN_COFFRE_DE_CLES");
    }

    @Test
    @DisplayName("un fournisseur inconnu est refusé au démarrage, en disant lesquels sont admis")
    void fournisseurInconnu() {
        assertThatThrownBy(() -> configuration.serviceDeCles(new ReglagesDesCles("vault", "", false, false,
                SANS_OPENBAO), HORLOGE)).isInstanceOf(IllegalStateException.class)
                .hasMessageContaining("telesoin.cles.fournisseur").hasMessageContaining("« vault »")
                .hasMessageContaining("openbao");
    }

    @Test
    @DisplayName("OpenBao complet, en TLS sous l'autorité déclarée : l'adaptateur transit; la casse du fournisseur est libre")
    void openBaoComplet() throws IOException {
        ServiceDeCles service = configuration.serviceDeCles(new ReglagesDesCles(" OpenBao ", "", false, true,
                openBaoComplet("https://cles:8200")), HORLOGE);

        assertThat(service).isInstanceOf(ServiceDeClesOpenBao.class);
    }

    @ParameterizedTest(name = "{0} manquant")
    @CsvSource({
        "telesoin.cles.openbao.adresse,TELESOIN_CLES_OPENBAO_ADRESSE",
        "telesoin.cles.openbao.autorite,TELESOIN_CLES_OPENBAO_AUTORITE",
        "telesoin.cles.openbao.role-id,TELESOIN_CLES_OPENBAO_ROLE_ID",
        "telesoin.cles.openbao.secret-id,TELESOIN_CLES_OPENBAO_SECRET_ID",
        "telesoin.cles.openbao.transit,TELESOIN_CLES_OPENBAO_TRANSIT",
        "telesoin.cles.openbao.approle,TELESOIN_CLES_OPENBAO_APPROLE"})
    @DisplayName("OpenBao incomplet : démarrage refusé en nommant la propriété et sa variable")
    void openBaoIncomplet(String propriete, String variable) throws IOException {
        OpenBao complet = openBaoComplet("https://cles:8200");
        OpenBao incomplet = switch (propriete) {
            case "telesoin.cles.openbao.adresse" -> new OpenBao(" ", complet.autorite(), "transit", "approle", "r", "s");
            case "telesoin.cles.openbao.autorite" -> new OpenBao(complet.adresse(), "", "transit", "approle", "r", "s");
            case "telesoin.cles.openbao.role-id" -> new OpenBao(complet.adresse(), complet.autorite(), "transit",
                    "approle", "", "s");
            case "telesoin.cles.openbao.secret-id" -> new OpenBao(complet.adresse(), complet.autorite(), "transit",
                    "approle", "r", null);
            case "telesoin.cles.openbao.transit" -> new OpenBao(complet.adresse(), complet.autorite(), "", "approle",
                    "r", "s");
            default -> new OpenBao(complet.adresse(), complet.autorite(), "transit", "", "r", "s");
        };

        assertThatThrownBy(() -> configuration.serviceDeCles(openBao(incomplet, false), HORLOGE))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("« openbao »")
                .hasMessageContaining(propriete).hasMessageContaining(variable);
    }

    @Test
    @DisplayName("OpenBao obligatoire sans aucun réglage : refusé, la première propriété manquante nommée")
    void openBaoObligatoire() {
        assertThatThrownBy(() -> configuration.serviceDeCles(openBao(SANS_OPENBAO, true), HORLOGE))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("telesoin.cles.openbao.adresse");
    }

    @Test
    @DisplayName("OpenBao en clair (http) est refusé : un lien interne se joint en TLS (Devis 16.9)")
    void openBaoEnClair() throws IOException {
        OpenBao enClair = openBaoComplet("http://cles:8200");

        assertThatThrownBy(() -> configuration.serviceDeCles(openBao(enClair, true), HORLOGE))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("https://");
    }

    @Test
    @DisplayName("une autorité illisible empêche le démarrage")
    void autoriteIllisible() {
        OpenBao sansFichier = new OpenBao("https://cles:8200", dossier.resolve("absente.crt").toString(), "transit",
                "approle", "r", "s");

        assertThatThrownBy(() -> configuration.serviceDeCles(openBao(sansFichier, true), HORLOGE))
                .isInstanceOf(IllegalStateException.class).hasMessageContaining("absente.crt");
    }

    @Test
    @DisplayName("les réglages OpenBao ne disent jamais le secret AppRole")
    void reglagesSansSecret() {
        assertThat(new OpenBao("https://cles:8200", "/c/ca.crt", "transit", "approle", "role", "secret-x"))
                .hasToString("OpenBao[https://cles:8200, transit, approle]");
    }

    @Test
    @DisplayName("le client de cryptographie d'une version de clé se construit pour le coffre comme pour le bac à sable")
    void cryptographie() {
        BasicAuthenticationCredential identite = new BasicAuthenticationCredential("bac-a-sable", "bac-a-sable");
        String version = "https://coffre:8443/keys/telesoin-sq-cn/0123456789abcdef";
        assertThat(ConfigurationDesCles.cryptographie(version, identite, true)).isNotNull();
        assertThat(ConfigurationDesCles.cryptographie(version, identite, false)).isNotNull();
    }

    /** Un sel au coffre sur le double le plus simple : seul le choix de l'implémentation est éprouvé ici. */
    private static final SelsAuCoffre AU_COFFRE = new SelsAuCoffre(new SelsAuCoffre.Dependances(
            new ServiceDeClesIndisponible(), null, null, new SecureRandom()), Clock.systemUTC());

    @Test
    @DisplayName("sel (ADR-0101) : au coffre dès qu'un coffre est configuré, et toujours en production")
    void selAuCoffre() {
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, true, "sel-de-developpement-non-secret", false))
                .isSameAs(AU_COFFRE);
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, true, "", true)).isSameAs(AU_COFFRE);
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, false, null, true)).isSameAs(AU_COFFRE);
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, false, " ", false)).isSameAs(AU_COFFRE);
    }

    @Test
    @DisplayName("sel : la variable n'est qu'un repli de développement, refusée en production")
    void selDeDeveloppement() {
        assertThat(ConfigurationDesCles.choisirLesSels(AU_COFFRE, false, "sel-de-developpement-non-secret", false))
                .isInstanceOf(SelUniqueDeDeveloppement.class);
        assertThatThrownBy(() -> ConfigurationDesCles.choisirLesSels(AU_COFFRE, true, "sel-fourni-par-variable",
                true)).isInstanceOf(IllegalStateException.class).hasMessageContaining("qu'en développement");
    }

    @Test
    @DisplayName("sel : le coffre compte comme configuré quel qu'en soit le fournisseur, et non s'il est indisponible")
    void selSelonLeService() throws IOException {
        StandardEnvironment developpement = new StandardEnvironment();
        ServiceDeCles openBao = configuration.serviceDeCles(openBao(openBaoComplet("https://cles:8200"), false),
                HORLOGE);

        assertThat(configuration.selsDePseudonymisation(AU_COFFRE, openBao, "sel-de-developpement-non-secret",
                developpement)).isSameAs(AU_COFFRE);
        assertThat(configuration.selsDePseudonymisation(AU_COFFRE, new ServiceDeClesIndisponible(),
                "sel-de-developpement-non-secret", developpement)).isInstanceOf(SelUniqueDeDeveloppement.class);
    }
}
