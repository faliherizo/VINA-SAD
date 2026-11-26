package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Ce qu'une surcharge de paramètre vise : un territoire, ou une unité administrative (ADR-0024).
 *
 * <p>Deux niveaux seulement, et c'est voulu : l'équipe n'en est pas un. Une équipe se constitue et se
 * dissout au gré des remplacements; un paramètre qui en dépendrait changerait de valeur sans que
 * personne l'ait décidé. Le territoire et l'unité, eux, sont des structures administratives stables.
 */
public record CibleDeSurcharge(String niveau, String code) {

    public static final String TERRITOIRE = "TERRITOIRE";
    public static final String UNITE = "UNITE";

    public CibleDeSurcharge {
        if (!TERRITOIRE.equals(niveau) && !UNITE.equals(niveau)) {
            throw new RegleMetierViolee(
                    "refus.domaine.organisation.parametre-surcharge-territoire-unite", "Un paramètre se surcharge pour un territoire ou pour une unité administrative.");
        }
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.surcharge-nomme-territoire-unite-vise",
                    "La surcharge nomme le territoire ou l'unité qu'elle vise.");
        }
        code = code.trim().toUpperCase();
    }

    public static CibleDeSurcharge territoire(String code) {
        return new CibleDeSurcharge(TERRITOIRE, code);
    }

    public static CibleDeSurcharge unite(String code) {
        return new CibleDeSurcharge(UNITE, code);
    }

    public boolean estUneUnite() {
        return UNITE.equals(niveau);
    }
}
