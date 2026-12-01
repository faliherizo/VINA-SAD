package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import java.util.Optional;
import java.util.regex.Pattern;

/**
 * Ce que le lot A3 ajoute à une question (critères 4.3 et 4.4 du Devis, ADR-0032) : sa section, une
 * condition d'affichage exprimée dans le langage d'expressions, un calcul, et la source du dossier
 * qui la préremplit.
 *
 * <p>Tout est facultatif, et l'absence de tout est {@link #AUCUNE} : c'est l'état de chaque question
 * publiée avant le lot, qui se relit donc à l'identique.
 *
 * @param section    code de la section qui contient la question, s'il y en a une
 * @param afficherSi condition d'affichage déclarative; la question n'est posée que si elle vaut vrai
 * @param calcul     expression dont la valeur remplit une question de type {@link TypeQuestion#CALCUL}
 * @param source     code d'une source du dossier qui préremplit la question à l'ouverture
 */
public record ProprietesDuChamp(String section, Expression afficherSi, Expression calcul, String source) {

    public static final ProprietesDuChamp AUCUNE = new ProprietesDuChamp(null, null, null, null);

    private static final Pattern CODE = Pattern.compile("^[A-Z0-9][A-Z0-9_-]{0,63}$");
    private static final Pattern CODE_DE_SOURCE = Pattern.compile("^[A-Z0-9][A-Z0-9_.-]{0,63}$");

    public ProprietesDuChamp {
        section = vide(section) ? null : section.trim().toUpperCase();
        source = vide(source) ? null : source.trim().toUpperCase();
        if (section != null && !CODE.matcher(section).matches()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-section-doit-etre-majuscules-chiffres-tirets",
                    "Le code de section « {{section}} » doit être en majuscules, chiffres, tirets ou traits bas.",
                    ParametreDeRefus.texte("section", String.valueOf(section)));
        }
        if (source != null && !CODE_DE_SOURCE.matcher(source).matches()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-source-code-source-dossier",
                    "Le code de source « {{source}} » n'est pas un code de source du dossier.",
                    ParametreDeRefus.texte("source", String.valueOf(source)));
        }
    }

    /** Analyse les expressions saisies; une chaîne vide vaut absence. */
    public static ProprietesDuChamp depuis(String section, String afficherSi, String calcul, String source) {
        return new ProprietesDuChamp(section, vide(afficherSi) ? null : Expression.analyser(afficherSi),
                vide(calcul) ? null : Expression.analyser(calcul), source);
    }

    public boolean estVide() {
        return section == null && afficherSi == null && calcul == null && source == null;
    }

    public Optional<String> sectionEventuelle() {
        return Optional.ofNullable(section);
    }

    public Optional<Expression> afficherSiEventuel() {
        return Optional.ofNullable(afficherSi);
    }

    public Optional<Expression> calculEventuel() {
        return Optional.ofNullable(calcul);
    }

    public Optional<String> sourceEventuelle() {
        return Optional.ofNullable(source);
    }

    private static boolean vide(String texte) {
        return texte == null || texte.isBlank();
    }
}
