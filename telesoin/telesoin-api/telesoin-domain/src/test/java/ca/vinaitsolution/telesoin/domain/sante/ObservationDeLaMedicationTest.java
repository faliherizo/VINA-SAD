package ca.vinaitsolution.telesoin.domain.sante;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.Referentiel;
import ca.vinaitsolution.telesoin.domain.referentiel.SemenceDeValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication.Consignation;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication.Constat;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication.Sujet;
import ca.vinaitsolution.telesoin.domain.sante.ObservationDeLaMedication.Suites;
import java.time.Instant;
import java.util.List;
import java.util.Optional;
import java.util.UUID;
import java.util.concurrent.atomic.AtomicLong;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Suivi infirmier de la médication (addenda 1, Q40; ADR-0176)")
class ObservationDeLaMedicationTest {

    private static final IdentifiantEtablissement ICI = new IdentifiantEtablissement("SQ-GIM");
    private static final IdentifiantUsager RITA = new IdentifiantUsager(new UUID(561, 1));
    private static final UUID METOPROLOL = new UUID(561, 2);
    private static final Instant MAINTENANT = Instant.parse("2026-12-01T14:00:00Z");
    private static final Instant MATIN = Instant.parse("2026-12-01T13:00:00Z");
    private static final AtomicLong RANG = new AtomicLong(200);
    private static final Referentiel ADHESIONS = Referentiel.semer(ObservationDeLaMedication.adhesions(), ICI,
            () -> new UUID(561, RANG.incrementAndGet()), Optional.empty());
    private static final ValeurDeReferentiel CONFORME = ADHESIONS.parCode("PRISE_CONFORME").orElseThrow();
    private static final ValeurDeReferentiel REFUS = ADHESIONS.parCode("REFUS").orElseThrow();
    private static final Consignation PAR_ANNIE = new Consignation("inf.annie", MAINTENANT);

    private static UUID nouvel() {
        return new UUID(561, RANG.incrementAndGet());
    }

    private static Constat constat(ValeurDeReferentiel adhesion, String effets, String reaction, String intervention) {
        return new Constat(MATIN, adhesion.id(), Optional.ofNullable(effets), Optional.ofNullable(reaction),
                Optional.ofNullable(intervention));
    }

    private static ObservationDeLaMedication observation(Constat constat, Suites suites,
                                                         AddendumDeCorrection addendum) {
        return new ObservationDeLaMedication(nouvel(), new Sujet(RITA, ICI, Optional.of(METOPROLOL)), constat, suites,
                PAR_ANNIE, Optional.ofNullable(addendum));
    }

    private static void refus(Runnable geste, String message) {
        assertThatThrownBy(geste::run).isInstanceOf(RegleMetierViolee.class).hasMessage(message);
    }

    @Nested
    @DisplayName("Le constat")
    class LeConstat {

        @Test
        @DisplayName("dit quand et quelle adhésion; textes nettoyés et bornés")
        void dateEtAdhesion() {
            Constat lu = constat(CONFORME, "  Somnolence ", " ", null);
            assertThat(lu.effetsSecondaires()).contains("Somnolence");
            assertThat(lu.reaction()).isEmpty();
            assertThat(lu.signaleUnEffet()).isTrue();
            assertThat(constat(CONFORME, null, "Urticaire", null).signaleUnEffet()).isTrue();
            assertThat(new Constat(MATIN, CONFORME.id(), null, null, null).signaleUnEffet()).isFalse();
            String quand = "Un suivi de la médication dit quand il a été observé et quelle adhésion à la prise.";
            refus(() -> new Constat(null, CONFORME.id(), null, null, null), quand);
            refus(() -> new Constat(MATIN, null, null, null, null), quand);
            String long_ = "Les effets, la réaction et l'intervention tiennent chacun en 1 000 caractères.";
            refus(() -> constat(CONFORME, "x".repeat(1_001), null, null), long_);
            refus(() -> constat(CONFORME, null, "x".repeat(1_001), null), long_);
            refus(() -> constat(CONFORME, null, null, "x".repeat(1_001)), long_);
        }

