package ca.vinaitsolution.telesoin;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.application.questionnaire.SaisirUnFormulaire;
import ca.vinaitsolution.telesoin.application.tournee.PreuveDeTerrain;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.questionnaire.Applicabilite;
import ca.vinaitsolution.telesoin.domain.questionnaire.Choix;
import ca.vinaitsolution.telesoin.domain.questionnaire.ConditionAffichage;
import ca.vinaitsolution.telesoin.domain.questionnaire.Destination;
import ca.vinaitsolution.telesoin.domain.questionnaire.ProprietesDuChamp;
import ca.vinaitsolution.telesoin.domain.questionnaire.Question;
import ca.vinaitsolution.telesoin.domain.questionnaire.Section;
import ca.vinaitsolution.telesoin.domain.questionnaire.TypeQuestion;
import ca.vinaitsolution.telesoin.domain.questionnaire.ValidationCroisee;
import ca.vinaitsolution.telesoin.domain.questionnaire.VersionQuestionnaire;
import ca.vinaitsolution.telesoin.domain.questionnaire.expression.Expression;
import ca.vinaitsolution.telesoin.domain.servicerendu.ModeDeConfirmation;
import ca.vinaitsolution.telesoin.domain.tournee.FormulaireDeTournee;
import java.time.Clock;
import java.time.Instant;
import java.time.ZoneOffset;
import java.util.List;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/** ADR-0118 — ce que la tournée emporte d'un formulaire, et le mécanisme qu'une preuve hors ligne désigne. */
@DisplayName("Adaptateurs des formulaires de terrain et des preuves hors ligne (ADR-0118)")
class AdaptateursDesFormulairesDeTerrainTest {

    private static final Instant LE = Instant.parse("2027-03-01T12:00:00Z");

    @Test
    @DisplayName("un formulaire simple s'emporte avec ses questions, choix et conditions; un autre, sans")
    void formulaires() {
        VersionQuestionnaire simple = new VersionQuestionnaire("CHUTES", 2, "Risque de chute", List.of(
                Question.ouiNon("Q1", "Chute?", true),
                new Question("Q2", "Gravité", "Selon la personne", TypeQuestion.CHOIX_UNIQUE,
                        List.of(new Choix("A", "Légère"), new Choix("B", "Grave")), false,
                        new ConditionAffichage("Q1", Set.of("OUI", "PEUT-ETRE")))), List.of(), LE,
                Destination.INTERVENANT);
        FormulaireDeTournee emporte = AdaptateursDesFormulairesDeTerrain.formulaire(simple);
        assertThat(emporte.remplissable()).isTrue();
        assertThat(emporte.questions()).hasSize(2);
        FormulaireDeTournee.QuestionDeTournee gravite = emporte.questions().get(1);
        assertThat(gravite.aide()).isEqualTo("Selon la personne");
        assertThat(gravite.choix()).extracting(FormulaireDeTournee.ChoixDeTournee::libelle)
                .containsExactly("Légère", "Grave");
        assertThat(gravite.condition().valeursAttendues()).containsExactly("OUI", "PEUT-ETRE");
        assertThat(emporte.questions().getFirst().condition()).isNull();

        VersionQuestionnaire dates = new VersionQuestionnaire("DATES", 1, "Dates", List.of(
                new Question("D", "Quand?", null, TypeQuestion.DATE, List.of(), true),
                new Question("M", "Aides", null, TypeQuestion.CHOIX_MULTIPLE,
                        List.of(new Choix("CANNE", "Canne"), new Choix("MARCHETTE", "Marchette")), false)),
                List.of(), LE, Destination.INTERVENANT);
        assertThat(AdaptateursDesFormulairesDeTerrain.formulaire(dates)).as("ADR-0129").satisfies(horsLigne -> {
            assertThat(horsLigne.remplissable()).isTrue();
            assertThat(horsLigne.questions()).extracting(FormulaireDeTournee.QuestionDeTournee::type)
                    .containsExactly("DATE", "CHOIX_MULTIPLE");
            assertThat(horsLigne.questions().get(1).choix()).extracting(FormulaireDeTournee.ChoixDeTournee::code)
                    .containsExactly("CANNE", "MARCHETTE");
        });

        VersionQuestionnaire prerempli = new VersionQuestionnaire("NOM", 1, "Nom", List.of(
                new Question("NOM", "Nom", null, TypeQuestion.TEXTE, List.of(), false, null,
                        new ProprietesDuChamp(null, null, null, "USAGER.NOM"))), List.of(), LE, Destination.INTERVENANT);
        assertThat(AdaptateursDesFormulairesDeTerrain.formulaire(prerempli)).as("ADR-0140 : préremplissage en ligne")
                .satisfies(enLigne -> {
                    assertThat(enLigne.remplissable()).isFalse();
                    assertThat(enLigne.questions()).isEmpty();
                });
    }

