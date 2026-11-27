package ca.vinaitsolution.telesoin.domain.tournee;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.ChoixDeTournee;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee.QuestionDeTournee;
import java.util.ArrayList;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.8, ADR-0118 : n'est emporté hors ligne que ce que l'appareil sait rendre. */
class FormulaireDeTourneeTest {

    private static QuestionDeTournee question(List<ChoixDeTournee> choix) {
        return new QuestionDeTournee("Q1", "Douleur", null, "CHOIX", true, choix, null);
    }

    @Test
    @DisplayName("remplissable : ses questions sont emportées, figées contre toute modification ultérieure")
    void remplissable() {
        List<QuestionDeTournee> questions = new ArrayList<>(List.of(question(List.of(new ChoixDeTournee("0", "Aucune")))));
        FormulaireDeTournee formulaire = new FormulaireDeTournee("F1", 2, "Évaluation", true, questions);
        questions.clear();

        assertThat(formulaire.questions()).extracting(QuestionDeTournee::code).containsExactly("Q1");
        assertThat(formulaire.questions().getFirst().choix()).extracting(ChoixDeTournee::code).containsExactly("0");
    }

    @Test
    @DisplayName("non remplissable : il est nommé, sans ses questions, même si on les lui donne")
    void nonRemplissable() {
        FormulaireDeTournee formulaire = new FormulaireDeTournee("F2", 1, "À calculs", false, List.of(question(null)));

        assertThat(formulaire.titre()).isEqualTo("À calculs");
        assertThat(formulaire.questions()).isEmpty();
    }

    @Test
    @DisplayName("questions, sections, validations ou choix absents : des listes vides, jamais nulles")
    void absents() {
        FormulaireDeTournee vide = new FormulaireDeTournee("F3", 1, "Vide", true, 1, null, null, null);
        assertThat(vide.questions()).isEmpty();
        assertThat(vide.sections()).isEmpty();
        assertThat(vide.validations()).isEmpty();
        assertThat(question(null).choix()).isEmpty();
        assertThat(question(null).section()).as("question du moteur d'origine").isNull();
    }

    /** ADR-0140 : un formulaire à expressions, et l'appareil qui sait, ou non, les évaluer. */
    private static FormulaireDeTournee aCalculs() {
        return new FormulaireDeTournee("IMC", 4, "Indice de masse corporelle", true, 1,
                List.of(new QuestionDeTournee("POIDS", "Poids", null, "NUMERIQUE", true, List.of(), null, "MESURES",
                        null, null), new QuestionDeTournee("IMC", "IMC", null, "CALCUL", false, List.of(), null,
                        "MESURES", "POIDS > 0", "arrondi(POIDS / 3, 1)")),
                List.of(new FormulaireDeTournee.SectionDeTournee("MESURES", "Mesures", true, 3)),
                List.of(new FormulaireDeTournee.ValidationDeTournee("BORNE", "POIDS < 400", "Vérifiez.", "POIDS")));
    }

    @Test
    @DisplayName("un appareil qui évalue la version exigée du langage l'emporte tel quel, expressions comprises")
    void appareilAJour() {
        FormulaireDeTournee formulaire = aCalculs();

        assertThat(formulaire.pourUnAppareil(1)).isSameAs(formulaire);
        assertThat(formulaire.pourUnAppareil(2)).isSameAs(formulaire);
        assertThat(formulaire.questions().get(1).calcul()).isEqualTo("arrondi(POIDS / 3, 1)");
        assertThat(formulaire.questions().get(1).afficherSi()).isEqualTo("POIDS > 0");
        assertThat(formulaire.sections()).extracting(FormulaireDeTournee.SectionDeTournee::maximum).containsExactly(3);
        assertThat(formulaire.validations()).extracting(FormulaireDeTournee.ValidationDeTournee::codeQuestion)
                .containsExactly("POIDS");
    }

    @Test
    @DisplayName("un appareil trop ancien le reçoit nommé, non remplissable, avec la version exigée pour le dire")
    void appareilTropAncien() {
        FormulaireDeTournee pourLAncien = aCalculs().pourUnAppareil(0);

        assertThat(pourLAncien.remplissable()).isFalse();
        assertThat(pourLAncien.langage()).isEqualTo(1);
        assertThat(pourLAncien.titre()).isEqualTo("Indice de masse corporelle");
        assertThat(pourLAncien.questions()).isEmpty();
        assertThat(pourLAncien.sections()).isEmpty();
        assertThat(pourLAncien.validations()).isEmpty();
    }

    @Test
    @DisplayName("un formulaire du moteur d'origine n'exige aucun langage : tout appareil le remplit")
    void sansLangage() {
        FormulaireDeTournee origine = new FormulaireDeTournee("F1", 1, "Simple", true, List.of(question(List.of())));

        assertThat(origine.langage()).isZero();
        assertThat(origine.pourUnAppareil(0)).isSameAs(origine);
        assertThat(new QuestionDeTournee("Q2", "Combien?", null, "NUMERIQUE", false, null,
                new FormulaireDeTournee.ConditionDeTournee("Q1", List.of("OUI"))).condition().valeursAttendues())
                .containsExactly("OUI");
    }
}
