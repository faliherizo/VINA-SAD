package ca.vinaitsolution.telesoin.domain.questionnaire.expression;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.EvaluateurDeFormulaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.EvaluationDuFormulaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import java.io.IOException;
import java.nio.charset.StandardCharsets;
import java.nio.file.Files;
import java.nio.file.Path;
import java.time.Instant;
import java.time.LocalDate;
import java.util.ArrayList;
import java.util.HashMap;
import java.util.LinkedHashSet;
import java.util.List;
import java.util.Map;
import java.util.stream.Stream;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.DynamicTest;
import org.junit.jupiter.api.TestFactory;

/**
 * Les cas partagés avec l'évaluateur du navigateur (ADR-0032) : un seul fichier JSON, lu par cette
 * suite et par {@code expressions.spec.ts}. Si l'une des deux implémentations s'écarte, l'une des
 * deux suites échoue — c'est la preuve que le serveur et l'écran rendent le même verdict.
 */
@DisplayName("Langage d'expressions — cas partagés avec le navigateur (critère 4.3)")
class ExpressionsCasPartagesTest {

    static final Path CAS = Path.of("..", "..", "telesoin-ui", "src", "app", "partage",
            "expressions-cas-partages.json");

    @SuppressWarnings("unchecked")
    static Map<String, Object> cas() throws IOException {
        return (Map<String, Object>) LecteurJson.lire(Files.readString(CAS, StandardCharsets.UTF_8));
    }

    @TestFactory
    @SuppressWarnings("unchecked")
    Stream<DynamicTest> expressions() throws IOException {
        Map<String, Object> cas = cas();
        long aujourdhui = LocalDate.parse((String) cas.get("aujourdhui")).toEpochDay();
        List<Map<String, Object>> expressions = (List<Map<String, Object>>) cas.get("expressions");
        assertThat(expressions).as("cas d'expressions lus").hasSizeGreaterThan(100);
        return expressions.stream().map(unCas -> DynamicTest.dynamicTest((String) unCas.get("nom"),
                () -> verifier(unCas, aujourdhui)));
    }

    @SuppressWarnings("unchecked")
    private static void verifier(Map<String, Object> unCas, long aujourdhui) {
        String source = unCas.containsKey("repeter") ? repeter((Map<String, Object>) unCas.get("repeter"))
                : (String) unCas.get("expression");
        if (unCas.containsKey("erreur")) {
            assertThatThrownBy(() -> Expression.analyser(source))
                    .isInstanceOfSatisfying(ExpressionInvalide.class,
                            erreur -> assertThat(erreur.position()).isEqualTo(unCas.get("erreur")));
            return;
        }
        Map<String, Valeur> variables = new HashMap<>();
        ((Map<String, Object>) unCas.getOrDefault("variables", Map.of())).forEach((code, decrite) ->
                variables.put(code, variable((Map<String, Object>) decrite)));
        Valeur resultat = Expression.analyser(source).evaluer(new Environnement() {
            @Override
            public Valeur valeurDe(String code) {
                return variables.getOrDefault(code, Valeur.NUL);
            }

            @Override
            public long aujourdhui() {
                return aujourdhui;
            }
        });
        assertThat(resultat.decrire()).isEqualTo(unCas.get("attendu"));
        if (unCas.containsKey("fiche")) {
            assertThat(Formatage.pourLaFiche(resultat)).isEqualTo(unCas.get("fiche"));
        }
    }

    static String repeter(Map<String, Object> repetition) {
        int fois = (Integer) repetition.get("fois");
        return texte(repetition, "avant") + texte(repetition, "motif").repeat(fois) + texte(repetition, "milieu")
                + texte(repetition, "motifFin").repeat(fois) + texte(repetition, "apres");
    }

    private static String texte(Map<String, Object> repetition, String cle) {
        return (String) repetition.getOrDefault(cle, "");
    }

