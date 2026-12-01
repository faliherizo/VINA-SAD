package ca.vinaitsolution.telesoin.domain.servicerendu;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * L'approbation ou le refus d'une correction (critère 7.5, ADR-0043) : une seule par correction, par une
 * autre personne que son auteur. Un refus dit pourquoi.
 */
public record DecisionSurCorrection(UUID identifiant, UUID version, boolean approuvee, String par, Instant le,
                                    Optional<String> motif) {

    static final int MOTIF_MAXIMAL = 500;

    public DecisionSurCorrection {
        if (identifiant == null || version == null || par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.decision-vise-correction-nomme-son-auteur-sa",
                    "Une décision vise une correction, et nomme son auteur et sa date.");
        }
        motif = motif == null ? Optional.empty() : motif.map(String::strip).filter(texte -> !texte.isEmpty());
        if (!approuvee && motif.isEmpty()) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.refus-dit-pourquoi-motif-obligatoire",
                    "Un refus dit pourquoi : le motif est obligatoire.");
        }
        if (motif.map(String::length).orElse(0) > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.servicerendu.motif-tient-caracteres",
                    "Le motif tient en {{motifMaximal}} caractères.",
                    ParametreDeRefus.texte("motifMaximal", String.valueOf(MOTIF_MAXIMAL)));
        }
    }
}
