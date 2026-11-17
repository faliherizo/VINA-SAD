package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.util.List;
import java.util.Optional;

/**
 * Question d'un questionnaire.
 *
 * <p>Les choix sont validés à la construction : un questionnaire dont un choix serait absent
 * produirait une réponse inexploitable, ce qui ne se découvre qu'en analysant les données — trop
 * tard pour un projet d'évaluation de quatorze mois.
 *
 * <p>Le <strong>texte d'aide</strong> est repris du filtre d'orientation du socle existant, dont le
 * modèle de question porte une {@code description} à côté de son {@code texte}. Il sert à ce qu'une
 * question reste courte tout en demeurant compréhensible : « Vos sécrétions ont-elles changé de
 * couleur ? » se pose en une ligne, et l'explication de ce qu'on entend par là se lit dessous, par
 * qui en a besoin. Reformuler la question pour y loger l'explication produit des libellés que
 * personne ne lit jusqu'au bout.
 */
public record Question(String code, String libelle, String aide, TypeQuestion type,
                       List<Choix> choix, boolean obligatoire, ConditionAffichage condition) {

    public Question {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("Le code d'une question est obligatoire.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("Le libellé d'une question est obligatoire.");
        }
        if (type == null) {
            throw new RegleMetierViolee("Le type d'une question est obligatoire.");
        }
        aide = aide == null || aide.isBlank() ? null : aide.trim();
        choix = choix == null ? List.of() : List.copyOf(choix);

        if (type.exigeDesChoix() && choix.size() < 2) {
            throw new RegleMetierViolee(
                    "Une question de type « %s » exige au moins deux choix.".formatted(type.libelle()));
        }
        long codesDistincts = choix.stream().map(Choix::code).distinct().count();
        if (codesDistincts != choix.size()) {
            throw new RegleMetierViolee(
                    "Deux options de réponse ne peuvent pas partager le même code : la réponse "
                            + "recueillie serait inattribuable à l'analyse.");
        }
    }

    /** Question toujours posée — la forme la plus courante, et celle qu'on veut par défaut. */
    public Question(String code, String libelle, String aide, TypeQuestion type,
                    List<Choix> choix, boolean obligatoire) {
        this(code, libelle, aide, type, choix, obligatoire, null);
    }

    public static Question ouiNon(String code, String libelle, boolean obligatoire) {
        return new Question(code, libelle, null, TypeQuestion.OUI_NON, List.of(), obligatoire);
    }

    public static Question echelle(String code, String libelle, List<String> graduations) {
        return new Question(code, libelle, null, TypeQuestion.ECHELLE,
                graduations.stream().map(Choix::depuisLeLibelle).toList(), true);
    }

    /** La même question, posée seulement si la condition est satisfaite. */
    public Question conditionnee(ConditionAffichage condition) {
        return new Question(code, libelle, aide, type, choix, obligatoire, condition);
    }

    public Optional<ConditionAffichage> conditionEventuelle() {
        return Optional.ofNullable(condition);
    }

    /**
     * Cette question est-elle posée, au vu des réponses déjà données ?
     *
     * <p>Sans condition, elle l'est toujours : c'est le cas de la très grande majorité, et faire
     * porter à l'auteur le poids de déclarer « toujours » n'apporterait rien.
     */
    public boolean estPoseeAvec(java.util.Map<String, String> reponses) {
        return condition == null || condition.estSatisfaitePar(reponses);
    }

    public Optional<String> texteDAide() {
        return Optional.ofNullable(aide);
    }

    /** Libellés des options, dans l'ordre de présentation — ce que l'usager lit. */
    public List<String> libellesDesChoix() {
        return choix.stream().map(Choix::libelle).toList();
    }

    /**
     * Une valeur est-elle recevable pour cette question ?
     *
     * <p>La valeur attendue est le <strong>code</strong> de l'option, non son libellé : c'est le
     * code qui est conservé, et c'est lui qui doit rester stable quand la formulation évolue.
     */
    public boolean accepte(String valeur) {
        if (valeur == null || valeur.isBlank()) {
            return !obligatoire;
        }
        return switch (type) {
            case OUI_NON -> "OUI".equalsIgnoreCase(valeur) || "NON".equalsIgnoreCase(valeur);
            case ECHELLE, CHOIX_UNIQUE ->
                    choix.stream().anyMatch(option -> option.code().equalsIgnoreCase(valeur));
            case NUMERIQUE -> valeur.matches("-?\\d+([.,]\\d+)?");
            case TEXTE -> true;
        };
    }
}