    @SuppressWarnings("unchecked")
    private static Valeur variable(Map<String, Object> decrite) {
        Question question = new Question("V", "V", null, TypeQuestion.valueOf((String) decrite.get("type")),
                List.of(new Choix("A", "A"), new Choix("B", "B")), false);
        if (decrite.containsKey("valeurs")) {
            return new Valeur.Liste(((List<String>) decrite.get("valeurs")).stream().map(question::valeurDe).toList());
        }
        return question.valeurDe((String) decrite.get("valeur"));
    }

    @TestFactory
    @SuppressWarnings("unchecked")
    Stream<DynamicTest> formulaires() throws IOException {
        Map<String, Object> cas = cas();
        LocalDate jour = LocalDate.parse((String) cas.get("aujourdhui"));
        List<Map<String, Object>> formulaires = (List<Map<String, Object>>) cas.get("formulaires");
        assertThat(formulaires).as("cas de formulaires lus").hasSizeGreaterThanOrEqualTo(5);
        return formulaires.stream().map(unCas -> DynamicTest.dynamicTest((String) unCas.get("nom"), () -> {
            VersionQuestionnaire version = version((Map<String, Object>) unCas.get("definition"));
            EvaluationDuFormulaire evaluation = EvaluateurDeFormulaire.evaluer(version,
                    (Map<String, String>) unCas.get("reponses"), jour);
            Map<String, Object> attendu = (Map<String, Object>) unCas.get("attendu");
            assertThat(evaluation.posees()).containsExactlyElementsOf((List<String>) attendu.get("posees"));
            assertThat(evaluation.retenues()).isEqualTo(attendu.get("retenues"));
            List<List<String>> anomalies = new ArrayList<>(evaluation.anomalies().stream()
                    .map(anomalie -> List.of(anomalie.cle(), anomalie.nature(), anomalie.code())).toList());
            anomalies.sort((a, b) -> String.join("|", a).compareTo(String.join("|", b)));
            assertThat(anomalies).isEqualTo(attendu.get("anomalies"));
        }));
    }

    @SuppressWarnings("unchecked")
    static VersionQuestionnaire version(Map<String, Object> definition) {
        List<Question> questions = ((List<Map<String, Object>>) definition.get("questions")).stream()
                .map(ExpressionsCasPartagesTest::question).toList();
        List<Section> sections = ((List<Map<String, Object>>) definition.getOrDefault("sections", List.of())).stream()
                .map(section -> new Section((String) section.get("code"), (String) section.get("libelle"),
                        (Boolean) section.get("repetable"), (Integer) section.get("maximum"))).toList();
        List<ValidationCroisee> validations = ((List<Map<String, Object>>) definition.getOrDefault("validations",
                List.of())).stream().map(validation -> ValidationCroisee.depuis((String) validation.get("code"),
                (String) validation.get("expression"), (String) validation.get("message"),
                (String) validation.get("codeQuestion"))).toList();
        return new VersionQuestionnaire("CAS", 1, "Cas partagé", questions, List.of(), Instant.EPOCH,
                Destination.INTERVENANT, sections, validations, null);
    }

    @SuppressWarnings("unchecked")
    private static Question question(Map<String, Object> decrite) {
        String code = (String) decrite.get("code");
        List<Choix> choix = ((List<String>) decrite.getOrDefault("choix", List.of())).stream()
                .map(option -> new Choix(option, option)).toList();
        Map<String, Object> condition = (Map<String, Object>) decrite.get("condition");
        return new Question(code, code, null, TypeQuestion.valueOf((String) decrite.get("type")), choix,
                Boolean.TRUE.equals(decrite.get("obligatoire")),
                condition == null ? null : new ConditionAffichage((String) condition.get("codeQuestion"),
                        new LinkedHashSet<>((List<String>) condition.get("valeursAttendues"))),
                ProprietesDuChamp.depuis((String) decrite.get("section"), (String) decrite.get("afficherSi"),
                        (String) decrite.get("calcul"), (String) decrite.get("source")));
    }
}
