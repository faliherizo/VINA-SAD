package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Le compte de l'usager est suspendu (US-645, ADR-0244) : une réémission ne le rouvrirait pas, et le second facteur
 * d'un compte suspendu ne se réinitialise pas. La suspension se lève par sa propre cause — la réinscription au suivi,
 * l'annulation du décès par sa source, l'annulation de la fusion.
 */
public class CompteDUsagerSuspendu extends RegleMetierViolee {

    public CompteDUsagerSuspendu() {
        super("refus.domaine.usager.compte-d-usager-suspendu",
                "Le compte de l'usager est suspendu : il se rétablit par la cause de sa suspension, pas par ce geste.");
    }
}
