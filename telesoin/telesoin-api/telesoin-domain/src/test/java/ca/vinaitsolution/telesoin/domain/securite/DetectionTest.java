package ca.vinaitsolution.telesoin.domain.securite;

import static ca.vinaitsolution.telesoin.domain.securite.RegleDeDetection.REFUS_REPETES;
import static ca.vinaitsolution.telesoin.domain.securite.RegleDeDetection.TRAME_D_APPAREIL_INCONNU;
import static ca.vinaitsolution.telesoin.domain.securite.RegleDeDetection.VERROUILLAGE_DE_COMPTE;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;
import org.assertj.core.api.ThrowableAssert.ThrowingCallable;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * FONC-S08 (Contrat 10.23.05 a) — la détection propose, une personne qualifie : seuils déclarés,
 * fenêtre glissante, et aucune occurrence proposée deux fois.
 */
@DisplayName("Détection des événements de sécurité (FONC-S08)")
class DetectionTest {

    private static final IdentifiantEtablissement GIM = new IdentifiantEtablissement("SQ-GIM");
    private static final Instant MAINTENANT = Instant.parse("2027-03-16T15:00:00Z");
    private static final Duration HEURE = Duration.ofHours(1);
    private static final SeuilsDeDetection SEUILS = new SeuilsDeDetection(HEURE, 3, 1, 2);
    private static final SujetObserve CURIEUX = new SujetObserve(REFUS_REPETES, "curieux");
    private static final SujetObserve COMPTE = new SujetObserve(VERROUILLAGE_DE_COMPTE, "agente.b");
    private static final SujetObserve APPAREIL = new SujetObserve(TRAME_D_APPAREIL_INCONNU, "SN-ESSAI-1");

    private static void refuse(ThrowingCallable appel, String extrait) {
        assertThatThrownBy(appel).isInstanceOf(EvenementDeSecuriteInvalide.class).hasMessageContaining(extrait);
    }

    private static Occurrence il(SujetObserve sujet, int minutes) {
        return new Occurrence(sujet, MAINTENANT.minus(Duration.ofMinutes(minutes)));
    }

    private static Detection proposee(SujetObserve sujet, int minutesDerniere) {
        Instant derniere = MAINTENANT.minus(Duration.ofMinutes(minutesDerniere));
        return Detection.proposer(UUID.randomUUID(), GIM, new Constat(sujet, new Decompte(1, derniere, derniere),
                new CritereDeDetection(1, HEURE), derniere));
    }

    @Nested
    @DisplayName("valeurs")
    class Valeurs {

        @Test
        @DisplayName("sujets, occurrences, seuils, décomptes, critères et constats refusent l'incomplet")
        void validations() {
            refuse(() -> new SujetObserve(null, "x"), "règle");
            refuse(() -> new SujetObserve(REFUS_REPETES, null), "règle");
            refuse(() -> new SujetObserve(REFUS_REPETES, " "), "règle");
            refuse(() -> new Occurrence(null, MAINTENANT), "sujet");
            refuse(() -> new Occurrence(CURIEUX, null), "sujet");
            refuse(() -> new SeuilsDeDetection(null, 1, 1, 1), "positive");
            refuse(() -> new SeuilsDeDetection(Duration.ZERO, 1, 1, 1), "positive");
            refuse(() -> new SeuilsDeDetection(HEURE.negated(), 1, 1, 1), "positive");
            refuse(() -> new SeuilsDeDetection(HEURE, 0, 1, 1), "au moins 1");
            refuse(() -> new SeuilsDeDetection(HEURE, 1, 0, 1), "au moins 1");
            refuse(() -> new SeuilsDeDetection(HEURE, 1, 1, 0), "au moins 1");
            refuse(() -> new Decompte(0, MAINTENANT, MAINTENANT), "au moins une");
            refuse(() -> new Decompte(1, null, MAINTENANT), "au moins une");
            refuse(() -> new Decompte(1, MAINTENANT, null), "au moins une");
            refuse(() -> new Decompte(1, MAINTENANT, MAINTENANT.minusSeconds(1)), "au moins une");
            refuse(() -> new CritereDeDetection(0, HEURE), "seuil");
            refuse(() -> new CritereDeDetection(1, null), "seuil");
            Decompte decompte = new Decompte(1, MAINTENANT, MAINTENANT);
            CritereDeDetection critere = new CritereDeDetection(1, HEURE);
            refuse(() -> new Constat(null, decompte, critere, MAINTENANT), "constat");
            refuse(() -> new Constat(CURIEUX, null, critere, MAINTENANT), "constat");
            refuse(() -> new Constat(CURIEUX, decompte, null, MAINTENANT), "constat");
            refuse(() -> new Constat(CURIEUX, decompte, critere, null), "constat");
        }

