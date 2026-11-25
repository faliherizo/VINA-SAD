package ca.vinaitsolution.telesoin.infrastructure.notification;

import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.RecusDeLivraison;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire des reçus de livraison tient le même contrat que PostgreSQL (ADR-0109). */
@DisplayName("Reçus de livraison en mémoire : contrat du port (ADR-0109)")
class RecusDeLivraisonEnMemoireTest extends ContratDesRecusDeLivraison {

    private final NotificationsEnMemoire.Boite boite = new NotificationsEnMemoire.Boite();

    @Override
    protected BoiteDEnvoi boite() {
        return boite;
    }

    @Override
    protected RecusDeLivraison recus() {
        return boite;
    }

    @Override
    protected IdentifiantEtablissement ici() {
        return IdentifiantEtablissement.capitaleNationale();
    }
}