        @Test
        @DisplayName("un écart, un effet ou une réaction appellent une intervention; la prise conforme non")
        void ecart() {
            ObservationDeLaMedication conforme = observation(constat(CONFORME, null, null, null), null, null);
            assertThat(conforme.exigerUneInterventionSiEcart(CONFORME)).isSameAs(conforme);
            String message = "Un écart d'adhésion, un effet ou une réaction observés appellent une intervention : "
                    + "dites ce qui a été fait.";
            refus(() -> observation(constat(REFUS, null, null, null), null, null).exigerUneInterventionSiEcart(REFUS),
                    message);
            refus(() -> observation(constat(CONFORME, "Somnolence", null, null), null, null)
                    .exigerUneInterventionSiEcart(CONFORME), message);
            ObservationDeLaMedication refusee = observation(constat(REFUS, null, null, "Appel au médecin"), null, null);
            assertThat(refusee.exigerUneInterventionSiEcart(REFUS)).isSameAs(refusee);
            assertThatThrownBy(() -> conforme.exigerUneInterventionSiEcart(REFUS))
                    .isInstanceOf(IllegalArgumentException.class);
        }
    }

    @Nested
    @DisplayName("L'observation consignée")
    class Consignee {

        @Test
        @DisplayName("nomme son usager et qui la consigne; ne précède pas l'observation")
        void imputable() {
            String nomme = "Un suivi de la médication nomme son usager et son établissement.";
            refus(() -> new Sujet(null, ICI, Optional.empty()), nomme);
            refus(() -> new Sujet(RITA, null, Optional.empty()), nomme);
            assertThat(new Sujet(RITA, ICI, null).medicament()).isEmpty();
            Constat constat = constat(CONFORME, null, null, null);
            Sujet sujet = new Sujet(RITA, ICI, Optional.empty());
            refus(() -> new ObservationDeLaMedication(null, sujet, constat, null, PAR_ANNIE, null), nomme);
            refus(() -> new ObservationDeLaMedication(nouvel(), null, constat, null, PAR_ANNIE, null), nomme);
            refus(() -> new ObservationDeLaMedication(nouvel(), sujet, null, null, PAR_ANNIE, null), nomme);
            refus(() -> new ObservationDeLaMedication(nouvel(), sujet, constat, null, null, null), nomme);
            ObservationDeLaMedication lue = new ObservationDeLaMedication(nouvel(), sujet, constat, null, PAR_ANNIE,
                    null);
            assertThat(lue.suites()).isEqualTo(Suites.AUCUNE);
            assertThat(lue.addendum()).isEmpty();
            String imputable = "Un suivi de la médication nomme qui le consigne, et quand.";
            refus(() -> new Consignation(null, MAINTENANT), imputable);
            refus(() -> new Consignation(" ", MAINTENANT), imputable);
            refus(() -> new Consignation("x".repeat(129), MAINTENANT), imputable);
            refus(() -> new Consignation("inf.annie", null), imputable);
            refus(() -> new ObservationDeLaMedication(nouvel(), sujet, constat, null,
                    new Consignation("inf.annie", MATIN.minusSeconds(1)), null),
                    "On ne consigne pas une observation avant de l'avoir faite.");
        }

        @Test
        @DisplayName("seule une réaction décrite se verse au volet allergique")
        void allergieVersee() {
            String message = "Seule une réaction observée se verse au volet allergique : décrivez-la.";
            ObservationDeLaMedication sansReaction = observation(constat(REFUS, null, null, "Rappel"), null, null);
            refus(sansReaction::reactionAVerser, message);
            refus(() -> sansReaction.avecLesSuites(new Suites(Optional.of(nouvel()), Optional.empty())), message);
            ObservationDeLaMedication avecReaction = observation(constat(CONFORME, null, "Urticaire", "Antihistaminique"),
                    null, null);
            assertThat(avecReaction.reactionAVerser()).isEqualTo("Urticaire");
            UUID allergie = nouvel();
            UUID tache = nouvel();
            ObservationDeLaMedication suivie = avecReaction.avecLesSuites(new Suites(Optional.of(allergie),
                    Optional.of(tache)));
            assertThat(suivie.suites().allergie()).contains(allergie);
            assertThat(suivie.suites().tache()).contains(tache);
            assertThat(suivie.identifiant()).isEqualTo(avecReaction.identifiant());
            assertThat(new Suites(null, null)).isEqualTo(Suites.AUCUNE);
        }

