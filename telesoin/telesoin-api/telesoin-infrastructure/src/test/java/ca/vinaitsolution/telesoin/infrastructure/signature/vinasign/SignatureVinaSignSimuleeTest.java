package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import ca.vinaitsolution.telesoin.infrastructure.signature.ContratDuServiceDeSignatureElectronique;
import java.security.KeyPair;
import java.security.KeyPairGenerator;
import java.security.NoSuchAlgorithmException;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Base64;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * L'adaptateur VinaSign contre un simulateur fidèle au contrat de l'API v1 (ADR-0093) : la suite de contrat du port,
 * puis les chemins que le vrai serveur ne laisse pas provoquer (refus du point de jeton, jeton révoqué, panne,
 * réponses incomplètes). Le vrai serveur est éprouvé par {@code SignatureVinaSignContratTest}.
 */
@DisplayName("Devis 4.8 — adaptateur VinaSign contre son simulateur (ADR-0093)")
class SignatureVinaSignSimuleeTest extends ContratDuServiceDeSignatureElectronique {

    static final EmpreinteDuContenu EMPREINTE = EmpreinteDuContenu.de("nature=version-de-plan\n");

    private KeyPair cles;
    private SimulateurVinaSign simulateur;
    private MaitreDuTemps horloge;
    private SignatureElectroniqueVinaSign vinaSign;

    /** Une horloge qu'on avance. */
    static final class MaitreDuTemps extends Clock {

        private Instant maintenant = Instant.parse("2026-11-24T15:00:00Z");

        void avancer(Duration duree) {
            maintenant = maintenant.plus(duree);
        }

        @Override
        public java.time.ZoneId getZone() {
            return ZoneOffset.UTC;
        }

        @Override
        public Clock withZone(java.time.ZoneId zone) {
            return this;
        }

        @Override
        public Instant instant() {
            return maintenant;
        }
    }

    static KeyPair paireRsa() {
        try {
            KeyPairGenerator generateur = KeyPairGenerator.getInstance("RSA");
            generateur.initialize(2048);
            return generateur.generateKeyPair();
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException(absent);
        }
    }

    @BeforeEach
    void demarrer() throws Exception {
        cles = paireRsa();
        simulateur = new SimulateurVinaSign((RSAPublicKey) cles.getPublic());
        horloge = new MaitreDuTemps();
        AccesVinaSign acces = new AccesVinaSign(simulateur.adresse(), SimulateurVinaSign.EMETTEUR,
                SimulateurVinaSign.CLIENT, (RSAPrivateKey) cles.getPrivate(), Optional.of("cle-1"));
        RestClient client = RestClient.create();
        vinaSign = new SignatureElectroniqueVinaSign(acces, new JetonsVinaSign(acces, client, horloge, UUID::randomUUID),
                client, horloge);
    }

    @AfterEach
    void arreter() {
        simulateur.close();
    }

    @Override
    protected ServiceDeSignatureElectronique service() {
        return vinaSign;
    }

    @Nested
    @DisplayName("au-delà du contrat")
    class AuDelaDuContrat {

        @Test
        @DisplayName("le sceau porte le CMS rendu, horodaté, et l'instant de l'horloge; la vérification rend l'attestation")
        void sceauEtAttestation() {
            SceauElectronique sceau = vinaSign.sceller(EMPREINTE);
            assertThat(sceau.fournisseur()).isEqualTo("vinasign");
            assertThat(sceau.horodate()).isTrue();
            assertThat(sceau.scelleLe()).isEqualTo(horloge.instant());
            assertThat(new String(Base64.getDecoder().decode(sceau.signature().orElseThrow())))
                    .isEqualTo("simule:" + EMPREINTE.hex());

            VerificationDuSceau verification = vinaSign.verifier(EMPREINTE, sceau);
            assertThat(verification.signataire()).contains("CN=Cachet simulé");
            assertThat(verification.horodatage()).contains(Instant.parse("2026-11-24T19:50:45Z"));
            assertThat(verification.niveau()).contains("CAdES-B-T");
            assertThat(simulateur.dernierKid()).isEqualTo("cle-1");
        }

