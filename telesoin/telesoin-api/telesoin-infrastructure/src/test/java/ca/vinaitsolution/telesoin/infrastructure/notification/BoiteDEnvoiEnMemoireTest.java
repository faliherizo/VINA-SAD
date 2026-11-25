package ca.vinaitsolution.telesoin.infrastructure.notification;

import ca.vinaitsolution.telesoin.application.doubles.NotificationsEnMemoire;
import ca.vinaitsolution.telesoin.domain.notification.BoiteDEnvoi;
import ca.vinaitsolution.telesoin.domain.notification.NotificationsRecues;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import org.junit.jupiter.api.DisplayName;

/** Le double en mémoire de la boîte d'envoi tient le même contrat que PostgreSQL (ADR-0095). */
@DisplayName("Boîte d'envoi en mémoire : contrat du port (ADR-0095)")
class BoiteDEnvoiEnMemoireTest extends ContratDeLaBoiteDEnvoi {

    private final NotificationsEnMemoire.Boite boite = new NotificationsEnMemoire.Boite();

    @Override
    protected BoiteDEnvoi boite() {
        return boite;
    }

    @Override
    protected NotificationsRecues recues() {
        return boite;
    }

    @Override
    protected IdentifiantEtablissement ici() {
        return IdentifiantEtablissement.capitaleNationale();
    }

    @Override
    protected IdentifiantEtablissement ailleurs() {
        return IdentifiantEtablissement.abitibiTemiscamingue();
    }
}
