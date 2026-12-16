package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.SignatureElectroniqueIndisponible;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import ca.vinaitsolution.telesoin.infrastructure.signature.ContratDuServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.infrastructure.signature.vinasign.SimulateurVinaSign.Panne;
import java.security.KeyPair;
import java.security.interfaces.RSAPrivateKey;
import java.security.interfaces.RSAPublicKey;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.Optional;
import java.util.UUID;
import org.bouncycastle.tsp.TSPAlgorithms;
import org.junit.jupiter.api.AfterEach;
import org.junit.jupiter.api.BeforeEach;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;
import org.junit.jupiter.params.ParameterizedTest;
import org.junit.jupiter.params.provider.CsvSource;
import org.springframework.web.client.RestClient;

/**
 * L'adaptateur VinaSign Time contre le simulateur, qui rend de vrais jetons RFC 3161 d'une autorité d'essai (US-653,
 * ADR-0273) : la suite de contrat du port, puis les jetons qu'il doit refuser.
 */
@DisplayName("US-653 — adaptateur VinaSign Time contre son simulateur (ADR-0273)")
class HorodatageVinaSignTimeSimuleTest extends ContratDuServiceDeSignatureElectronique {

    private static final Instant MAINTENANT = Instant.parse("2026-12-15T22:00:00Z");
    private static final EmpreinteDuContenu EMPREINTE = EmpreinteDuContenu.de("nature=version-de-plan\n");

    private SimulateurVinaSign simulateur;
    private HorodatageVinaSignTime vinaSignTime;

    @BeforeEach
    void demarrer() throws Exception {
        KeyPair cles = SignatureVinaSignSimuleeTest.paireRsa();
        simulateur = new SimulateurVinaSign((RSAPublicKey) cles.getPublic());
        AccesVinaSign acces = new AccesVinaSign(simulateur.adresse(), SimulateurVinaSign.EMETTEUR,
                SimulateurVinaSign.CLIENT, (RSAPrivateKey) cles.getPrivate(), Optional.of("cle-1"));
        RestClient client = RestClient.create();
        Clock horloge = Clock.fixed(MAINTENANT, ZoneOffset.UTC);
        vinaSignTime = new HorodatageVinaSignTime(acces, new JetonsVinaSign(acces, client, horloge, UUID::randomUUID,
                HorodatageVinaSignTime.PORTEE), new AncresDHorodatage(simulateur.horodatage().ancres()), client, horloge);
    }

    @AfterEach
    void arreter() {
        simulateur.close();
    }

    @Override
    protected ServiceDeSignatureElectronique service() {
        return vinaSignTime;
    }

    private static SceauElectronique sceau(String jeton) {
        return new SceauElectronique(HorodatageVinaSignTime.FOURNISSEUR, EMPREINTE, Optional.ofNullable(jeton), false,
                MAINTENANT);
    }

    @Nested
    @DisplayName("au-delà du contrat")
    class AuDelaDuContrat {

        @Test
        @DisplayName("le sceau est horodaté; la vérification dit l'instant attesté, l'autorité et « RFC 3161 »")
        void attestation() {
            SceauElectronique sceau = vinaSignTime.sceller(EMPREINTE);
            assertThat(vinaSignTime.horodate()).isTrue();
            assertThat(sceau.horodate()).isTrue();
            assertThat(sceau.scelleLe()).isEqualTo(MAINTENANT);

            VerificationDuSceau verification = vinaSignTime.verifier(EMPREINTE, sceau);
            assertThat(verification.valide()).isTrue();
            assertThat(verification.horodatage()).contains(SimulateurVinaSign.HORODATAGE);
            assertThat(verification.signataire()).contains("CN=Horodatage simulé");
            assertThat(verification.niveau()).contains("RFC 3161");
        }

        @Test
        @DisplayName("le jeton se vérifie sans VinaSign : le service peut être arrêté")
        void verificationHorsLigne() {
            SceauElectronique sceau = vinaSignTime.sceller(EMPREINTE);
            simulateur.close();
            assertThat(vinaSignTime.verifier(EMPREINTE, sceau).valide()).isTrue();
        }

