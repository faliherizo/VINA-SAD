package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Les textes qu'une description de format porte (critère 9.1, ADR-0110) : courts, sur une ligne, sans caractère de
 * contrôle, et jamais le début d'une formule de tableur — ils s'affichent, s'exportent et se relisent.
 */
final class TexteDeFormat {

    private static final String DEBUTS_DE_FORMULE = "=+-@";

    private TexteDeFormat() {
    }

    static String exiger(String valeur, int maximum, String quoi) {
        String propre = valeur == null ? "" : valeur.strip();
        if (propre.isEmpty() || propre.length() > maximum) {
            throw new RegleMetierViolee("refus.domaine.facturation.tient-1-caracteres",
                    "{{quoi}} tient en 1 à {{maximum}} caractères.",
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)),
                    ParametreDeRefus.texte("maximum", String.valueOf(maximum)));
        }
        if (aUnControle(propre) || debuteUneFormule(propre)) {
            throw new RegleMetierViolee("refus.domaine.facturation.commence-tient-ligne",
                    "{{quoi}} ne commence pas par =, +, - ou @, et tient sur une ligne.",
                    ParametreDeRefus.texte("quoi", String.valueOf(quoi)));
        }
        return propre;
    }

    static boolean aUnControle(String texte) {
        return texte.chars().anyMatch(Character::isISOControl);
    }

    static boolean debuteUneFormule(String texte) {
        return !texte.isEmpty() && DEBUTS_DE_FORMULE.indexOf(texte.charAt(0)) >= 0;
    }
}
