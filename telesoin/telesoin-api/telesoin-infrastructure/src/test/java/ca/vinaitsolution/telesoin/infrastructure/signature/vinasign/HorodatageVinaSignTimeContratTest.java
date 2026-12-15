package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import ca.vinaitsolution.telesoin.domain.signature.VerificationDuSceau;
import ca.vinaitsolution.telesoin.essais.EssaiDIntegration;
import ca.vinaitsolution.telesoin.infrastructure.signature.ContratDuServiceDeSignatureElectronique;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.AfterAll;
import org.junit.jupiter.api.BeforeAll;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.web.client.RestClient;

/**
 * L'adaptateur VinaSign Time contre le <strong>vrai serveur VinaSign</strong> en conteneur (US-653, ADR-0273) : portée
 * « horodatage », jeton RFC 3161 de l'autorité du bac à sable, vérifié par Télésoin contre la racine de cette autorité.
 */
@EssaiDIntegration
@DisplayName("US-653 — contrat du port de signature : horodatage du vrai VinaSign en conteneur (ADR-0273)")
class HorodatageVinaSignTimeContratTest extends ContratDuServiceDeSignatureElectronique {

    private static BacASableVinaSign bacASable;
    private static HorodatageVinaSignTime vinaSignTime;

    @BeforeAll
    static void demarrer() throws Exception {
        bacASable = BacASableVinaSign.demarrer(BacASableVinaSign.IMAGE_HORODATAGE);
        AccesVinaSign acces = bacASable.enregistrer(SignatureVinaSignSimuleeTest.paireRsa());
        RestClient client = RestClient.create();
        vinaSignTime = new HorodatageVinaSignTime(acces, new JetonsVinaSign(acces, client, Clock.systemUTC(),
                UUID::randomUUID, HorodatageVinaSignTime.PORTEE), AncresDHorodatage.dePem(bacASable.ancre()), client,
                Clock.systemUTC());
    }

    @AfterAll
    static void arreter() {
        if (bacASable != null) {
            bacASable.close();
        }
    }

    @Override
    protected ServiceDeSignatureElectronique service() {
        return vinaSignTime;
    }

    @Test
    @DisplayName("le jeton du vrai serveur porte l'instant attesté par son autorité")
    void instantAtteste() {
        EmpreinteDuContenu empreinte = EmpreinteDuContenu.de("nature=addenda-de-note\nidentifiant=" + UUID.randomUUID());

        VerificationDuSceau verification = vinaSignTime.verifier(empreinte, vinaSignTime.sceller(empreinte));

        assertThat(verification.valide()).isTrue();
        assertThat(verification.horodatage()).hasValueSatisfying(le -> assertThat(le)
                .isCloseTo(Instant.now(), org.assertj.core.api.Assertions.within(Duration.ofMinutes(2))));
    }
}
