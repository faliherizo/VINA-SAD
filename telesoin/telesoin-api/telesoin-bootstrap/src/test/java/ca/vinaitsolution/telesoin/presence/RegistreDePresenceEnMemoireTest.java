package ca.vinaitsolution.telesoin.presence;

import ca.vinaitsolution.telesoin.domain.communication.RegistreDePresence;
import ca.vinaitsolution.telesoin.infrastructure.tempsreel.RegistreDePresenceEnMemoire;
import org.junit.jupiter.api.DisplayName;
import org.springframework.web.socket.messaging.SessionConnectedEvent;
import org.springframework.web.socket.messaging.SessionDisconnectEvent;

@DisplayName("Présence en mémoire — contrat du registre (une instance)")
class RegistreDePresenceEnMemoireTest implements ContratDuRegistreDePresence {

    private final RegistreDePresenceEnMemoire registre = new RegistreDePresenceEnMemoire();

    @Override
    public RegistreDePresence registre() {
        return registre;
    }

    @Override
    public void surConnexion(SessionConnectedEvent evenement) {
        registre.surConnexion(evenement);
    }

    @Override
    public void surDeconnexion(SessionDisconnectEvent evenement) {
        registre.surDeconnexion(evenement);
    }
}
