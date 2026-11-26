package ca.vinaitsolution.telesoin.domain.questionnaire;

import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.question;
import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.version;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.8, ADR-0129 : ce qu'un formulaire de l'intervenant exige pour se remplir hors ligne pendant la visite. */
@DisplayName("Formulaire rempli hors ligne (6.8)")
class FormulaireHorsLigneTest {

    private static final Applicabilite INFIRMIERES =
            new Applicabilite(Set.of("INFIRMIERE"), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());

    private static VersionQuestionnaire avec(Question... questions) {
        return version(Destination.INTERVENANT, List.of(questions), List.of(), List.of(), Applicabilite.UNIVERSELLE);
    }

    @Test
    @DisplayName("tous les types se saisissent hors ligne, sauf la valeur calculée")
    void types() {
        assertThat(List.of(TypeQuestion.values())).filteredOn(TypeQuestion::seSaisitHorsLigne)
                .containsExactly(TypeQuestion.OUI_NON, TypeQuestion.ECHELLE, TypeQuestion.CHOIX_UNIQUE,
                        TypeQuestion.NUMERIQUE, TypeQuestion.TEXTE, TypeQuestion.DATE, TypeQuestion.CHOIX_MULTIPLE);
    }

    @Test
    @DisplayName("une date et un choix multiple se remplissent hors ligne, sans être rendus à l'usager")
    void dateEtChoixMultiple() {
        Question date = question("D", TypeQuestion.DATE, null);
        Question plusieurs = question("M", TypeQuestion.CHOIX_MULTIPLE, null);

        assertThat(date.seRemplitHorsLigne()).isTrue();
        assertThat(date.texteDAide()).as("l'appareil montre alors le format attendu").isEmpty();
        assertThat(plusieurs.seRemplitHorsLigne()).isTrue();
        assertThat(avec(date, plusieurs).seRemplitHorsLigne()).isTrue();
        assertThat(avec(date, plusieurs).estEnrichie()).as("l'usager, lui, ne les reçoit toujours pas").isTrue();
    }

    @Test
    @DisplayName("une question calculée, ou à propriétés enrichies, garde le formulaire en ligne")
    void calculOuProprietes() {
        Question calcul = question("C", TypeQuestion.CALCUL,
                new ProprietesDuChamp(null, null, Expression.analyser("1 + 1"), null));
        Question affichee = question("A", TypeQuestion.TEXTE,
                new ProprietesDuChamp(null, Expression.analyser("vrai"), null, null));

        assertThat(calcul.seRemplitHorsLigne()).isFalse();
        assertThat(affichee.seRemplitHorsLigne()).isFalse();
        assertThat(avec(question("D", TypeQuestion.DATE, null), calcul).seRemplitHorsLigne()).isFalse();
    }

    @Test
    @DisplayName("une section, une validation croisée ou une règle d'applicabilité gardent le formulaire en ligne")
    void structureEnrichie() {
        Question texte = question("Q", TypeQuestion.TEXTE, null);
        Question enSection = question("Q", TypeQuestion.TEXTE, new ProprietesDuChamp("S", null, null, null));

        assertThat(version(Destination.INTERVENANT, List.of(enSection), List.of(Section.simple("S", "Identité")),
                List.of(), Applicabilite.UNIVERSELLE).seRemplitHorsLigne()).isFalse();
        assertThat(version(Destination.INTERVENANT, List.of(texte), List.of(), List.of(new ValidationCroisee("V",
                Expression.analyser("vrai"), "Corrigez.", "Q")), Applicabilite.UNIVERSELLE).seRemplitHorsLigne())
                .isFalse();
        assertThat(version(Destination.INTERVENANT, List.of(texte), List.of(), List.of(), INFIRMIERES)
                .seRemplitHorsLigne()).isFalse();
    }
}
