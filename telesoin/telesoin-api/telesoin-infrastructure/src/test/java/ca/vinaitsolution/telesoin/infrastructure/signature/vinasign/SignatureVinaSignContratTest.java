package ca.vinaitsolution.telesoin.infrastructure.signature.vinasign;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.signature.EmpreinteDuContenu;
import ca.vinaitsolution.telesoin.domain.signature.SceauElectronique;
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
 * L'adaptateur VinaSign contre le <strong>vrai serveur VinaSign</strong> en conteneur (ADR-0093) : jeton obtenu par
 * assertion {@code private_key_jwt}, empreinte scellée par le cachet de la plateforme (CMS CAdES), horodatée par
 * l'autorité RFC 3161 du bac à sable, puis vérifiée publiquement. Même suite de contrat que la signature interne.
 */
@EssaiDIntegration
@DisplayName("Devis 4.8 — contrat du port de signature : vrai serveur VinaSign en conteneur (ADR-0093)")
class SignatureVinaSignContratTest extends ContratDuServiceDeSignatureElectronique {

    private static BacASableVinaSign bacASable;
    private static SignatureElectroniqueVinaSign vinaSign;

    @BeforeAll
    static void demarrer() throws Exception {
        bacASable = BacASableVinaSign.demarrer();
        AccesVinaSign acces = bacASable.enregistrer(SignatureVinaSignSimuleeTest.paireRsa());
        RestClient client = RestClient.create();
        vinaSign = new SignatureElectroniqueVinaSign(acces,
                new JetonsVinaSign(acces, client, Clock.systemUTC(), UUID::randomUUID), client, Clock.systemUTC());
    }

    @AfterAll
    static void arreter() {
        if (bacASable != null) {
            bacASable.close();
        }
    }

    @Override
    protected ServiceDeSignatureElectronique service() {
        return vinaSign;
    }

    @Test
    @DisplayName("VinaSign rend un CMS CAdES horodaté par l'autorité tierce, attesté par le cachet de la plateforme")
    void cachetHorodate() {
        EmpreinteDuContenu empreinte = EmpreinteDuContenu.de("nature=note-d-intervention\nidentifiant=" + UUID.randomUUID());
        Instant avant = Instant.now().minus(Duration.ofMinutes(1));

        SceauElectronique sceau = vinaSign.sceller(empreinte);
        VerificationDuSceau verification = vinaSign.verifier(empreinte, sceau);

        assertThat(sceau.horodate()).isTrue();
        assertThat(sceau.signature()).hasValueSatisfying(cms -> assertThat(cms).startsWith("MI"));
        assertThat(verification.valide()).isTrue();
        assertThat(verification.niveau()).contains("CAdES-B-T");
        assertThat(verification.signataire()).hasValueSatisfying(sujet -> assertThat(sujet).contains("Cachet"));
        assertThat(verification.horodatage()).hasValueSatisfying(le -> assertThat(le).isAfter(avant));
    }
}
