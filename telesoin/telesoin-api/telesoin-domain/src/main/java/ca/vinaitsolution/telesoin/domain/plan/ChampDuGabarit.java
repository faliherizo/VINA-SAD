package ca.vinaitsolution.telesoin.domain.plan;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.Libelles;

/**
 * Un champ d'une section de gabarit (ADR-0142) : son code, ses libellés français et anglais, sa nature et s'il est
 * obligatoire. L'ordre des champs est celui de la section.
 */
public record ChampDuGabarit(String code, Libelles libelles, NatureDeChamp nature, boolean estObligatoire) {

    public ChampDuGabarit {
        code = CodeDeGabarit.exiger(code);
        if (libelles == null || nature == null) {
            throw new RegleMetierViolee("refus.domaine.plan.champ-gabarit-porte-libelles-nature",
                    "Un champ de gabarit porte ses libellés et sa nature.");
        }
    }

    /** Le libellé français, celui que citent les refus. */
    public String libelle() {
        return libelles.francais();
    }
}
