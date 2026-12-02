package ca.vinaitsolution.telesoin.hebergement;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.application.cles.ContratDuServiceDeCles;
import ca.vinaitsolution.telesoin.domain.cles.CleDetruite;
import ca.vinaitsolution.telesoin.domain.cles.CleEnveloppee;
import ca.vinaitsolution.telesoin.domain.cles.ServiceDeCles;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.cles.CoffreDeClesInjoignable;
import java.util.concurrent.atomic.AtomicInteger;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.api.TestInstance;
import org.testcontainers.containers.Container.ExecResult;
import org.testcontainers.junit.jupiter.Testcontainers;

/**
 * Le service de clés sur un coffre OpenBao réel (ADR-0060, ADR-0161), démarré et initialisé par les fichiers livrés
 * du profil « auto-heberge » : même contrat du port que le double en mémoire et l'adaptateur Azure Key Vault sur
 * Lowkey Vault (LSP, erreurs comprises). S'y ajoutent ce que seul le vrai coffre dit : la politique de l'API refuse
 * l'export des clés, le secret AppRole est exigé, une seconde initialisation est refusée.
 */
@EssaiDIntegration
@Testcontainers(disabledWithoutDocker = true)
@TestInstance(TestInstance.Lifecycle.PER_CLASS)
@DisplayName("Service de clés sur OpenBao, en TLS sous AppRole — contrat du port (ADR-0060, ADR-0161)")
class ServiceDeClesSurOpenBaoTest extends ContratDuServiceDeCles {

    private static final AtomicInteger COMPTEUR = new AtomicInteger();
    private CoffreDeClesOpenBaoDEssai coffre;
    private ServiceDeCles service;

    @BeforeAll
    void demarrer() throws Exception {
        coffre = new CoffreDeClesOpenBaoDEssai();
        service = coffre.service();
    }

    @AfterAll
    void arreter() throws Exception {
        if (coffre != null) {
            coffre.close();
        }
    }

    @Override
    protected ServiceDeCles service() {
        return service;
    }

    @Override
    protected IdentifiantEtablissement nouvelEtablissement() {
        return new IdentifiantEtablissement("SQ-BAO" + COMPTEUR.incrementAndGet());
    }

    @Test
    @DisplayName("l'initialisation unique rend une part de descellement; le jeton racine est révoqué; elle ne se rejoue pas")
    void initialisationUnique() throws Exception {
        assertThat(coffre.initialisation()).contains("unseal_keys_b64").contains("root_token");

        ExecResult seconde = coffre.conteneur().execInContainer("sh", "/outils-cles/initialiser-le-coffre-de-cles.sh");
        assertThat(seconde.getExitCode()).isEqualTo(3);
        assertThat(seconde.getStderr()).contains("déjà initialisé");

        String racine = coffre.initialisation().replaceAll("(?s).*\"root_token\"\\s*:\\s*\"([^\"]+)\".*", "$1");
        ExecResult avecLaRacine = coffre.conteneur().execInContainer("env", "BAO_TOKEN=" + racine, "bao", "token",
                "lookup");
        assertThat(avecLaRacine.getExitCode()).as("jeton racine révoqué").isNotZero();
    }

    @Test
    @DisplayName("une enveloppe nomme la version; après rotation la nouvelle enveloppe, l'ancienne désenveloppe")
    void versions() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        CleEnveloppee premiere = service.envelopper(ici, new byte[] {1, 2, 3});

        assertThat(premiere.versionDeCle()).endsWith("/v1");
        assertThat(service.pivoter(ici)).endsWith("/v2");
        assertThat(service.envelopper(ici, new byte[] {4}).versionDeCle()).endsWith("/v2");
        assertThat(service.desenvelopper(ici, premiere)).containsExactly(1, 2, 3);
    }

    @Test
    @DisplayName("détruire une clé déjà détruite ne lève pas; ce qu'elle enveloppait reste illisible")
    void destructionRejouee() {
        IdentifiantEtablissement ici = nouvelEtablissement();
        CleEnveloppee enveloppee = service.envelopper(ici, new byte[32]);
        service.detruire(ici);
        service.detruire(ici);

        assertThatThrownBy(() -> service.desenvelopper(ici, enveloppee)).isInstanceOf(CleDetruite.class);
    }

    @Test
    @DisplayName("un secret AppRole erroné est refusé par le coffre : panne nommée, aucun chiffrement")
    void secretErrone() {
        ServiceDeCles intrus = coffre.service("secret-errone");

        assertThatThrownBy(() -> intrus.envelopper(nouvelEtablissement(), new byte[] {1}))
                .isInstanceOf(CoffreDeClesInjoignable.class).hasMessageContaining("AppRole");
    }

    @Test
    @DisplayName("la politique de l'API refuse l'export et la sauvegarde des clés, et la configuration du coffre")
    void moindrePrivilege() throws Exception {
        IdentifiantEtablissement ici = nouvelEtablissement();
        service.envelopper(ici, new byte[] {1});
        String cle = "telesoin-" + ici.code().toLowerCase();
        String connexion = "BAO_TOKEN=$(bao write -field=token auth/approle/login role_id=\"$TELESOIN_CLES_OPENBAO_ROLE_ID\" "
                + "secret_id=\"$TELESOIN_CLES_OPENBAO_SECRET_ID\") ";

        for (String interdit : new String[] {"bao read transit/export/encryption-key/" + cle,
            "bao read transit/backup/" + cle, "bao secrets list", "bao policy write autre /outils-cles/cles.hcl"}) {
            ExecResult refus = coffre.conteneur().execInContainer("sh", "-c", connexion + interdit);
            assertThat(refus.getExitCode()).as(interdit).isNotZero();
            assertThat(refus.getStderr()).as(interdit).containsIgnoringCase("permission denied");
        }
    }
}
