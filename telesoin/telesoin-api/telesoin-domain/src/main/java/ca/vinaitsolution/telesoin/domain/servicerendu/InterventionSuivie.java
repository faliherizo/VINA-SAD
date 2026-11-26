package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Une intervention et ce qu'il en est advenu (critère 5.6 du Devis, ADR-0051) : l'occurrence planifiée, et le
 * statut du dernier constat en vigueur de son service rendu, s'il y en a un (ADR-0043).
 *
 * @param constat le statut de la version en vigueur du service rendu; une correction en attente n'y compte pas
 */
public record InterventionSuivie(InterventionASuivre prevue, Optional<Statut> constat) {

    public InterventionSuivie {
        if (prevue == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.intervention-suivie-porte-son-occurrence",
                    "Une intervention suivie porte son occurrence planifiée.");
        }
        constat = constat == null ? Optional.empty() : constat;
    }

    /**
     * L'état dérivé de l'intervention. Ce qui a été constaté prime : une visite refusée à la porte est refusée,
     * même si elle a été annulée ensuite. Sans constat, une occurrence annulée est annulée, une occurrence tenue
     * par une suspension est suspendue; une occurrence prévue sans aucun participant est non assignée; les
     * autres sont planifiées — déplacées ou non.
     */
    public EtatDeLIntervention etat() {
        if (constat.isPresent()) {
            return EtatDeLIntervention.constate(constat.get().nature());
        }
        if (prevue.situation() == SituationALaPlanification.ANNULEE) {
            return EtatDeLIntervention.ANNULEE;
        }
        if (prevue.situation() == SituationALaPlanification.SUSPENDUE) {
            return EtatDeLIntervention.SUSPENDUE;
        }
        return prevue.estAssignee() ? EtatDeLIntervention.PLANIFIEE : EtatDeLIntervention.NON_ASSIGNEE;
    }
}
