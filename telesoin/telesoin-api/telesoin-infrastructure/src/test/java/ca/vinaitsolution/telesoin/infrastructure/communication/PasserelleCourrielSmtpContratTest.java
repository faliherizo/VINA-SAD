package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.communication.PasserelleDEnvoi;
import java.util.List;
import org.junit.jupiter.api.DisplayName;

/** Le contrat de la passerelle d'envoi joué contre la passerelle SMTP, sur le relais d'essai (US-651). */
@DisplayName("Passerelle courriel SMTP sur relais d'essai — contrat du port (ADR-0059, US-651)")
class PasserelleCourrielSmtpContratTest extends ContratDeLaPasserelleDEnvoi {

    private final RelaisDEssai relais = new RelaisDEssai();

    @Override
    protected PasserelleDEnvoi passerelle() {
        return new PasserelleCourrielSmtp(relais, "telesoin@demonstration.invalid");
    }

    @Override
    protected PasserelleDEnvoi passerelleNonConfiguree() {
        return new PasserelleCourrielSmtp(relais, " ");
    }

    @Override
    protected String destinataire() {
        return "louise.tremblay@exemple.invalid";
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
