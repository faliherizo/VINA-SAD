package ca.vinaitsolution.telesoin.domain.soutien;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * Décision de l'établissement sur un accès de soutien, en ajout seul : qui, quand, pourquoi, et pour
 * une approbation, jusqu'à quand.
 *
 * @param finAccordee échéance d'une approbation; absente pour un refus ou une révocation
 */
public record DecisionSurLAcces(NatureDeLaDecision nature, String par, String motif, Instant le,
                                Optional<Instant> finAccordee) {

    public DecisionSurLAcces {
        if (nature == null || par == null || par.isBlank() || le == null || finAccordee == null) {
            throw new RegleMetierViolee("refus.domaine.soutien.decision-porte-nature-auteur-instant",
                    "Une décision porte sa nature, son auteur et son instant.");
        }
        if (motif != null && motif.length() > DemandeDeSoutien.LONGUEUR_DU_MOTIF) {
            throw new RegleMetierViolee("refus.domaine.soutien.motif-compte-plus-caracteres",
                    "Un motif compte au plus {{longueurDuMotif}} caractères.",
                    ParametreDeRefus.texte("longueurDuMotif", String.valueOf(DemandeDeSoutien.LONGUEUR_DU_MOTIF)));
        }
        if (nature != NatureDeLaDecision.APPROBATION && (motif == null || motif.isBlank())) {
            throw new RegleMetierViolee("refus.domaine.soutien.refus-revocation-motive",
                    "Un refus ou une révocation se motive.");
        }
        if ((nature == NatureDeLaDecision.APPROBATION) != finAccordee.filter(le::isBefore).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.soutien.seule-approbation-fixe-echeance-posterieure-decision",
                    "Seule une approbation fixe une échéance, postérieure à la décision.");
        }
    }
}
