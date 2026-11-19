package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Expression refusée à l'analyse : elle ne s'enregistre pas, et l'auteur apprend où corriger.
 *
 * <p>La position est celle du caractère fautif dans le texte saisi, à partir de 0 — la même que
 * rend l'analyseur du navigateur, ce que vérifient les cas partagés.
 */
public class ExpressionInvalide extends RegleMetierViolee {

    private final int position;

    public ExpressionInvalide(String message, int position) {
        super("Expression invalide (position %d) : %s".formatted(position, message));
        this.position = position;
    }

    public int position() {
        return position;
    }
}
