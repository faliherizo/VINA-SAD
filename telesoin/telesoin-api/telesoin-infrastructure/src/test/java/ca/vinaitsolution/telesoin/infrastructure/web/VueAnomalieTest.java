package ca.vinaitsolution.telesoin.infrastructure.web;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.partage.MotifDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.questionnaire.EvaluationDuFormulaire;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

@DisplayName("Essai d'un formulaire enrichi : l'anomalie garde son contrat d'avant US-604 (ADR-0208)")
class VueAnomalieTest {

    @Test
    @DisplayName("une anomalie de l'évaluateur rend son message français déjà composé, sans sa clé de traduction")
    void anomalieDeLEvaluateur() {
        EvaluationDuFormulaire.Anomalie anomalie = new EvaluationDuFormulaire.Anomalie("poids", "OBLIGATOIRE", null,
                MotifDeRefus.de("refus.domaine.questionnaire.anomalie.obligatoire",
                        "« {{libelle}} » est obligatoire.", ParametreDeRefus.texte("libelle", "Poids")));

        FormulairesEnrichisController.VueAnomalie vue = FormulairesEnrichisController.VueAnomalie.de(anomalie);

        assertThat(vue).isEqualTo(new FormulairesEnrichisController.VueAnomalie("poids", "OBLIGATOIRE", null,
                "« Poids » est obligatoire."));
    }

    @Test
    @DisplayName("une validation croisée rend le message saisi par l'administration, tel quel")
    void validationCroisee() {
        FormulairesEnrichisController.VueAnomalie vue = FormulairesEnrichisController.VueAnomalie.de(
                EvaluationDuFormulaire.Anomalie.deValidation("fin", "FIN_APRES_DEBUT", "La fin suit le début."));

        assertThat(vue.message()).isEqualTo("La fin suit le début.");
        assertThat(vue.code()).isEqualTo("FIN_APRES_DEBUT");
        assertThat(vue.cle()).isEqualTo("fin");
    }
}
