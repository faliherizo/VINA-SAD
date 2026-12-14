package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.partenaire.CourrierDesPartenaires;
import java.util.List;
import org.junit.jupiter.api.DisplayName;

/** Le contrat du courrier des partenaires joué contre l'adaptateur SMTP, sur le relais d'essai (US-651). */
@DisplayName("Courrier des partenaires SMTP sur relais d'essai — contrat du port (critère 8.6, US-651)")
class CourrierDesPartenairesSmtpContratTest extends ContratDuCourrierDesPartenaires {

    private final RelaisDEssai relais = new RelaisDEssai();

    @Override
    protected CourrierDesPartenaires courrier() {
        return new CourrierDesPartenairesSmtp(relais, "telesoin@demonstration.invalid");
    }

    @Override
    protected CourrierDesPartenaires courrierNonConfigure() {
        return new CourrierDesPartenairesSmtp(relais, null);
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
