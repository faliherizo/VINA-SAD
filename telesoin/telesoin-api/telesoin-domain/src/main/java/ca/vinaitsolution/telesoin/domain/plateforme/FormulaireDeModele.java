package ca.vinaitsolution.telesoin.domain.plateforme;

import java.util.List;

/**
 * Un formulaire capturé dans un modèle de paramétrage (DYN-06, DYN-07) : la dernière version que
 * l'établissement pilote a publiée, sa destination et sa provenance.
 *
 * <p>Document propre au modèle plutôt que les types du moteur de formulaires, pour deux raisons. Un
 * modèle capturé aujourd'hui doit encore se relire quand le moteur aura évolué; et le module socle
 * des modèles ne dépend pas du module optionnel des questionnaires — c'est ce dernier qui traduit,
 * dans les deux sens.
 *
 * @param destination {@code USAGER} ou {@code INTERVENANT}, tel que le moteur le nomme
 * @param provenance  ce que le pilote a déclaré de l'origine du formulaire, ou {@code null} s'il n'a
 *                    rien déclaré
 */
public record FormulaireDeModele(String code, String titre, String destination, List<QuestionDeModele> questions,
                                 ProvenanceDeModele provenance) {

    public FormulaireDeModele {
        questions = List.copyOf(questions == null ? List.of() : questions);
    }

    /** Une question, avec ses options copiées et sa condition d'affichage éventuelle. */
    public record QuestionDeModele(String code, String libelle, String aide, String type, List<OptionDeModele> options,
                                   boolean obligatoire, ConditionDeModele condition) {

        public QuestionDeModele {
            options = List.copyOf(options == null ? List.of() : options);
        }
    }

    /** Une option de réponse : code stable et libellé. */
    public record OptionDeModele(String code, String libelle) {
    }

    /** La question n'est posée que si la réponse à {@code question} est l'une des {@code valeurs}. */
    public record ConditionDeModele(String question, List<String> valeurs) {

        public ConditionDeModele {
            valeurs = List.copyOf(valeurs == null ? List.of() : valeurs);
        }
    }

    /**
     * Régime de droits déclaré par le pilote. La confirmation du droit d'usage n'en fait jamais
     * partie : elle engage l'établissement qui l'a obtenue, et nul autre.
     */
    public record ProvenanceDeModele(String licence, String source, String reference) {
    }
}
