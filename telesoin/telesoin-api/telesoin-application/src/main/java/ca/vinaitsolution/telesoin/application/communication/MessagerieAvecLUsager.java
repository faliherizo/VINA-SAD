package ca.vinaitsolution.telesoin.application.communication;

import ca.vinaitsolution.telesoin.domain.communication.Message;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeFonctionnalite;
import ca.vinaitsolution.telesoin.domain.plateforme.OffreDesFonctionnalites;

/**
 * La messagerie avec l'usager et son proche, fonctionnalité que l'exploitation peut retirer à un établissement
 * (US-567, ADR-0167).
 *
 * <p>L'addenda no 1 (réponse 35) ne l'exige pas, mais exige les communications sécurisées entre intervenants, et avec
 * les partenaires. Retirée, elle ferme donc la messagerie à l'usager et au proche seulement : l'équipe et le personnel
 * du milieu de vie continuent d'échanger sur le fil de l'usager, que celui-ci ne lit plus.
 */
public class MessagerieAvecLUsager {

    public static final CleDeFonctionnalite FONCTIONNALITE =
            new CleDeFonctionnalite("communication", "messagerieUsager");

    private final OffreDesFonctionnalites offre;

    public MessagerieAvecLUsager(OffreDesFonctionnalites offre) {
        this.offre = offre;
    }

    /** @throws ca.vinaitsolution.telesoin.domain.plateforme.FonctionnaliteNonOfferte pour l'usager ou le proche */
    public void exigerPour(ContexteAutorisation contexte) {
        if (Message.RoleAuteur.de(contexte).estLUsagerOuSonProche()) {
            offre.exigerOfferte(contexte, FONCTIONNALITE);
        }
    }
}