        @Test
        @DisplayName("ne se corrige pas elle-même")
        void soiMeme() {
            UUID meme = nouvel();
            refus(() -> new ObservationDeLaMedication(meme, new Sujet(RITA, ICI, Optional.empty()),
                    constat(CONFORME, null, null, null), null, PAR_ANNIE,
                    Optional.of(new AddendumDeCorrection(meme, "Erreur"))),
                    "Un suivi de la médication ne se corrige pas lui-même.");
        }
    }

    @Nested
    @DisplayName("L'historique du suivi")
    class Historique {

        @Test
        @DisplayName("la plus récente d'abord; une observation corrigée reste lisible, et ne se corrige qu'une fois")
        void corrections() {
            ObservationDeLaMedication premiere = observation(constat(CONFORME, null, null, null), null, null);
            ObservationDeLaMedication addendum = new ObservationDeLaMedication(nouvel(),
                    new Sujet(RITA, ICI, Optional.empty()), constat(REFUS, null, null, "Rappel au médecin"), null,
                    new Consignation("inf.annie", MAINTENANT.plusSeconds(60)),
                    Optional.of(new AddendumDeCorrection(premiere.identifiant(), "Adhésion mal saisie")));
            HistoriqueDesObservations historique = HistoriqueDesObservations.de(List.of(premiere, addendum));
            assertThat(historique.lignes()).extracting(HistoriqueDesObservations.Ligne::observation)
                    .containsExactly(addendum, premiere);
            assertThat(historique.lignes().get(1).corrigeePar()).contains(addendum.identifiant());
            assertThat(historique.lignes().get(0).estCorrigee()).isFalse();
            assertThat(historique.exigerCorrigeable(addendum.identifiant())).isEqualTo(addendum);
            refus(() -> historique.exigerCorrigeable(premiere.identifiant()),
                    "Ce suivi est déjà corrigé : corrigez l'addendum le plus récent.");
            refus(() -> historique.exigerCorrigeable(nouvel()),
                    "Ce suivi de la médication n'est pas au dossier de cet usager.");
        }
    }

    @Nested
    @DisplayName("Les adhésions de départ")
    class Adhesions {

        @Test
        @DisplayName("cinq adhésions du dossier de santé; l'écart se lit à l'attribut, vrai par défaut")
        void semence() {
            assertThat(ObservationDeLaMedication.adhesions().cle()).isEqualTo("adhesion-a-la-medication");
            assertThat(ObservationDeLaMedication.adhesions().module().valeur()).isEqualTo("dossier-sante");
            assertThat(ObservationDeLaMedication.adhesions().semence()).extracting(SemenceDeValeur::code)
                    .containsExactly("PRISE_CONFORME", "PRISE_PARTIELLE", "NON_PRISE", "REFUS", "NON_EVALUEE");
            assertThat(ADHESIONS.valeurs()).filteredOn(valeur -> valeur.attributVrai(ObservationDeLaMedication
                    .EST_UN_ECART)).extracting(ValeurDeReferentiel::code)
                    .containsExactly("PRISE_PARTIELLE", "NON_PRISE", "REFUS");
            assertThat(ObservationDeLaMedication.adhesions().semence()).allMatch(valeur -> valeur.libelles()
                    .anglais() != null);
        }
    }

    @Nested
    @DisplayName("L'allergie déjà connue")
    class AllergieConnue {

        private AllergieOuIntolerance allergie(String substance) {
            return AllergieOuIntolerance.consigner(new AllergieOuIntolerance.Declaration(RITA, ICI, substance,
                    ListesDEssai.MEDICAMENT, ListesDEssai.LEGERE, null), ListesDEssai.lue(ListesDEssai.LEGERE),
                    "inf.annie", MAINTENANT);
        }

        @Test
        @DisplayName("désigne la même substance sans accent, casse ni blancs, tant qu'elle est opposable")
        void memeSubstance() {
            AllergieOuIntolerance penicilline = allergie("Pénicilline");
            assertThat(penicilline.designeLaMemeSubstance("  penicilline ")).isTrue();
            assertThat(penicilline.designeLaMemeSubstance("Pénicilline V")).isFalse();
            assertThat(penicilline.designeLaMemeSubstance(null)).isFalse();
            penicilline.reviser(StatutAllergie.INFIRMEE, ListesDEssai.lue(ListesDEssai.LEGERE), null,
                    "Test de provocation négatif", "inf.annie", MAINTENANT);
            assertThat(penicilline.designeLaMemeSubstance("Pénicilline")).isFalse();
        }
    }
}
