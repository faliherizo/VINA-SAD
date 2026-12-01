package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;

/**
 * L'approbation ou le refus d'une proposition d'épuration : par qui, quand, pourquoi. Un refus se
 * motive toujours; une approbation peut se passer de motif, la proposition disant déjà ce qu'elle
 * détruit.
 */
public record DecisionDEpuration(boolean approuvee, String par, Instant a, Optional<String> motif) {

    public static final int LONGUEUR_DU_MOTIF = 1000;

    public DecisionDEpuration {
        if (par == null || par.isBlank() || a == null || motif == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.decision-epuration-nomme-qui-prise-quand",
                    "Une décision d'épuration nomme qui l'a prise et quand.");
        }
        motif = motif.map(String::strip).filter(texte -> !texte.isEmpty());
        if (!approuvee && motif.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.conservation.refus-epuration-motive",
                    "Un refus d'épuration se motive.");
        }
        if (motif.filter(texte -> texte.length() > LONGUEUR_DU_MOTIF).isPresent()) {
            throw new RegleMetierViolee("refus.domaine.conservation.motif-depasse-caracteres",
                    "Le motif ne dépasse pas {{longueurDuMotif}} caractères.",
                    ParametreDeRefus.texte("longueurDuMotif", String.valueOf(LONGUEUR_DU_MOTIF)));
        }
    }
}
