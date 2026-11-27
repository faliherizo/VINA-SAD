package ca.vinaitsolution.telesoin.domain.questionnaire;

import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.question;
import static ca.vinaitsolution.telesoin.domain.questionnaire.FormulaireEnrichiTest.version;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.time.ZoneId;
import java.util.List;
import java.util.Map;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** Critère 6.8, ADR-0143 : une valeur du dossier reprise hors ligne qui a changé depuis passe en conflit. */
@DisplayName("Concordance de la valeur du dossier emportée et de la valeur courante (6.8)")
class ConcordanceDuDossierTest {

    private static final ZoneId MONTREAL = ZoneId.of("America/Montreal");
    /** Le 1er mars à 03 h UTC : encore le 28 février à Montréal. */
    private static final Instant LUE_A = Instant.parse("2027-03-01T03:00:00Z");
    private static final Instant MODIFIEE_A = Instant.parse("2027-02-01T12:00:00Z");

    private static final VersionQuestionnaire IDENTITE = version(Destination.INTERVENANT, List.of(
                    question("NOM", TypeQuestion.TEXTE, new ProprietesDuChamp(null, null, null, "USAGER.NOM")),
                    question("TEL", TypeQuestion.TEXTE, new ProprietesDuChamp(null, null, null, "USAGER.TELEPHONE")),
                    question("NOTE", TypeQuestion.TEXTE, null)),
            List.of(), List.of(), Applicabilite.UNIVERSELLE);

    private static OrigineDuPreremplissage courante(String valeur) {
        return new OrigineDuPreremplissage("USAGER.NOM", "Nom (fiche de l'usager)", valeur, MODIFIEE_A);
    }

    private static ConcordanceDuDossier concordance(Map<String, OrigineDuPreremplissage> courantes) {
        return new ConcordanceDuDossier(Map.of("NOM", new ValeurDuDossierEmportee("Jeanne Lavoie", LUE_A)), courantes,
                MONTREAL);
    }

    @Test
    @DisplayName("une valeur reprise et inchangée au dossier, aux espaces de bord près, passe")
    void inchangee() {
        assertThatCode(() -> concordance(Map.of("NOM", courante(" Jeanne Lavoie ")))
                .exiger(IDENTITE, Map.of("NOM", "Jeanne Lavoie ")))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("une valeur reprise qui a changé au dossier entre en conflit, et cite le jour de la lecture à l'établissement")
    void changee() {
        assertThatThrownBy(() -> concordance(Map.of("NOM", courante("Jeanne Tremblay")))
                .exiger(IDENTITE, Map.of("NOM", "Jeanne Lavoie")))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("« NOM » reprend la valeur du dossier au 2027-02-28 (« Jeanne Lavoie »), qui est maintenant "
                        + "« Jeanne Tremblay » : la saisie est gardée en conflit pour être revue.")
                .satisfies(refus -> assertThat(((RegleMetierViolee) refus).motif()).hasValueSatisfying(motif ->
                        assertThat(motif.cle()).isEqualTo("refus.domaine.questionnaire.valeur-du-dossier-changee")));
    }

    @Test
    @DisplayName("une valeur reprise qui a quitté le dossier entre en conflit")
    void retiree() {
        assertThatThrownBy(() -> concordance(Map.of()).exiger(IDENTITE, Map.of("NOM", "Jeanne Lavoie")))
                .isInstanceOf(RegleMetierViolee.class)
                .hasMessage("« NOM » reprend la valeur du dossier au 2027-02-28 (« Jeanne Lavoie »), qui n'y figure "
                        + "plus : la saisie est gardée en conflit pour être revue.");
    }

    @Test
    @DisplayName("une réponse modifiée ou retirée par l'intervenante est la sienne : aucun écart à signaler")
    void reponseDeLIntervenante() {
        ConcordanceDuDossier changee = concordance(Map.of("NOM", courante("Jeanne Tremblay")));

        assertThatCode(() -> changee.exiger(IDENTITE, Map.of("NOM", "Jeanne Lavoie-Roy"))).doesNotThrowAnyException();
        assertThatCode(() -> changee.exiger(IDENTITE, Map.of())).doesNotThrowAnyException();
    }

    @Test
    @DisplayName("seules comptent les questions que la version déclare préremplies")
    void questionsPreremplies() {
        Map<String, ValeurDuDossierEmportee> annoncees = Map.of(
                "NOTE", new ValeurDuDossierEmportee("ancienne", LUE_A),
                "INCONNUE", new ValeurDuDossierEmportee("ancienne", LUE_A));

        assertThatCode(() -> new ConcordanceDuDossier(annoncees, Map.of(), MONTREAL)
                .exiger(IDENTITE, Map.of("NOTE", "ancienne", "INCONNUE", "ancienne")))
                .doesNotThrowAnyException();
    }

    @Test
    @DisplayName("sans valeur emportée, rien n'est comparé; les cartes reçues sont copiées")
    void sansValeur() {
        ConcordanceDuDossier vide = new ConcordanceDuDossier(null, null, MONTREAL);

        assertThat(vide.emportees()).isEmpty();
        assertThat(vide.courantes()).isEmpty();
        assertThatCode(() -> vide.exiger(IDENTITE, Map.of("NOM", "x"))).doesNotThrowAnyException();
        assertThatThrownBy(() -> new ConcordanceDuDossier(Map.of(), Map.of(), null))
                .isInstanceOf(NullPointerException.class);
    }

    @Test
    @DisplayName("une valeur emportée porte sa valeur et l'instant de sa lecture")
    void valeurEmportee() {
        assertThat(new ValeurDuDossierEmportee("", LUE_A).valeur()).isEmpty();
        assertThatThrownBy(() -> new ValeurDuDossierEmportee(null, LUE_A)).isInstanceOf(RegleMetierViolee.class)
                .hasMessage("Une valeur du dossier emportée porte sa valeur et l'instant de sa lecture.");
        assertThatThrownBy(() -> new ValeurDuDossierEmportee("x", null)).isInstanceOf(RegleMetierViolee.class);
    }
}
