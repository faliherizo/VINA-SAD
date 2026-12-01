package ca.vinaitsolution.telesoin.domain.notification;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * La relecture d'un reçu de livraison, telle qu'elle s'ajoute au journal des livraisons (critère 6.5, ADR-0109) :
 * le reçu, l'instant, l'issue et ce que la passerelle en a dit. Le journal reste en ajout seul.
 */
public record ReleveDuRecu(RecuARelire recu, Instant le, Issue issue, String detail) {

    /** L'issue d'un reçu; ces noms s'inscrivent au journal des livraisons, à la suite des tentatives. */
    public enum Issue {
        /** Le message a été remis au service de notifications de l'appareil. */
        RECU_REMIS,
        /** Le service de l'appareil l'a refusé (identifiants, taille, débit). */
        RECU_REFUSE,
        /** L'appareil n'existe plus : son jeton est retiré. */
        RECU_APPAREIL_PERIME,
        /** La passerelle n'a jamais rendu le reçu dans le délai où elle le garde. */
        RECU_INDISPONIBLE
    }

    public ReleveDuRecu {
        if (recu == null || le == null || issue == null || detail == null || detail.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.notification.relecture-recu-nomme-recu-instant-issue-detail",
                    "Une relecture de reçu nomme son reçu, son instant, son issue et son détail.");
        }
    }

    static ReleveDuRecu de(RecuARelire recu, EtatDuRecu etat, Instant maintenant) {
        return switch (etat) {
            case EtatDuRecu.Remis remis -> new ReleveDuRecu(recu, maintenant, Issue.RECU_REMIS,
                    "Reçu de la passerelle : remis au service de l'appareil.");
            case EtatDuRecu.Refuse refuse when refuse.appareilInconnu() -> new ReleveDuRecu(recu, maintenant,
                    Issue.RECU_APPAREIL_PERIME, "Reçu de la passerelle : " + refuse.erreur() + ", jeton retiré.");
            case EtatDuRecu.Refuse refuse -> new ReleveDuRecu(recu, maintenant, Issue.RECU_REFUSE,
                    "Reçu de la passerelle : refus " + refuse.erreur() + ".");
        };
    }

    /** Vrai si l'appareil n'existe plus : son jeton ne doit plus servir. */
    public boolean retireLeJeton() {
        return issue == Issue.RECU_APPAREIL_PERIME;
    }
}
