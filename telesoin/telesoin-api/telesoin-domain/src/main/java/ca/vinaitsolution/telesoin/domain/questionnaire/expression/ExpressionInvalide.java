package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Expression refusée à l'analyse : elle ne s'enregistre pas, et l'auteur apprend où corriger.
 *
 * <p>La position est celle du caractère fautif dans le texte saisi, à partir de 0 — la même que
 * rend l'analyseur du navigateur, ce que vérifient les cas partagés.
 *
 * <p>Le refus encadre son détail : « Expression invalide (position n) : détail ». L'un et l'autre portent leur clé
 * (critère 1.2, ADR-0123, US-604), pour qu'une page servie en anglais lise le refus entier en anglais.
 */
public class ExpressionInvalide extends RegleMetierViolee {

    private final int position;

    /**
     * @param cle        la clé du détail, {@code refus.domaine.questionnaire.expression.<sujet>}
     * @param detail     ce qui ne va pas, en français, ses paramètres écrits {@code {{nom}}}
     * @param position   le caractère fautif, à partir de 0
     * @param parametres les données que le détail cite
     */
    public ExpressionInvalide(String cle, String detail, int position, ParametreDeRefus... parametres) {
        super("refus.domaine.questionnaire.expression-invalide", "Expression invalide (position {{position}}) : {{detail}}",
                ParametreDeRefus.nombre("position", position),
                ParametreDeRefus.motif("detail", MotifDeRefus.de(cle, detail, parametres)));
        this.position = position;
    }

    public int position() {
        return position;
    }
}
