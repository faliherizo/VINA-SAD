package ca.vinaitsolution.telesoin.domain.questionnaire;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import java.util.HashMap;
import java.util.HashSet;
import java.util.List;
import java.util.Map;
import java.util.Set;

/**
 * Vérifications de la structure d'un formulaire enrichi (lot A3, ADR-0032), faites avant toute
 * publication : une erreur de structure ne se manifeste en saisie que par une absence — une section
 * vide, un calcul toujours vide, une validation qui ne se déclenche jamais —, c'est-à-dire par rien
 * que l'on remarque.
 */
final class StructureDuFormulaire {

    private StructureDuFormulaire() {
    }

    static void valider(List<Question> questions, List<Section> sections, List<ValidationCroisee> validations) {
        Map<String, Section> parCode = new HashMap<>();
        for (Section section : sections) {
            if (parCode.put(section.code(), section) != null) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.deux-sections-partagent-code",
                        "Deux sections partagent le code « {{section}} ».",
                        ParametreDeRefus.texte("section", String.valueOf(section.code())));
            }
        }
        validerLesSections(questions, parCode);
        validerLesExpressions(questions);
        validerLesValidations(questions, validations);
    }

    /** Chaque section existe, et ses questions se suivent : une section est un bloc, non un pointillé. */
    private static void validerLesSections(List<Question> questions, Map<String, Section> sections) {
        Set<String> fermees = new HashSet<>();
        String courante = null;
        for (Question question : questions) {
            String section = question.section().orElse(null);
            if (section != null && !sections.containsKey(section)) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.rangee-section-qui-existe",
                        "« {{question}} » est rangée dans la section « {{section}} », qui n'existe pas.",
                        ParametreDeRefus.texte("question", String.valueOf(question.code())),
                        ParametreDeRefus.texte("section", String.valueOf(section)));
            }
            if (section != null && !section.equals(courante) && fermees.contains(section)) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.questions-section-suivent-separee-autre-section",
                        "Les questions de la section « {{section}} » se suivent : « {{question}} » en est séparée par une autre section.",
                        ParametreDeRefus.texte("section", String.valueOf(section)),
                        ParametreDeRefus.texte("question", String.valueOf(question.code())));
            }
            if (courante != null && !courante.equals(section)) {
                fermees.add(courante);
            }
            courante = section;
            if (section != null && sections.get(section).repetable() && question.proprietes().source() != null) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.groupe-repetable-donnee-dossier-preremplit-chacune-lignes",
                        "« {{question}} » est dans un groupe répétable : une donnée du dossier ne préremplit pas chacune de ses lignes.",
                        ParametreDeRefus.texte("question", String.valueOf(question.code())));
            }
        }
    }

    /**
     * Les conditions et les calculs ne lisent que des questions <strong>antérieures</strong> : c'est ce
     * qui garantit qu'un seul passage, dans l'ordre de présentation, suffit à tout évaluer, et qu'aucun
     * calcul ne dépend de lui-même.
     */
    private static void validerLesExpressions(List<Question> questions) {
        Map<String, Integer> rangs = new HashMap<>();
        for (int rang = 0; rang < questions.size(); rang++) {
            rangs.put(questions.get(rang).code(), rang);
        }
        for (int rang = 0; rang < questions.size(); rang++) {
            Question question = questions.get(rang);
            ProprietesDuChamp proprietes = question.proprietes();
            exigerAnterieures(question.code(), proprietes.afficherSi(), rangs, rang);
            exigerAnterieures(question.code(), proprietes.calcul(), rangs, rang);
        }
    }

    private static void exigerAnterieures(String code, Expression expression, Map<String, Integer> rangs, int rang) {
        if (expression == null) {
            return;
        }
        for (String lue : expression.references()) {
            Integer rangLu = rangs.get(lue);
            if (rangLu == null) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.lit-qui-question-formulaire",
                        "« {{code}} » lit « {{lue}} », qui n'est pas une question du formulaire.",
                        ParametreDeRefus.texte("code", String.valueOf(code)),
                        ParametreDeRefus.texte("lue", String.valueOf(lue)));
            }
            if (rangLu >= rang) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.lit-qui-vient-apres-condition-calcul-lit",
                        "« {{code}} » lit « {{lue}} », qui vient après elle : une condition ou un calcul ne lit que des questions antérieures.",
                        ParametreDeRefus.texte("code", String.valueOf(code)),
                        ParametreDeRefus.texte("lue", String.valueOf(lue)));
            }
        }
    }

    private static void validerLesValidations(List<Question> questions, List<ValidationCroisee> validations) {
        Set<String> codes = new HashSet<>();
        questions.forEach(question -> codes.add(question.code()));
        Set<String> vues = new HashSet<>();
        for (ValidationCroisee validation : validations) {
            if (!vues.add(validation.code())) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.deux-validations-partagent-code",
                        "Deux validations partagent le code « {{validation}} ».",
                        ParametreDeRefus.texte("validation", String.valueOf(validation.code())));
            }
            if (!codes.contains(validation.codeQuestion())) {
                throw new RegleMetierViolee("refus.domaine.questionnaire.validation-affiche-sous-qui-question",
                        "La validation « {{validation}} » s'affiche sous « {{validation2}} », qui n'est pas une question.",
                        ParametreDeRefus.texte("validation", String.valueOf(validation.code())),
                        ParametreDeRefus.texte("validation2", String.valueOf(validation.codeQuestion())));
            }
            for (String lue : validation.expression().references()) {
                if (!codes.contains(lue)) {
                    throw new RegleMetierViolee("refus.domaine.questionnaire.validation-lit-qui-question",
                            "La validation « {{validation}} » lit « {{lue}} », qui n'est pas une question.",
                            ParametreDeRefus.texte("validation", String.valueOf(validation.code())),
                            ParametreDeRefus.texte("lue", String.valueOf(lue)));
                }
            }
        }
    }
}
