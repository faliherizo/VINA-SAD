package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import java.util.regex.Pattern;

/**
 * Validation croisée : une règle qui porte sur plusieurs réponses à la fois (critère 4.3 du Devis).
 *
 * <p>« La date de fin suit la date de début », « la somme des heures ne dépasse pas 24 » : chaque
 * réponse prise seule est recevable, c'est leur combinaison qui ne l'est pas. L'expression dit ce
 * qui doit être <strong>vrai</strong>; elle n'est violée que si elle vaut faux. Inconnue — parce
 * qu'une réponse manque encore —, elle ne bloque rien : c'est l'obligation de répondre, non la
 * validation croisée, qui exige les réponses.
 *
 * <p>Le message dit <strong>quoi corriger</strong>, et il est rattaché à une question : c'est sous
 * elle que l'écran l'affiche, et c'est elle que le lecteur d'écran annonce avec l'erreur.
 */
public record ValidationCroisee(String code, Expression expression, String message, String codeQuestion) {

    private static final Pattern CODE = Pattern.compile("^[A-Z0-9][A-Z0-9_-]{0,63}$");

    public ValidationCroisee {
        code = code == null ? null : code.trim().toUpperCase();
        if (code == null || !CODE.matcher(code).matches()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.code-validation-majuscules-chiffres-tirets",
                    "Le code d'une validation est en majuscules, chiffres, tirets ou traits bas.");
        }
        if (expression == null) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.validation-porte-expression",
                    "La validation « {{code}} » porte une expression.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        if (message == null || message.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.validation-dit-quoi-corriger-message-obligatoire",
                    "La validation « {{code}} » dit quoi corriger : le message est obligatoire.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        message = message.trim();
        if (message.length() > 300) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.message-validation-tient-300-caracteres",
                    "Le message d'une validation tient en 300 caractères.");
        }
        if (codeQuestion == null || codeQuestion.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.questionnaire.validation-designe-question-sous-laquelle-message-affiche",
                    "La validation « {{code}} » désigne la question sous laquelle son message s'affiche.",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        codeQuestion = codeQuestion.trim();
    }

    public static ValidationCroisee depuis(String code, String expression, String message, String codeQuestion) {
        return new ValidationCroisee(code, Expression.analyser(expression), message, codeQuestion);
    }
}
