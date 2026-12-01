package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.regex.Pattern;

/**
 * Section d'un formulaire : un intitulé qui regroupe des questions consécutives, éventuellement
 * répétable (critère 4.3 du Devis).
 *
 * <p>Une section <strong>répétable</strong> est un groupe que l'intervenante remplit autant de fois
 * qu'il le faut — une ligne par plaie, par médicament, par chute. Ses réponses se conservent sous
 * {@code CODE[1]}, {@code CODE[2]}… : le format de la fiche ne change pas, et une fiche sans section
 * se relit comme avant. Le nombre d'occurrences est borné, pour qu'une saisie ne puisse pas enfler
 * sans limite.
 */
public record Section(String code, String libelle, boolean repetable, int maximum) {

    /** Plafond absolu des occurrences d'une section répétable. */
    public static final int MAXIMUM_ABSOLU = 50;
    public static final int MAXIMUM_PAR_DEFAUT = 10;

    private static final Pattern CODE = Pattern.compile("^[A-Z0-9][A-Z0-9_-]{0,63}$");

    public Section {
        code = code == null ? null : code.trim().toUpperCase();
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-section-majuscules-chiffres-tirets-traits",
                    "Le code d'une section est en majuscules, chiffres, tirets ou traits bas.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.section-intitule-c-lui-lit-intervenante",
                    "La section « {{code}} » a un intitulé : c'est lui que lit l'intervenante.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        libelle = libelle.trim();
        if (libelle.length() > 200) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.intitule-section-tient-200-caracteres",
                    "L'intitulé d'une section tient en 200 caractères.");
        }
        if (!repetable) {
            maximum = 1;
        } else if (maximum < 1 || maximum > MAXIMUM_ABSOLU) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.section-repetable-admet-1-occurrences",
                    "Une section répétable admet de 1 à {{maximumAbsolu}} occurrences.",
                    ParametreDeRefus.texte("maximumAbsolu", String.valueOf(MAXIMUM_ABSOLU)));
        }
    }

    public static Section simple(String code, String libelle) {
        return new Section(code, libelle, false, 1);
    }

    public static Section repetable(String code, String libelle, int maximum) {
        return new Section(code, libelle, true, maximum);
    }
}
