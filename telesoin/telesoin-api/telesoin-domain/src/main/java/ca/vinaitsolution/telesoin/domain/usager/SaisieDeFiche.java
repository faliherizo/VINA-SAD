package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.Optional;

/**
 * Règles de saisie communes aux éléments de la fiche usager : un texte se nettoie de ses blancs, un
 * texte vide n'est pas une valeur, et chaque champ a une longueur bornée — ce que la base impose de
 * toute façon, mais avec un message qui dit quel champ corriger.
 */
final class SaisieDeFiche {

    private SaisieDeFiche() {
    }

    static Optional<String> facultatif(String valeur, int longueurMaximale, String champ) {
        if (valeur == null || valeur.isBlank()) {
            return Optional.empty();
        }
        String propre = valeur.strip();
        if (propre.length() > longueurMaximale) {
            throw new RegleMetierViolee("refus.domaine.usager.tient-caracteres",
                    "{{champ}} tient en {{longueurMaximale}} caractères.",
                    ParametreDeRefus.texte("champ", String.valueOf(champ)),
                    ParametreDeRefus.texte("longueurMaximale", String.valueOf(longueurMaximale)));
        }
        return Optional.of(propre);
    }

    /** Même règle pour un champ déjà facultatif; un {@code Optional} absent vaut un champ vide. */
    @SuppressWarnings("OptionalUsedAsFieldOrParameterType")
    static Optional<String> facultatif(Optional<String> valeur, int longueurMaximale, String champ) {
        return facultatif(valeur == null ? null : valeur.orElse(null), longueurMaximale, champ);
    }

    static String exige(String valeur, int longueurMaximale, String champ) {
        return facultatif(valeur, longueurMaximale, champ)
                .orElseThrow(() -> new RegleMetierViolee("refus.domaine.usager.obligatoire",
                        "{{champ}} est obligatoire.",
                        ParametreDeRefus.texte("champ", String.valueOf(champ))));
    }

    static Optional<String> courriel(Optional<String> valeur, String champ) {
        Optional<String> courriel = facultatif(valeur, 254, champ);
        courriel.filter(adresse -> !estUnCourriel(adresse)).ifPresent(adresse -> {
            throw new RegleMetierViolee("refus.domaine.usager.adresse-courriel",
                    "{{champ}} « {{adresse}} » n'est pas une adresse de courriel.",
                    ParametreDeRefus.texte("champ", String.valueOf(champ)),
                    ParametreDeRefus.texte("adresse", String.valueOf(adresse)));
        });
        return courriel;
    }

    /*
     * Volontairement large : la plateforme n'envoie rien à cette adresse, elle la montre. Le contrôle
     * écarte la faute de frappe évidente — pas d'arobase, un blanc, pas de domaine —, non une adresse
     * inhabituelle.
     */
    private static boolean estUnCourriel(String adresse) {
        int arobase = adresse.indexOf('@');
        return arobase > 0 && arobase == adresse.lastIndexOf('@')
                && adresse.indexOf('.', arobase) > arobase + 1 && !adresse.endsWith(".")
                && adresse.chars().noneMatch(Character::isWhitespace);
    }
}
