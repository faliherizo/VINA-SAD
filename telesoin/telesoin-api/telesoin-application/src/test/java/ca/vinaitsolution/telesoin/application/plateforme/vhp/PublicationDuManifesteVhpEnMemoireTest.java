package ca.vinaitsolution.telesoin.application.plateforme.vhp;

import ca.vinaitsolution.telesoin.domain.plateforme.vhp.PublicationDuManifesteVhp;
import org.junit.jupiter.api.DisplayName;

@DisplayName("Publication du manifeste VHP : la doublure en mémoire tient le contrat (US-639)")
class PublicationDuManifesteVhpEnMemoireTest extends ContratDeLaPublicationDuManifesteVhp {

    private final PlateformeVhpEnMemoire plateforme = new PlateformeVhpEnMemoire();

    @Override
    protected PublicationDuManifesteVhp port() {
        return plateforme;
    }

    @Override
    protected void mettreEnPanne() {
        plateforme.enPanne(true);
    }

    @Override
    protected String versionAuCatalogue() {
        return plateforme.manifeste().orElseThrow().identite().version();
    }
}