        @Test
        @DisplayName("chaque règle a son seuil; les sujets s'ordonnent par règle puis par désignation")
        void seuilsEtOrdre() {
            assertThat(SEUILS.seuilDe(REFUS_REPETES)).isEqualTo(3);
            assertThat(SEUILS.seuilDe(VERROUILLAGE_DE_COMPTE)).isEqualTo(1);
            assertThat(SEUILS.seuilDe(TRAME_D_APPAREIL_INCONNU)).isEqualTo(2);
            assertThat(CURIEUX.compareTo(COMPTE)).isNegative();
            assertThat(CURIEUX.compareTo(new SujetObserve(REFUS_REPETES, "autre"))).isPositive();
        }
    }

    @Nested
    @DisplayName("constats")
    class Constats {

        @Test
        @DisplayName("un sujet franchit son seuil dans la fenêtre; ce qui en sort ou n'est pas encore arrivé ne compte pas")
        void seuilsEtFenetre() {
            List<Occurrence> occurrences = List.of(il(CURIEUX, 50), il(CURIEUX, 10), il(CURIEUX, 1),
                    il(CURIEUX, 61), il(COMPTE, 30), il(APPAREIL, 20), il(APPAREIL, -5));

            List<Constat> constats = new DetecteurDEvenements(SEUILS).constater(occurrences, List.of(), MAINTENANT);

            assertThat(constats).extracting(Constat::sujet).containsExactly(CURIEUX, COMPTE);
            Constat refus = constats.getFirst();
            assertThat(refus.decompte()).isEqualTo(new Decompte(3, MAINTENANT.minus(Duration.ofMinutes(50)),
                    MAINTENANT.minus(Duration.ofMinutes(1))));
            assertThat(refus.critere()).isEqualTo(new CritereDeDetection(3, HEURE));
            assertThat(refus.releveA()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("une occurrence déjà proposée ne l'est pas deux fois; les suivantes comptent à nouveau")
        void sansDoublon() {
            List<Occurrence> occurrences = new ArrayList<>(List.of(il(COMPTE, 40), il(COMPTE, 30)));
            List<Detection> anterieures = List.of(proposee(COMPTE, 45), proposee(COMPTE, 30), proposee(APPAREIL, 5));
            DetecteurDEvenements detecteur = new DetecteurDEvenements(SEUILS);

            assertThat(detecteur.constater(occurrences, anterieures, MAINTENANT)).isEmpty();

            occurrences.add(il(COMPTE, 2));
            assertThat(detecteur.constater(occurrences, anterieures, MAINTENANT)).singleElement()
                    .extracting(constat -> constat.decompte().nombre()).isEqualTo(1);
        }
    }

    @Nested
    @DisplayName("qualification")
    class LaQualification {

        private final Signature signature = new Signature("exploitation.a", MAINTENANT);

        @Test
        @DisplayName("motivée et signée; ouvrir désigne l'événement, écarter n'en désigne aucun")
        void validations() {
            UUID evenement = UUID.randomUUID();
            refuse(() -> new Qualification(null, "m", null, signature), "décision");
            refuse(() -> new Qualification(DecisionDeQualification.ECARTEE, "m", null, null), "décision");
            refuse(() -> new Qualification(DecisionDeQualification.ECARTEE, " ", null, signature), "motif");
            refuse(() -> new Qualification(DecisionDeQualification.OUVERTE, "m", null, signature), "désigne");
            refuse(() -> new Qualification(DecisionDeQualification.ECARTEE, "m", evenement, signature), "désigne");
            assertThat(new Qualification(DecisionDeQualification.OUVERTE, "m", evenement, signature).evenementEventuel())
                    .contains(evenement);
            assertThat(new Qualification(DecisionDeQualification.ECARTEE, "m", null, signature).evenementEventuel()).isEmpty();
        }

        @Test
        @DisplayName("une détection se qualifie une fois")
        void uneFois() {
            Detection detection = proposee(CURIEUX, 1);
            assertThat(detection.estAQualifier()).isTrue();
            assertThat(detection.qualificationEventuelle()).isEmpty();

            Qualification ecartee = new Qualification(DecisionDeQualification.ECARTEE, "Formation en cours", null, signature);
            Detection qualifiee = detection.qualifier(ecartee);
            assertThat(qualifiee.estAQualifier()).isFalse();
            assertThat(qualifiee.qualificationEventuelle()).contains(ecartee);
            refuse(() -> qualifiee.qualifier(ecartee), "déjà qualifiée");
            assertThatThrownBy(() -> detection.qualifier(null)).isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("une détection porte son identifiant, son établissement et son constat")
        void identite() {
            Constat constat = proposee(CURIEUX, 1).constat();
            refuse(() -> new Detection(null, GIM, constat, null), "constat");
            refuse(() -> new Detection(UUID.randomUUID(), null, constat, null), "constat");
            refuse(() -> new Detection(UUID.randomUUID(), GIM, null, null), "constat");
        }
    }
}
