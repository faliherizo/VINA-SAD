package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import com.fasterxml.jackson.core.type.TypeReference;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Écriture et relecture de la définition enrichie d'un formulaire (lot A3, ADR-0032), conservée en
 * JSON dans la colonne {@code enrichissement} de la version et du brouillon (Liquibase 079).
 *
 * <p>Le document n'est écrit que par ce code, depuis des types du domaine, et relu vers eux : les
 * expressions sont réanalysées à la lecture, si bien qu'une colonne altérée ne produit pas une
 * expression invalide, mais un refus. Une version du moteur d'origine n'a pas de document
 * ({@code null}) : elle se relit à l'identique.
 */
final class DefinitionEnrichieJson {

    private static final TypeReference<Document> DOCUMENT = new TypeReference<>() {
    };

    private DefinitionEnrichieJson() {
    }

    record Champ(String section, String afficherSi, String calcul, String source) {
    }

    record SectionLue(String code, String libelle, boolean repetable, int maximum) {
    }

    record ValidationLue(String code, String expression, String message, String codeQuestion) {
    }

    record ApplicabiliteLue(Set<String> professions, Set<String> roles, Set<String> services,
                            Set<String> programmes, Set<String> territoires, Set<String> contextes) {
    }

    record Document(Map<String, Champ> champs, List<SectionLue> sections, List<ValidationLue> validations,
                    ApplicabiliteLue applicabilite) {
    }

    /** Ce que la colonne rend au domaine. */
    record Lue(Map<String, ProprietesDuChamp> champs, List<Section> sections, List<ValidationCroisee> validations,
               Applicabilite applicabilite) {

        static final Lue AUCUNE = new Lue(Map.of(), List.of(), List.of(), Applicabilite.UNIVERSELLE);

        /**
         * Propriétés d'une question, à passer à sa construction : une valeur calculée ne se construit pas
         * sans son calcul.
         */
        ProprietesDuChamp proprietesDe(String code) {
            return champs.getOrDefault(code, ProprietesDuChamp.AUCUNE);
        }
    }

    /** Le document, ou {@code null} si la définition n'a rien d'enrichi. */
    static String ecrire(List<Question> questions, List<Section> sections, List<ValidationCroisee> validations,
                         Applicabilite applicabilite) {
        Map<String, Champ> champs = new LinkedHashMap<>();
        questions.stream().filter(question -> !question.proprietes().estVide()).forEach(question -> {
            ProprietesDuChamp proprietes = question.proprietes();
            champs.put(question.code(), new Champ(proprietes.section(), source(proprietes.afficherSi()),
                    source(proprietes.calcul()), proprietes.source()));
        });
        if (champs.isEmpty() && sections.isEmpty() && validations.isEmpty() && applicabilite.estUniverselle()) {
            return null;
        }
        Document document = new Document(champs,
                sections.stream().map(section -> new SectionLue(section.code(), section.libelle(), section.repetable(),
                        section.maximum())).toList(),
                validations.stream().map(validation -> new ValidationLue(validation.code(),
                        validation.expression().source(), validation.message(), validation.codeQuestion())).toList(),
                new ApplicabiliteLue(applicabilite.professions(), applicabilite.roles(), applicabilite.services(),
                        applicabilite.programmes(), applicabilite.territoires(), applicabilite.contextes()));
        return DocumentsJson.ecrire(document);
    }

    static Lue lire(String colonne) {
        if (colonne == null || colonne.isBlank()) {
            return Lue.AUCUNE;
        }
        Document document = DocumentsJson.lire(colonne, DOCUMENT);
        Map<String, ProprietesDuChamp> champs = new LinkedHashMap<>();
        document.champs().forEach((code, champ) -> champs.put(code, ProprietesDuChamp.depuis(champ.section(),
                champ.afficherSi(), champ.calcul(), champ.source())));
        ApplicabiliteLue applicabilite = document.applicabilite();
        return new Lue(champs,
                document.sections().stream().map(section -> new Section(section.code(), section.libelle(),
                        section.repetable(), section.maximum())).toList(),
                document.validations().stream().map(validation -> ValidationCroisee.depuis(validation.code(),
                        validation.expression(), validation.message(), validation.codeQuestion())).toList(),
                new Applicabilite(applicabilite.professions(), applicabilite.roles(), applicabilite.services(),
                        applicabilite.programmes(), applicabilite.territoires(), applicabilite.contextes()));
    }

    private static String source(Expression expression) {
        return expression == null ? null : expression.source();
    }
}
