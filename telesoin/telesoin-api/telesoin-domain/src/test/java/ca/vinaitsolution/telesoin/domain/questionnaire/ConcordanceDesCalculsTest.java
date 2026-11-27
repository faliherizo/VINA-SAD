package ca.vinaitsolution.telesoin.domain.questionnaire;

import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.question;
import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.version;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import java.time.LocalDate;
import java.util.HashMap;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.8, ADR-0140 : une valeur calculée hors ligne qui diffère de celle du serveur passe en conflit. */
@DisplayName("Concordance des calculs de l'appareil et du serveur (6.8)")
class ConcordanceDesCalculsTest {

    private static final VersionQuestionnaire PLAIES = version(Destination.INTERVENANT, List.of(
                    question("SURFACE", TypeQuestion.NUMERIQUE, new ProprietesDuChamp("PLAIES", null, null, null)),
                    question("GRANDE", TypeQuestion.CALCUL,
                            new ProprietesDuChamp("PLAIES", null, Expression.analyser("SURFACE > 10"), null)),
                    question("TOTAL", TypeQuestion.CALCUL,
                            new ProprietesDuChamp(null, null, Expression.analyser("somme(SURFACE)"), null))),
            List.of(Section.repetable("PLAIES", "Plaies", 3)), List.of(), Applicabilite.UNIVERSELLE);

    private static Map<String, String> retenues(Map<String, String> reponses) {
        return EvaluateurDeFormulaire.evaluer(PLAIES, reponses, LocalDate.EPOCH).retenues();
    }

    @Test
    @DisplayName("les mêmes valeurs calculées, aux espaces de bord près, passent")
    void memesValeurs() {
        Map<String, String> appareil = Map.of("SURFACE[1]", "12", "GRANDE[1]", " OUI ", "SURFACE[2]", "4",
                "GRANDE[2]", "NON", "TOTAL", "16");

        assertThatCode(() -> ConcordanceDesCalculs.exiger(PLAIES, appareil, retenues(appareil)))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("une valeur calculée différente est refusée, avec les deux valeurs, pour être revue en conflit")
    void valeurDifferente() {
        Map<String, String> appareil = Map.of("SURFACE[1]", "12", "GRANDE[1]", "OUI", "TOTAL", "13");

        assertThatThrownBy(() -> ConcordanceDesCalculs.exiger(PLAIES, appareil, retenues(appareil)))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("« TOTAL » vaut « 13 » sur l'appareil et « 12 » au serveur : la saisie est gardée en "
                        + "conflit pour être revue.")
                .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif()).get()
                        .extracting(motif -> motif.cle())
                        .isEqualTo("refus.domaine.questionnaire.calcul-different-sur-l-appareil"));
    }

    @Test
    @DisplayName("un calcul que le serveur rend et que l'appareil a tu est un écart, comme l'inverse")
    void calculTuOuInvente() {
        Map<String, String> tu = Map.of("SURFACE[1]", "12", "TOTAL", "12");
        Map<String, String> invente = new LinkedHashMap<>(Map.of("SURFACE[1]", "x", "GRANDE[1]", "NON"));
        Map<String, String> serveur = new HashMap<>(Map.of("SURFACE[1]", "x"));

        assertThatThrownBy(() -> ConcordanceDesCalculs.exiger(PLAIES, tu, retenues(tu)))
                .hasMessageContaining("« GRANDE[1] » vaut «  » sur l'appareil et « OUI » au serveur");
        assertThatThrownBy(() -> ConcordanceDesCalculs.exiger(PLAIES, invente, serveur))
                .hasMessageContaining("« GRANDE[1] » vaut « NON » sur l'appareil et «  » au serveur");
    }

    @Test
    @DisplayName("les réponses saisies, et les clés inconnues, ne sont pas comparées : le moteur les a déjà jugées")
    void reponsesSaisies() {
        Map<String, String> appareil = new HashMap<>();
        appareil.put("SURFACE[1]", " 12");
        appareil.put("FANTOME", null);

        assertThatCode(() -> ConcordanceDesCalculs.exiger(PLAIES, appareil, Map.of("SURFACE[1]", "12", "GRANDE[1]",
                "", "TOTAL", ""))).as("vides de part et d'autre").doesNotThrowAnyException();
    }
}
