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
    @DisplayName("questions ou choix absents : des listes vides, jamais nulles")
    void absents() {
        assertThat(new FormulaireDeTournee("F3", 1, "Vide", true, null).questions()).isEmpty();
        assertThat(question(null).choix()).isEmpty();
    }
}
