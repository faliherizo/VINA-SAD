package ca.vinaitsolution.telesoin.infrastructure.communication;

import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;

/**
 * Un canal à distance sans fournisseur configuré (US-644) : il se dit indisponible et ne tente rien. C'est l'état
 * honnête d'un déploiement sans relais de courriel, ou sans le fournisseur de textos de l'organisme (⛔ Q-638e) : le
 * personnel l'apprend au moment de choisir, non par l'appel d'un usager qui n'a rien reçu.
 */
public class MessagerieDesInvitationsIndisponible implements MessagerieDesInvitations {

    private final CanalDeRemise canal;

    public MessagerieDesInvitationsIndisponible(CanalDeRemise canal) {
        if (!canal.estADistance()) {
            throw new IllegalArgumentException("Seul un canal à distance a une messagerie : " + canal);
        }
        this.canal = canal;
    }

    @Override
    public CanalDeRemise canal() {
        return canal;
    }

    @Override
    public boolean estDisponible() {
        return false;
    }

    @Override
    public void remettre(MessageDInvitation message) {
        throw CanalDeRemiseIndisponible.pour(canal);
    }
}
