package ca.vinaitsolution.telesoin.domain.tournee;

import java.util.List;

/**
 * Un formulaire que l'intervenant peut remplir hors ligne pendant une visite (critère 6.8 du Devis, ADR-0118,
 * ADR-0140) : sa version en vigueur, ses questions dans l'ordre, et ce que l'appareil doit évaluer — sections, calculs,
 * conditions et validations croisées, écrits dans le langage d'expressions de la version {@code langage}.
 *
 * @param remplissable faux si l'appareil ne le rend pas : il est nommé, sans ses questions
 * @param langage      version du langage d'expressions qu'il exige de l'appareil; 0 s'il n'y a rien à évaluer
 */
public record FormulaireDeTournee(String code, int numeroVersion, String titre, boolean remplissable, int langage,
                                  List<QuestionDeTournee> questions, List<SectionDeTournee> sections,
                                  List<ValidationDeTournee> validations) {

    /**
     * @param condition  la question posée seulement si une précédente a l'une de ces réponses; {@code null} sinon
     * @param section    code de sa section; {@code null} hors section
     * @param afficherSi expression qui décide si elle est posée; {@code null} si elle l'est toujours
     * @param calcul     expression de sa valeur, pour une question calculée; {@code null} sinon
     */
    public record QuestionDeTournee(String code, String libelle, String aide, String type, boolean obligatoire,
                                    List<ChoixDeTournee> choix, ConditionDeTournee condition, String section,
                                    String afficherSi, String calcul) {

        public QuestionDeTournee {
            choix = choix == null ? List.of() : List.copyOf(choix);
        }

        /** Une question du moteur d'origine : ni section ni expression. */
        public QuestionDeTournee(String code, String libelle, String aide, String type, boolean obligatoire,
                                 List<ChoixDeTournee> choix, ConditionDeTournee condition) {
            this(code, libelle, aide, type, obligatoire, choix, condition, null, null, null);
        }
    }

    /** Une option de réponse. */
    public record ChoixDeTournee(String code, String libelle) {
    }

    /** La question dont la réponse décide, et les réponses qui la font poser. */
    public record ConditionDeTournee(String codeQuestion, List<String> valeursAttendues) {
    }

    /** Une section; répétable, elle se remplit en lignes {@code CODE[1]} à {@code CODE[maximum]}. */
    public record SectionDeTournee(String code, String libelle, boolean repetable, int maximum) {
    }

    /** Une validation croisée : son expression, et le message affiché sous la question désignée quand elle est fausse. */
    public record ValidationDeTournee(String code, String expression, String message, String codeQuestion) {
    }

    public FormulaireDeTournee {
        questions = questions == null || !remplissable ? List.of() : List.copyOf(questions);
        sections = sections == null || !remplissable ? List.of() : List.copyOf(sections);
        validations = validations == null || !remplissable ? List.of() : List.copyOf(validations);
    }

    /** Un formulaire du moteur d'origine, que tout appareil sait remplir. */
    public FormulaireDeTournee(String code, int numeroVersion, String titre, boolean remplissable,
                               List<QuestionDeTournee> questions) {
        this(code, numeroVersion, titre, remplissable, 0, questions, List.of(), List.of());
    }

    /**
     * Le formulaire tel que l'emporte un appareil qui évalue la version {@code langageDeLAppareil} du langage : s'il en
     * exige une plus récente, il reste nommé mais ne se remplit pas hors ligne — l'appareil calculerait autre chose que
     * le serveur. La version exigée reste dite, pour que l'appareil demande sa mise à jour.
     */
    public FormulaireDeTournee pourUnAppareil(int langageDeLAppareil) {
        if (langage <= langageDeLAppareil) {
            return this;
        }
        return new FormulaireDeTournee(code, numeroVersion, titre, false, langage, List.of(), List.of(), List.of());
    }
}
