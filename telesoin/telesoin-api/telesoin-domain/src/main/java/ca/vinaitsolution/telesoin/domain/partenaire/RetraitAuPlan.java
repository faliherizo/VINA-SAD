package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Le retrait d'un partenaire nommé au plan, ou de son accès en lecture (ADR-0178) : qui, quand, pourquoi. Un retrait
 * ne s'efface pas; il s'ajoute à ce qu'il retire.
 */
public record RetraitAuPlan(String par, Instant le, String motif) {

    static final int MOTIF_MAXIMAL = 500;

    public RetraitAuPlan {
        motif = motif == null ? null : motif.strip();
        if (par == null || par.isBlank() || le == null || motif == null || motif.isEmpty()
                || motif.length() > MOTIF_MAXIMAL) {
            throw new RegleMetierViolee("refus.domaine.partenaire.retrait-au-plan-dit-qui-quand-pourquoi",
                    "Un retrait dit qui, quand et pourquoi ({{maximum}} caractères au plus pour le motif).",
                    ParametreDeRefus.nombre("maximum", MOTIF_MAXIMAL));
        }
    }
}
