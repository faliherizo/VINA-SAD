package ca.vinaitsolution.telesoin.domain.securite;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatCode;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-S08 (Contrat 10.23.05) — le registre des événements de sécurité : signalement à six rubriques,
 * compléments au fil de l'eau, mesures et preuves, rapport post-événement; tout en ajout seul.
 */
@DisplayName("Événement de sécurité (FONC-S08)")
class EvenementDeSecuriteTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final Instant CONNU_A = Instant.parse("2027-03-16T13:00:00Z");
    private static final Instant OUVERT_A = Instant.parse("2027-03-16T13:20:00Z");
    private static final Instant SIGNALE_A = Instant.parse("2027-03-16T14:05:00Z");
    private static final LocalDate JOUR = LocalDate.parse("2027-03-16");
    private static final UUID EVENEMENT = UUID.fromString("00000000-0000-0000-0000-00000000e001");

    private static Signature signee(Instant a) {
        return new Signature("exploitation.a", a);
    }

    private static EvenementDeSecurite ouvert() {
        return EvenementDeSecurite.ouvrir(EVENEMENT, GIM,
                new Ouverture("Accès inhabituel à des dossiers", CONNU_A, null, signee(OUVERT_A)));
    }

    private static RubriquesDuSignalement rubriques() {
        return new RubriquesDuSignalement(new RenseignementsVises("Noms et mesures de 12 usagers", null),
                new Circonstances("Consultations répétées hors relation de soins", null),
                new PeriodeDeSurvenance(JOUR.minusDays(2), JOUR, true), new PersonnesConcernees(12, 12, false));
    }

    private static Signalement signalement() {
        return new Signalement(rubriques(), signee(SIGNALE_A));
    }

    private static MesureDeSecurite mesure(UUID identifiant, Instant a) {
        return new MesureDeSecurite(identifiant, "Compte suspendu",
                new EcheanceDeMesure(EtatDeLaMesure.PRISE, JOUR), signee(a));
    }

    private static void refuse(ThrowingCallable appel, String extrait) {
        assertThatThrownBy(appel).isInstanceOf(EvenementDeSecuriteInvalide.class).hasMessageContaining(extrait);
    }

    @Nested
    @DisplayName("textes, signature et ouverture")
    class TextesEtOuverture {

        @Test
        @DisplayName("un texte exigé n'est ni absent ni blanc; aucun texte n'est tronqué")
        void textes() {
            refuse(() -> Textes.exiger(null, "la chose"), "Renseignement manquant : la chose.");
            refuse(() -> Textes.exiger("  ", "la chose"), "la chose");
            refuse(() -> Textes.exiger("x".repeat(4001), "la chose"), "plus de 4000 caractères");
            refuse(() -> Textes.facultatif("x".repeat(4001), "la chose"), "4000");
            assertThat(Textes.exiger("  Texte  ", "q")).isEqualTo("Texte");
            assertThat(Textes.facultatif(null, "q")).isNull();
            assertThat(Textes.facultatif(" ", "q")).isNull();
            assertThat(Textes.facultatif(" Cause ", "q")).isEqualTo("Cause");
        }

        @Test
        @DisplayName("toute inscription est signée d'un auteur et d'un instant")
        void signature() {
            refuse(() -> new Signature(null, OUVERT_A), "signée");
            refuse(() -> new Signature(" ", OUVERT_A), "signée");
            refuse(() -> new Signature("a", null), "signée");
        }

        @Test
        @DisplayName("l'ouverture porte un intitulé court, une prise de connaissance qui ne la suit pas, et sa signature")
        void ouverture() {
            refuse(() -> new Ouverture(" ", CONNU_A, null, signee(OUVERT_A)), "l'intitulé");
            refuse(() -> new Ouverture("x".repeat(201), CONNU_A, null, signee(OUVERT_A)), "200");
            refuse(() -> new Ouverture("Titre", null, null, signee(OUVERT_A)), "10.23.05 b iv");
            refuse(() -> new Ouverture("Titre", CONNU_A, null, null), "signature");
            refuse(() -> new Ouverture("Titre", OUVERT_A.plusSeconds(1), null, signee(OUVERT_A)), "ne peut pas suivre");

            UUID detection = UUID.randomUUID();
            assertThat(new Ouverture("x".repeat(200), OUVERT_A, detection, signee(OUVERT_A)).detectionEventuelle())
                    .contains(detection);
            assertThat(ouvert().ouverture().detectionEventuelle()).isEmpty();
        }

        @Test
        @DisplayName("un événement porte son identifiant, son établissement et son ouverture")
        void identite() {
            Ouverture ouverture = ouvert().ouverture();
            refuse(() -> new EvenementDeSecurite(null, GIM, ouverture, null), "identifiant");
            refuse(() -> new EvenementDeSecurite(EVENEMENT, null, ouverture, null), "établissement");
            refuse(() -> new EvenementDeSecurite(EVENEMENT, GIM, null, null), "ouverture");

            EvenementDeSecurite sansSuites = new EvenementDeSecurite(EVENEMENT, GIM, ouverture, null);
            assertThat(sansSuites.identifiant()).isEqualTo(EVENEMENT);
            assertThat(sansSuites.etablissement()).isEqualTo(GIM);
            assertThat(sansSuites.suites().inscriptions()).isEmpty();
            assertThat(new SuitesDeLEvenement(null, null, null).inscriptions()).isEmpty();
        }
    }

    @Nested
    @DisplayName("rubriques du signalement (10.23.05 b)")
    class Rubriques {

        @Test
        @DisplayName("i) les renseignements visés, ou la raison de ne pas les connaître — l'un ou l'autre")
        void renseignements() {
            refuse(() -> new RenseignementsVises(null, " "), "l'un ou l'autre");
            refuse(() -> new RenseignementsVises("Noms", "Enquête en cours"), "l'un ou l'autre");
            assertThat(new RenseignementsVises("Noms", null).connus()).isTrue();
            assertThat(new RenseignementsVises(null, "Journal en cours d'analyse").connus()).isFalse();
        }

        @Test
        @DisplayName("ii) les circonstances exigées, la cause facultative")
        void circonstances() {
            refuse(() -> new Circonstances(null, "Hameçonnage"), "ii) les circonstances");
            assertThat(new Circonstances("Courriel frauduleux", " ").cause()).isNull();
            assertThat(new Circonstances("Courriel frauduleux", "Hameçonnage").cause()).isEqualTo("Hameçonnage");
        }

        @Test
        @DisplayName("iii) une date ou une période ordonnée, approximative au besoin")
        void periode() {
            refuse(() -> new PeriodeDeSurvenance(null, JOUR, true), "iii)");
            refuse(() -> new PeriodeDeSurvenance(JOUR, JOUR.minusDays(1), false), "précède");
            assertThat(new PeriodeDeSurvenance(JOUR, null, false).fin()).isEmpty();
            assertThat(new PeriodeDeSurvenance(JOUR, JOUR.plusDays(1), true).fin()).contains(JOUR.plusDays(1));
        }

        @Test
        @DisplayName("v) des nombres positifs, les résidents du Québec comptés parmi les personnes concernées")
        void personnes() {
            refuse(() -> new PersonnesConcernees(-1, 0, true), "négatif");
            refuse(() -> new PersonnesConcernees(3, -1, true), "négatif");
            refuse(() -> new PersonnesConcernees(3, 4, true), "parmi");
            assertThat(new PersonnesConcernees(0, 0, false).nombre()).isZero();
        }

        @Test
        @DisplayName("le signalement porte les quatre rubriques et sa signature")
        void signalementComplet() {
            RenseignementsVises i = rubriques().renseignements();
            Circonstances ii = rubriques().circonstances();
            PeriodeDeSurvenance iii = rubriques().periode();
            PersonnesConcernees v = rubriques().personnes();
            refuse(() -> new RubriquesDuSignalement(null, ii, iii, v), "rubriques");
            refuse(() -> new RubriquesDuSignalement(i, null, iii, v), "rubriques");
            refuse(() -> new RubriquesDuSignalement(i, ii, null, v), "rubriques");
            refuse(() -> new RubriquesDuSignalement(i, ii, iii, null), "rubriques");
            refuse(() -> new Signalement(null, signee(SIGNALE_A)), "rubriques et sa signature");
            refuse(() -> new Signalement(rubriques(), null), "rubriques et sa signature");
        }
    }

    @Nested
    @DisplayName("inscriptions")
    class LesInscriptions {

        @Test
        @DisplayName("chaque inscription se désigne, se signe et porte ce que sa nature exige")
        void validations() {
            UUID id = UUID.randomUUID();
            EcheanceDeMesure prise = new EcheanceDeMesure(EtatDeLaMesure.PRISE, JOUR);
            refuse(() -> new MesureDeSecurite(null, "Suspendre", prise, signee(OUVERT_A)), "identifiant");
            refuse(() -> new MesureDeSecurite(id, "Suspendre", prise, null), "signature");
            refuse(() -> new MesureDeSecurite(id, " ", prise, signee(OUVERT_A)), "vi) la mesure");
            refuse(() -> new MesureDeSecurite(id, "Suspendre", null, signee(OUVERT_A)), "délai");
            refuse(() -> new EcheanceDeMesure(null, JOUR), "prise ou envisagée");
            refuse(() -> new EcheanceDeMesure(EtatDeLaMesure.ENVISAGEE, null), "prise ou envisagée");
            refuse(() -> new CompteRenduDeMesure(id, null, "Efficace", signee(OUVERT_A)), "désigne la mesure");
            refuse(() -> new CompteRenduDeMesure(id, id, " ", signee(OUVERT_A)), "l'efficacité");
            refuse(() -> new Preuve(id, " ", "Coffre", signee(OUVERT_A)), "description de la preuve");
            refuse(() -> new Preuve(id, "Extrait", " ", signee(OUVERT_A)), "lieu de conservation");
            refuse(() -> new Complement(id, null, "Précision", signee(OUVERT_A)), "rubrique du signalement");
            refuse(() -> new Complement(id, RubriqueDuSignalement.MESURES, " ", signee(OUVERT_A)), "le complément");
            refuse(() -> new Observation(id, " ", signee(OUVERT_A)), "l'observation");
            refuse(() -> new RapportPostEvenement(" ", "a", "m", signee(OUVERT_A)), "c) i)");
            refuse(() -> new RapportPostEvenement("c", " ", "m", signee(OUVERT_A)), "c) ii)");
            refuse(() -> new RapportPostEvenement("c", "a", " ", signee(OUVERT_A)), "c) iii)");
            refuse(() -> new RapportPostEvenement("c", "a", "m", null), "signé");
        }
    }

    @Nested
    @DisplayName("cycle en ajout seul")
    class Cycle {

        @Test
        @DisplayName("ouvert : à signaler, et l'écart à la prise de connaissance grandit")
        void aSignaler() {
            EvenementDeSecurite evenement = ouvert();
            assertThat(evenement.etape()).isEqualTo(EtapeDeLEvenement.A_SIGNALER);
            assertThat(evenement.delaiDeSignalement()).isEmpty();
            assertThat(evenement.ecartDeSignalement(CONNU_A.plus(Duration.ofHours(3)))).isEqualTo(Duration.ofHours(3));
        }

        @Test
        @DisplayName("signalé une fois : le délai est figé; ce qui s'apprend ensuite s'ajoute en complément")
        void signale() {
            EvenementDeSecurite signale = ouvert().signaler(signalement());
            assertThat(signale.etape()).isEqualTo(EtapeDeLEvenement.SIGNALE);
            assertThat(signale.delaiDeSignalement()).contains(Duration.ofMinutes(65));
            assertThat(signale.ecartDeSignalement(SIGNALE_A.plus(Duration.ofDays(1)))).isEqualTo(Duration.ofMinutes(65));
            refuse(() -> signale.signaler(signalement()), "déjà signalé");

            EvenementDeSecurite complete = signale.inscrire(new Complement(UUID.randomUUID(),
                    RubriqueDuSignalement.PERSONNES_CONCERNEES, "14 personnes, non 12", signee(SIGNALE_A.plusSeconds(60))));
            assertThat(complete.inscriptions(Complement.class)).singleElement()
                    .extracting(Complement::rubrique).isEqualTo(RubriqueDuSignalement.PERSONNES_CONCERNEES);
            assertThat(complete.suites().signalementEventuel()).contains(signale.suites().signalement());
        }

        @Test
        @DisplayName("un complément précède-t-il le signalement ? refusé : on signale d'abord")
        void complementAvantSignalement() {
            refuse(() -> ouvert().inscrire(new Complement(UUID.randomUUID(), RubriqueDuSignalement.MESURES,
                    "Précision", signee(OUVERT_A))), "signalez d'abord");
        }

        @Test
        @DisplayName("mesures, comptes rendus, preuves et observations s'ajoutent, dans l'ordre de leur signature")
        void inscriptions() {
            UUID mesure = UUID.randomUUID();
            EvenementDeSecurite evenement = ouvert()
                    .inscrire(new Preuve(UUID.randomUUID(), "Extrait du journal", "Coffre de preuves, empreinte 9f2c",
                            signee(OUVERT_A.plusSeconds(120))))
                    .inscrire(mesure(mesure, OUVERT_A.plusSeconds(60)));
            refuse(() -> evenement.inscrire(new CompteRenduDeMesure(UUID.randomUUID(), UUID.randomUUID(), "Efficace",
                    signee(OUVERT_A.plusSeconds(180)))), "n'est pas inscrite");

            EvenementDeSecurite suivi = evenement
                    .inscrire(new CompteRenduDeMesure(UUID.randomUUID(), mesure, "Aucun accès depuis", signee(OUVERT_A.plusSeconds(180))))
                    .inscrire(new Observation(UUID.randomUUID(), "Qui a été avisé ?", signee(OUVERT_A.plusSeconds(240))));
            assertThat(suivi.suites().inscriptions()).extracting(inscription -> inscription.getClass().getSimpleName())
                    .containsExactly("MesureDeSecurite", "Preuve", "CompteRenduDeMesure", "Observation");
            assertThat(suivi.inscriptions(MesureDeSecurite.class)).extracting(MesureDeSecurite::identifiant).containsExactly(mesure);
            assertThat(suivi.inscriptions(Observation.class)).hasSize(1);
        }

        @Test
        @DisplayName("le rapport suit le signalement, une seule fois")
        void rapport() {
            RapportPostEvenement rapport = new RapportPostEvenement("Mot de passe partagé", "Compte suspendu",
                    "Second facteur exigé", signee(SIGNALE_A.plusSeconds(3600)));
            refuse(() -> ouvert().rapporter(rapport), "Signalez l'événement avant");

            EvenementDeSecurite rapporte = ouvert().signaler(signalement()).rapporter(rapport);
            assertThat(rapporte.etape()).isEqualTo(EtapeDeLEvenement.RAPPORT_PRODUIT);
            assertThat(rapporte.suites().rapportEventuel()).contains(rapport);
            refuse(() -> rapporte.rapporter(rapport), "déjà produit");
            assertThatCode(() -> rapporte.inscrire(new Complement(UUID.randomUUID(),
                    RubriqueDuSignalement.CIRCONSTANCES_ET_CAUSE, "Cause confirmée", signee(SIGNALE_A.plusSeconds(7200)))))
                    .as("l'enquête peut encore apprendre").doesNotThrowAnyException();
            assertThat(ouvert().suites().rapportEventuel()).isEmpty();
        }

        @Test
        @DisplayName("ni signalement, ni inscription, ni rapport absents")
        void absents() {
            assertThatThrownBy(() -> ouvert().signaler(null)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> ouvert().inscrire(null)).isInstanceOf(NullPointerException.class);
            assertThatThrownBy(() -> ouvert().rapporter(null)).isInstanceOf(NullPointerException.class);
            assertThat(List.of(EtatDeLaMesure.values())).hasSize(2);
        }
    }
}
