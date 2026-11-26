package ca.vinaitsolution.telesoin.domain.tournee;

import java.util.List;

/**
 * Un formulaire que l'intervenant peut remplir hors ligne pendant une visite (critère 6.8 du Devis, ADR-0118) : sa
 * version en vigueur et ses questions, dans l'ordre. N'est emporté que ce que l'appareil sait rendre : un formulaire
 * à calculs, sections répétées ou conditions enrichies se remplit en ligne, et la tournée le dit.
 *
 * @param remplissable faux si l'appareil ne le rend pas : il est nommé, sans ses questions
 */
public record FormulaireDeTournee(String code, int numeroVersion, String titre, boolean remplissable,
                                  List<QuestionDeTournee> questions) {

    /**
     * @param condition la question posée seulement si une précédente a l'une de ces réponses; {@code null} sinon
     */
    public record QuestionDeTournee(String code, String libelle, String aide, String type, boolean obligatoire,
                                    List<ChoixDeTournee> choix, ConditionDeTournee condition) {

        public QuestionDeTournee {
            choix = choix == null ? List.of() : List.copyOf(choix);
        }
    }

    /** Une option de réponse. */
    public record ChoixDeTournee(String code, String libelle) {
    }

    /** La question dont la réponse décide, et les réponses qui la font poser. */
    public record ConditionDeTournee(String codeQuestion, List<String> valeursAttendues) {
    }

    public FormulaireDeTournee {
        questions = questions == null || !remplissable ? List.of() : List.copyOf(questions);
    }
}
