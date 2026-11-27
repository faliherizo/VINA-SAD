package ca.vinaitsolution.telesoin.domain.questionnaire;

import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.question;
import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.version;
import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import java.util.List;
import java.util.Set;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.8, ADR-0129, ADR-0140 : ce qu'un formulaire de l'intervenant exige pour se remplir hors ligne pendant la visite. */
@DisplayName("Formulaire rempli hors ligne (6.8)")
class FormulaireHorsLigneTest {

    private static final Applicabilite INFIRMIERES =
            new Applicabilite(Set.of("INFIRMIERE"), Set.of(), Set.of(), Set.of(), Set.of(), Set.of());

    private static VersionQuestionnaire avec(Question... questions) {
        return version(Destination.INTERVENANT, List.of(questions), List.of(), List.of(), Applicabilite.UNIVERSELLE);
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
    @DisplayName("ADR-0140 : une question calculée ou à condition déclarative se remplit hors ligne, et exige le langage")
    void calculOuCondition() {
        Question poids = question("P", TypeQuestion.NUMERIQUE, null);
        Question calcul = question("C", TypeQuestion.CALCUL,
                new ProprietesDuChamp(null, null, Expression.analyser("P * 2"), null));
        Question affichee = question("A", TypeQuestion.TEXTE,
                new ProprietesDuChamp(null, Expression.analyser("P > 1"), null, null));

        assertThat(calcul.seRemplitHorsLigne()).isTrue();
        assertThat(affichee.seRemplitHorsLigne()).isTrue();
        assertThat(avec(poids, calcul).seRemplitHorsLigne()).isTrue();
        assertThat(avec(poids, calcul).versionDuLangageExigee()).isEqualTo(Expression.VERSION_DU_LANGAGE);
        assertThat(avec(poids, affichee).versionDuLangageExigee()).isEqualTo(Expression.VERSION_DU_LANGAGE);
    }

    @Test
    @DisplayName("ADR-0140 : sections, validations croisées et règle d'applicabilité se remplissent hors ligne")
    void structureEnrichie() {
        Question texte = question("Q", TypeQuestion.TEXTE, null);
        Question enSection = question("Q", TypeQuestion.TEXTE, new ProprietesDuChamp("S", null, null, null));

        VersionQuestionnaire sectionnee = version(Destination.INTERVENANT, List.of(enSection),
                List.of(Section.simple("S", "Identité")), List.of(), Applicabilite.UNIVERSELLE);
        VersionQuestionnaire validee = version(Destination.INTERVENANT, List.of(texte), List.of(),
                List.of(new ValidationCroisee("V", Expression.analyser("vrai"), "Corrigez.", "Q")),
                Applicabilite.UNIVERSELLE);
        VersionQuestionnaire reservee = version(Destination.INTERVENANT, List.of(texte), List.of(), List.of(), INFIRMIERES);

        assertThat(List.of(sectionnee, validee, reservee)).allMatch(VersionQuestionnaire::seRemplitHorsLigne);
        assertThat(sectionnee.versionDuLangageExigee()).isEqualTo(Expression.VERSION_DU_LANGAGE);
        assertThat(validee.versionDuLangageExigee()).isEqualTo(Expression.VERSION_DU_LANGAGE);
        assertThat(reservee.versionDuLangageExigee()).as("l'applicabilité est décidée au serveur").isZero();
    }

    @Test
    @DisplayName("une date ou un choix multiple n'exige aucun langage : un appareil d'ADR-0129 les remplit déjà")
    void sansLangage() {
        assertThat(avec(question("D", TypeQuestion.DATE, null), question("M", TypeQuestion.CHOIX_MULTIPLE, null))
                .versionDuLangageExigee()).isZero();
    }

    @Test
    @DisplayName("seul le préremplissage par une donnée du dossier garde le formulaire en ligne")
    void preremplissage() {
        Question preremplie = question("N", TypeQuestion.TEXTE, new ProprietesDuChamp(null, null, null, "USAGER.NOM"));

        assertThat(preremplie.seRemplitHorsLigne()).isFalse();
        assertThat(avec(question("D", TypeQuestion.DATE, null), preremplie).seRemplitHorsLigne()).isFalse();
    }
}
