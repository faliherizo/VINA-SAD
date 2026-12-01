package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce qu'une passerelle laisse à relire quand elle accepte un message pour un appareil (critère 6.5, ADR-0109) :
 * le ticket qui en désigne le reçu, et le jeton de l'appareil visé. Accepter n'est pas remettre : seule la relecture
 * du reçu dit si APNs ou FCM ont pris le message, ou si l'appareil n'existe plus.
 */
public record RecuAttendu(String ticket, String jeton) {

    static final int TICKET_MAXIMAL = 100;

    public RecuAttendu {
        if (ticket == null || ticket.isBlank() || ticket.length() > TICKET_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.notification.recu-attendu-porte-ticket-passerelle-caracteres-plus",
                    "Un reçu attendu porte le ticket de la passerelle, de {{ticketMaximal}} caractères au plus.",
                    ParametreDeRefus.texte("ticketMaximal", String.valueOf(TICKET_MAXIMAL)));
        }
        if (jeton == null || jeton.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.notification.recu-attendu-nomme-appareil-vise",
                    "Un reçu attendu nomme l'appareil visé.");
        }
    }
}
