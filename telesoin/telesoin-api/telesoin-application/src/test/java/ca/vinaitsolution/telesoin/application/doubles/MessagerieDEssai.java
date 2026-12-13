package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemise;
import ca.vinaitsolution.telesoin.domain.usager.CanalDeRemiseIndisponible;
import ca.vinaitsolution.telesoin.domain.usager.MessageDInvitation;
import ca.vinaitsolution.telesoin.domain.usager.MessagerieDesInvitations;
import ca.vinaitsolution.telesoin.domain.usager.RemiseNonAboutie;
import java.util.ArrayList;
import java.util.List;
import java.util.concurrent.atomic.AtomicBoolean;

/**
 * Une messagerie d'invitations en mémoire (US-644) : elle retient chaque message remis, et un essai la rend
 * indisponible ou la fait tomber en panne. Elle tient le contrat du port comme les adaptateurs réels.
 */
public final class MessagerieDEssai implements MessagerieDesInvitations {

    public final List<MessageDInvitation> remis = new ArrayList<>();
    public final AtomicBoolean disponible = new AtomicBoolean(true);
    public final AtomicBoolean enPanne = new AtomicBoolean(false);
    private final CanalDeRemise canal;

    public MessagerieDEssai(CanalDeRemise canal) {
        this.canal = canal;
    }

    @Override
    public CanalDeRemise canal() {
        return canal;
    }

    @Override
    public boolean estDisponible() {
        return disponible.get();
    }

    @Override
    public void remettre(MessageDInvitation message) {
        if (!estDisponible()) {
            throw CanalDeRemiseIndisponible.pour(canal);
        }
        if (enPanne.get()) {
            throw RemiseNonAboutie.pour(canal);
        }
        remis.add(message);
    }
}