    @Test
    @DisplayName("ADR-0140 : calcul, section répétée, condition et validation croisée partent avec leurs expressions")
    void formulaireAExpressions() {
        VersionQuestionnaire plaies = new VersionQuestionnaire("PLAIES", 3, "Plaies", List.of(
                new Question("GRAVE", "Grave?", null, TypeQuestion.OUI_NON, List.of(), false),
                new Question("SURFACE", "Surface", null, TypeQuestion.NUMERIQUE, List.of(), true, null,
                        new ProprietesDuChamp("LIGNES", null, null, null)),
                new Question("DETAIL", "Détail", null, TypeQuestion.TEXTE, List.of(), false, null,
                        new ProprietesDuChamp("LIGNES", Expression.analyser("GRAVE"), null, null)),
                new Question("TOTAL", "Total", null, TypeQuestion.CALCUL, List.of(), false, null,
                        new ProprietesDuChamp(null, null, Expression.analyser(" somme(SURFACE) "), null))),
                List.of(), LE, Destination.INTERVENANT, List.of(Section.repetable("LIGNES", "Lignes", 4)),
                List.of(ValidationCroisee.depuis("BORNE", "TOTAL <= 30", "Au plus 30 cm².", "TOTAL")),
                Applicabilite.UNIVERSELLE);

        FormulaireDeTournee emporte = AdaptateursDesFormulairesDeTerrain.formulaire(plaies);

        assertThat(emporte.remplissable()).isTrue();
        assertThat(emporte.langage()).isEqualTo(Expression.VERSION_DU_LANGAGE);
        assertThat(emporte.questions()).extracting(FormulaireDeTournee.QuestionDeTournee::section)
                .containsExactly(null, "LIGNES", "LIGNES", null);
        assertThat(emporte.questions().get(2).afficherSi()).isEqualTo("GRAVE");
        assertThat(emporte.questions().get(3).calcul()).as("le texte analysé, rogné").isEqualTo("somme(SURFACE)");
        assertThat(emporte.questions().get(0).calcul()).isNull();
        assertThat(emporte.sections()).containsExactly(new FormulaireDeTournee.SectionDeTournee("LIGNES", "Lignes",
                true, 4));
        assertThat(emporte.validations()).containsExactly(new FormulaireDeTournee.ValidationDeTournee("BORNE",
                "TOTAL <= 30", "Au plus 30 cm².", "TOTAL"));
        assertThat(emporte.pourUnAppareil(0).remplissable()).as("appareil antérieur à ADR-0140").isFalse();
    }

    @Test
    @DisplayName("la preuve hors ligne désigne le mécanisme")
    void mecanisme() {
        assertThat(ConfigurationTournee.mecanisme(null)).isEqualTo(ModeDeConfirmation.PAR_L_INTERVENANT);
        assertThat(ConfigurationTournee.mecanisme(new PreuveDeTerrain(new PreuveDeTerrain.Signature("J", "USAGER",
                null), null))).isEqualTo(ModeDeConfirmation.SIGNATURE_DE_L_USAGER);
        assertThat(ConfigurationTournee.mecanisme(new PreuveDeTerrain(null, new PreuveDeTerrain.Position(1.0, 2.0,
                3.0, null)))).isEqualTo(ModeDeConfirmation.GEOLOCALISATION);
    }

    @Test
    @DisplayName("ADR-0140 : un formulaire réservé par sa règle d'applicabilité, que le serveur a jugé applicable en "
            + "composant la tournée, se remplit hors ligne sans rien à évaluer sur l'appareil")
    void enrichiParSonApplicabilite() {
        VersionQuestionnaire cible = new VersionQuestionnaire("CHUTES-INF", 1, "Chutes (infirmières)",
                List.of(Question.ouiNon("Q1", "Chute?", true)), List.of(), LE, Destination.INTERVENANT, List.of(),
                List.of(), new Applicabilite(Set.of("INFIRMIERE"), Set.of(), Set.of(), Set.of(), Set.of(), Set.of()));

        FormulaireDeTournee emporte = AdaptateursDesFormulairesDeTerrain.formulaire(cible);

        assertThat(cible.estEnrichie()).isTrue();
        assertThat(emporte.remplissable()).isTrue();
        assertThat(emporte.langage()).isZero();
        assertThat(emporte.code()).isEqualTo("CHUTES-INF");
    }

    @Test
    @DisplayName("sans le droit de remplir un formulaire, la tournée s'emporte sans formulaire, sans lire le module")
    void sansLeDroitDeRemplir() {
        // Ports absents : le refus du droit précède toute lecture, que l'essai démontre ainsi.
        SaisirUnFormulaire saisir = new SaisirUnFormulaire(new SaisirUnFormulaire.Ports(null, null, null, null, null,
                null), UUID::randomUUID, Clock.fixed(LE, ZoneOffset.UTC));
        ContexteAutorisation inscription = new ContexteAutorisation("adm.inscription", new IdentifiantEtablissement("ICI"),
                Set.of(), Set.of(Role.ROLE_TS_INSCRIPTION));

        assertThat(new AdaptateursDesFormulairesDeTerrain(saisir, null).applicables(inscription,
                new IdentifiantUsager(UUID.randomUUID()))).isEmpty();
    }
}
