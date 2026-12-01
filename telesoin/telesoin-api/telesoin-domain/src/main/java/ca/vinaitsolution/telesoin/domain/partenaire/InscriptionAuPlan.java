package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;

/**
 * Qui a inscrit un geste sur les partenaires d'un plan, et quand (ADR-0178) : la nomination d'un partenaire ou
 * l'accord d'un accès. Imputable et daté, sans quoi le geste ne s'inscrit pas.
 */
public record InscriptionAuPlan(String par, Instant le) {

    public InscriptionAuPlan {
        if (par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.partenaire.geste-au-plan-imputable-et-date",
                    "Un geste sur les partenaires d'un plan est imputable et daté.");
        }
    }
}
