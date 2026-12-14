package ca.vinaitsolution.telesoin.infrastructure.travaux;

import ca.vinaitsolution.telesoin.domain.travaux.CourrierDesTravaux;
import ca.vinaitsolution.telesoin.infrastructure.communication.RelaisDEssai;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;

/** Le contrat du courrier des travaux joué contre l'adaptateur SMTP, sur le relais d'essai (US-651). */
@DisplayName("Avis de travaux SMTP sur relais d'essai — contrat du port (Devis 14.8, US-651)")
class CourrierDesTravauxSmtpContratTest extends ContratDuCourrierDesTravaux {

    private static final ZoneId QUEBEC = ZoneId.of("America/Toronto");
    private final RelaisDEssai relais = new RelaisDEssai();

    @Override
    protected CourrierDesTravaux courrier() {
        return new CourrierDesTravauxSmtp(relais, "telesoin@demonstration.invalid", QUEBEC);
    }

    @Override
    protected CourrierDesTravaux courrierNonConfigure() {
        return new CourrierDesTravauxSmtp(relais, " ", QUEBEC);
    }

    @Override
    protected void tomberEnPanne() {
        relais.tomberEnPanne();
    }

    @Override
    protected List<String> remis() {
        return relais.textes();
    }

    @Override
    protected List<String> destinataires() {
        return relais.destinataires();
    }
}
