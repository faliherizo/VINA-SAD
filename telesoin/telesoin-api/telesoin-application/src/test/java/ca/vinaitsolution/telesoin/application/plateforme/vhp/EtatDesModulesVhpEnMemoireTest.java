package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.EtatDesModulesVhp;
import ca.vinaitsolution.telesoin.domain.plateforme.vhp.LocataireVhp;
import org.junit.jupiter.api.DisplayName;

@DisplayName("État des modules VHP : la doublure en mémoire tient le contrat (US-639)")
class EtatDesModulesVhpEnMemoireTest extends ContratDeLEtatDesModulesVhp {

    private final PlateformeVhpEnMemoire plateforme = new PlateformeVhpEnMemoire();

    @Override
    protected EtatDesModulesVhp port() {
        return plateforme;
    }

    @Override
    protected void activer(LocataireVhp locataire) {
        plateforme.activer(locataire);
    }

    @Override
    protected void desactiver(LocataireVhp locataire) {
        plateforme.desactiver(locataire);
    }

    @Override
    protected void mettreEnPanne() {
        plateforme.enPanne(true);
    }
}
