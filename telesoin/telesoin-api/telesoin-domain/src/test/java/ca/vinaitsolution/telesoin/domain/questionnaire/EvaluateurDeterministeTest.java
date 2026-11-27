package ca.vinaitsolution.telesoin.domain.questionnaire;

import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.question;
import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.version;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * ADR-0140 : deux comportements du moteur que les vecteurs de conformité ont révélés ambigus, fixés ici. L'ordre des
 * anomalies ne dépend plus de l'ordre (aléatoire) des clés reçues; un rang à zéro de tête est refusé au lieu de faire
 * disparaître sa réponse.
 */
@DisplayName("Évaluateur de formulaire déterministe (ADR-0140)")
class EvaluateurDeterministeTest {

    private static final VersionQuestionnaire GROUPE = version(Destination.INTERVENANT, List.of(
                    question("ITEM", TypeQuestion.TEXTE, new ProprietesDuChamp("G", null, null, null))),
            List.of(Section.repetable("G", "Groupe", 9)), List.of(), Applicabilite.UNIVERSELLE);

    private static List<String> anomalies(Map<String, String> reponses) {
        return EvaluateurDeFormulaire.evaluer(GROUPE, reponses, LocalDate.EPOCH).anomalies().stream()
                .map(EvaluationDuFormulaire.Anomalie::cle).toList();
    }

    @Test
    @DisplayName("les anomalies suivent l'ordre lexicographique des clés, quel que soit l'ordre de réception")
    void ordreStable() {
        Map<String, String> dansUnSens = new LinkedHashMap<>();
        dansUnSens.put("ZETA", "1");
        dansUnSens.put("ALPHA", "2");
        dansUnSens.put("ITEM", "3");
        Map<String, String> dansLAutre = new LinkedHashMap<>();
        dansLAutre.put("ITEM", "3");
        dansLAutre.put("ALPHA", "2");
        dansLAutre.put("ZETA", "1");

        assertThat(anomalies(dansUnSens)).containsExactly("ALPHA", "ITEM", "ZETA");
        assertThat(anomalies(dansLAutre)).isEqualTo(anomalies(dansUnSens));
    }

    @Test
    @DisplayName("un rang à zéro de tête est refusé, et le refus le dit; la ligne n'est pas comptée")
    void rangAZeroDeTete() {
        EvaluationDuFormulaire evaluation = EvaluateurDeFormulaire.evaluer(GROUPE, Map.of("ITEM[03]", "a"),
                LocalDate.EPOCH);

        assertThat(evaluation.occurrences()).containsEntry("G", 0);
        assertThat(evaluation.anomalies()).extracting(EvaluationDuFormulaire.Anomalie::message)
                .containsExactly("Le rang d'une ligne s'écrit sans zéro de tête : ITEM[03].");
        assertThatThrownBy(evaluation::exigerValide).isInstanceOf(RegleMetierViolee.class)
                .hasMessageContaining("ITEM[03]");
    }
}