        @Test
        @DisplayName("un jeton d'une autorité non déclarée, même bien formé, n'est jamais valide ni son heure montrée")
        void autoriteInconnue() {
            String etranger = new AutoriteDHorodatageDEssai("étrangère").jeton(EMPREINTE.hex(), MAINTENANT);
            VerificationDuSceau verification = vinaSignTime.verifier(EMPREINTE, sceau(etranger));
            assertThat(verification.valide()).isFalse();
            assertThat(verification.horodatage()).isEmpty();
            assertThat(verification.niveau()).isEmpty();
        }

        @Test
        @DisplayName("un jeton sans certificat, sur un autre algorithme, émis hors validité, illisible ou absent : invalide")
        void jetonsRefuses() {
            AutoriteDHorodatageDEssai autorite = simulateur.horodatage();
            assertThat(vinaSignTime.verifier(EMPREINTE, sceau(autorite.jeton(EMPREINTE.hex(), MAINTENANT, false)))
                    .valide()).as("sans certificat").isFalse();
            assertThat(vinaSignTime.verifier(EMPREINTE, sceau(autorite.jeton(new byte[48], TSPAlgorithms.SHA384,
                    MAINTENANT, true))).valide()).as("SHA-384").isFalse();
            assertThat(vinaSignTime.verifier(EMPREINTE, sceau(autorite.jeton(EMPREINTE.hex(),
                    MAINTENANT.plus(Duration.ofDays(700)), true))).valide()).as("certificat échu").isFalse();
            assertThat(vinaSignTime.verifier(EMPREINTE, sceau("QUJD")).valide()).as("illisible").isFalse();
            assertThat(vinaSignTime.verifier(EMPREINTE, sceau(null)).valide()).as("absent").isFalse();
        }

        @ParameterizedTest(name = "{0} : indisponible, « {1} »")
        @CsvSource({"SERVEUR_EN_PANNE,ne répond pas", "CORPS_VIDE,aucun jeton d'horodatage",
                "SANS_SIGNATURE,aucun jeton d'horodatage", "JETON_REVOQUE,refusé le jeton",
                "AUTRE_EMPREINTE,ne reconnaît pas"})
        void pannes(Panne panne, String texte) {
            simulateur.panne(panne);
            assertThatThrownBy(() -> vinaSignTime.sceller(EMPREINTE))
                    .isInstanceOf(SignatureElectroniqueIndisponible.class).hasMessageContaining(texte);
        }

        @Test
        @DisplayName("un jeton d'accès révoqué est oublié : l'appel suivant en redemande un")
        void jetonDAccesOublie() {
            simulateur.panne(Panne.JETON_REVOQUE);
            assertThatThrownBy(() -> vinaSignTime.sceller(EMPREINTE)).isInstanceOf(SignatureElectroniqueIndisponible.class);
            simulateur.panne(Panne.AUCUNE);
            vinaSignTime.sceller(EMPREINTE);
            assertThat(simulateur.jetonsEmis()).isEqualTo(2);
        }
    }

    @Nested
    @DisplayName("les autorités déclarées")
    class Ancres {

        @Test
        @DisplayName("plusieurs certificats à la suite, même sur une seule ligne")
        void plusieurs() {
            AutoriteDHorodatageDEssai autre = new AutoriteDHorodatageDEssai("relais");
            String pem = simulateur.horodatage().pem() + autre.pem();
            assertThat(AncresDHorodatage.dePem(pem).certificats()).hasSize(2);
            assertThat(AncresDHorodatage.dePem(pem.replaceAll("\\R", "\\\\n"))).isEqualTo(AncresDHorodatage.dePem(pem));
        }

        @Test
        @DisplayName("aucun certificat, ou un certificat illisible : refusé au démarrage")
        void illisibles() {
            assertThatThrownBy(() -> AncresDHorodatage.dePem("rien")).isInstanceOf(IllegalArgumentException.class)
                    .hasMessageContaining("Aucun certificat");
            assertThatThrownBy(() -> AncresDHorodatage.dePem("-----BEGIN CERTIFICATE-----QUJD-----END CERTIFICATE-----"))
                    .isInstanceOf(IllegalArgumentException.class).hasMessageContaining("illisible");
        }
    }
}