        @Test
        @DisplayName("le jeton sert jusqu'à trente secondes de son échéance, puis un nouveau est demandé")
        void jetonEnCache() {
            vinaSign.sceller(EMPREINTE);
            vinaSign.sceller(EMPREINTE);
            assertThat(simulateur.jetonsEmis()).isOne();
            horloge.avancer(Duration.ofSeconds(270));
            vinaSign.sceller(EMPREINTE);
            assertThat(simulateur.jetonsEmis()).isEqualTo(2);
        }

        @Test
        @DisplayName("un rapport sans signature n'est jamais valide, même intègre")
        void rapportSansSignataire() {
            SceauElectronique sceau = vinaSign.sceller(EMPREINTE);
            simulateur.panne(SimulateurVinaSign.Panne.SANS_SIGNATAIRE);
            VerificationDuSceau verification = vinaSign.verifier(EMPREINTE, sceau);
            assertThat(verification.valide()).isFalse();
            assertThat(verification.signataire()).isEmpty();
            assertThat(verification.horodatage()).isEmpty();
            assertThat(verification.niveau()).isEmpty();
        }

        @Test
        @DisplayName("point de jeton qui refuse, ou qui ne rend aucun jeton : indisponible, rien d'inventé")
        void jetonRefuse() {
            simulateur.panne(SimulateurVinaSign.Panne.JETON_REFUSE);
            assertThatThrownBy(() -> vinaSign.sceller(EMPREINTE)).isInstanceOf(SignatureElectroniqueIndisponible.class)
                    .hasMessageContaining("point de jeton");
            simulateur.panne(SimulateurVinaSign.Panne.JETON_VIDE);
            assertThatThrownBy(() -> vinaSign.sceller(EMPREINTE)).isInstanceOf(SignatureElectroniqueIndisponible.class)
                    .hasMessageContaining("aucun jeton");
        }

        @Test
        @DisplayName("un jeton révoqué est oublié : l'appel suivant en redemande un")
        void jetonRevoque() {
            vinaSign.sceller(EMPREINTE);
            simulateur.panne(SimulateurVinaSign.Panne.JETON_REVOQUE);
            assertThatThrownBy(() -> vinaSign.sceller(EMPREINTE)).isInstanceOf(SignatureElectroniqueIndisponible.class)
                    .hasMessageContaining("refusé le jeton");
            simulateur.panne(SimulateurVinaSign.Panne.AUCUNE);
            vinaSign.sceller(EMPREINTE);
            assertThat(simulateur.jetonsEmis()).isEqualTo(2);
        }

        @Test
        @DisplayName("serveur en panne, réponse vide ou sans signature : indisponible")
        void pannes() {
            simulateur.panne(SimulateurVinaSign.Panne.SERVEUR_EN_PANNE);
            assertThatThrownBy(() -> vinaSign.sceller(EMPREINTE)).isInstanceOf(SignatureElectroniqueIndisponible.class)
                    .hasMessageContaining("ne répond pas");
            simulateur.panne(SimulateurVinaSign.Panne.CORPS_VIDE);
            assertThatThrownBy(() -> vinaSign.sceller(EMPREINTE)).isInstanceOf(SignatureElectroniqueIndisponible.class)
                    .hasMessageContaining("rien répondu");
            simulateur.panne(SimulateurVinaSign.Panne.SANS_SIGNATURE);
            assertThatThrownBy(() -> vinaSign.sceller(EMPREINTE)).isInstanceOf(SignatureElectroniqueIndisponible.class)
                    .hasMessageContaining("aucune signature");
        }

        @Test
        @DisplayName("serveur injoignable : indisponible")
        void injoignable() {
            simulateur.close();
            assertThatThrownBy(() -> vinaSign.sceller(EMPREINTE)).isInstanceOf(SignatureElectroniqueIndisponible.class);
        }
    }
}
