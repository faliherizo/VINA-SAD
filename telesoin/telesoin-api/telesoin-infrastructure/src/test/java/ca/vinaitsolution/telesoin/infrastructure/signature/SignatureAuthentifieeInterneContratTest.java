package ca.vinaitsolution.telesoin.infrastructure.signature;

import ca.vinaitsolution.telesoin.application.signature.SignatureAuthentifieeInterne;
import ca.vinaitsolution.telesoin.domain.signature.ServiceDeSignatureElectronique;
import java.time.Clock;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Devis 4.8 — contrat du port de signature : signature authentifiée interne (ADR-0093)")
class SignatureAuthentifieeInterneContratTest extends ContratDuServiceDeSignatureElectronique {

    private final SignatureAuthentifieeInterne interne = new SignatureAuthentifieeInterne(Clock.systemUTC());

    @Override
    protected ServiceDeSignatureElectronique service() {
        return interne;
    }
}
