package ca.vinaitsolution.telesoin.domain.interpretation;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Aide à l'interprétation — les gardes, éprouvées des deux côtés.
 *
 * <p>Même intention que pour le dossier de santé : un refus écrit {@code valeur == null ||
 * valeur.isBlank()} n'est réellement tenu que si les deux entrées sont éprouvées. Ces cas comptent
 * ici plus qu'ailleurs, parce que ce sont eux qui empêchent une lecture automatique mal formée
 * d'entrer au dossier.
 */
@DisplayName("Aide à l'interprétation — les gardes, des deux côtés")
class GardesDeLAideALInterpretationTest {

    /** Le même constat, dans les mots de la personne suivie. */
    private static final String POUR_USAGER =
            "Vos mesures des derniers jours ont été relues par votre équipe de soins.";

    private static final IdentifiantUsager USAGER =
            IdentifiantUsager.de("11111111-1111-4111-8111-111111111111");
    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T12:00:00Z");
    private static final Instant DEBUT = MAINTENANT.minus(Duration.ofDays(14));

    private static Observation observation() {
        return new Observation("Poids", "hausse de 2,8 kg", "71,2 → 74,0 kg les 3 et 9 août");
    }

    @Nested
    @DisplayName("Piste clinique")
    class Pistes {

        @Test
        @DisplayName("refuse un intitulé ou un raisonnement nuls comme vides")
        void champsNuls() {
            assertThatThrownBy(() -> new PisteClinique(null, "raisonnement",
                    PisteClinique.Certitude.FAIBLE, List.of("à vérifier")))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PisteClinique("Piste", null,
                    PisteClinique.Certitude.FAIBLE, List.of("à vérifier")))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("refuse un élément à vérifier nul — écarté avant même d'être lu")
        void elementNul() {
            assertThatThrownBy(() -> new PisteClinique("Piste", "raisonnement",
                    PisteClinique.Certitude.FAIBLE, java.util.Arrays.asList("auscultation", null)))
                    .isInstanceOf(NullPointerException.class);
        }
    }

    @Nested
    @DisplayName("Recommandation")
    class Recommandations {

        @Test
        @DisplayName("refuse un libellé ou une justification nuls comme vides")
        void champsNuls() {
            assertThatThrownBy(() -> new Recommandation(null, Duration.ofHours(4), "motif"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Recommandation("Joindre", Duration.ofHours(4), "  "))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Revue professionnelle")
    class Revues {

        @Test
        @DisplayName("refuse un auteur nul comme un auteur vide")
        void auteurNul() {
            assertThatThrownBy(() -> new RevueProfessionnelle(null,
                    RevueProfessionnelle.Statut.VALIDEE, null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Consentement à l'aide automatisée")
    class Consentements {

        @Test
        @DisplayName("refuse une décision non imputable, quel que soit le vide")
        void auteurNul() {
            assertThatThrownBy(() -> new ConsentementALAideAutomatisee(USAGER, CAPITALE, true, true,
                    MAINTENANT, null, null)).isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Fenêtre soumise au rédacteur")
    class Donnees {

        @Test
        @DisplayName("se dit interprétable dès qu'une seule des trois sources porte quelque chose")
        void interpretableSelonChaqueSource() {
            assertThat(donnees(List.of(point()), List.of(), List.of()).estInterpretable()).isTrue();
            assertThat(donnees(List.of(), List.of(reponse()), List.of()).estInterpretable()).isTrue();
            assertThat(donnees(List.of(), List.of(), List.of(alerte())).estInterpretable()).isTrue();
            assertThat(donnees(List.of(), List.of(), List.of()).estInterpretable()).isFalse();
        }

        @Test
        @DisplayName("rend un protocole vide comme non précisé, et omet un seuil absent")
        void protocoleEtSeuilAbsents() {
            DonneesAInterpreter sansProtocole = new DonneesAInterpreter(USAGER, CAPITALE, "   ",
                    DEBUT, MAINTENANT, null, null,
                    List.of(new DonneesAInterpreter.PointObserve("Poids", new BigDecimal("74"),
                            "kg", MAINTENANT, null, false)),
                    List.of(), List.of(), null, null);

            String expose = sansProtocole.exposeSansIdentifiantDirect();
            assertThat(expose).contains("Protocole de télésuivi appliqué : non précisé.");
            assertThat(expose).doesNotContain("seuil :");
            assertThat(expose).doesNotContain("HORS SEUIL");
        }

        @Test
        @DisplayName("refuse une fenêtre dont le début manque, la fin manque, ou dont l'ordre est faux")
        void fenetreBorneeEtOrientee() {
            assertThatThrownBy(() -> new DonneesAInterpreter(USAGER, CAPITALE, "MPOC", null,
                    MAINTENANT, null, null, List.of(), List.of(), List.of(), null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DonneesAInterpreter(USAGER, CAPITALE, "MPOC", DEBUT, null,
                    null, null, List.of(), List.of(), List.of(), null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new DonneesAInterpreter(USAGER, CAPITALE, "MPOC", MAINTENANT,
                    DEBUT, null, null, List.of(), List.of(), List.of(), null, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("expose un profil sommaire absent sous une forme neutre")
        void profilAbsent() {
            assertThat(donnees(List.of(point()), List.of(), List.of())
                    .exposeSansIdentifiantDirect()).contains("0 ans, sexe non précisé");
        }

        private DonneesAInterpreter donnees(List<DonneesAInterpreter.PointObserve> mesures,
                                            List<DonneesAInterpreter.ReponseObservee> reponses,
                                            List<DonneesAInterpreter.AlerteObservee> alertes) {
            return new DonneesAInterpreter(USAGER, CAPITALE, "MPOC", DEBUT, MAINTENANT, null, null,
                    mesures, reponses, alertes, null, null);
        }

        private DonneesAInterpreter.PointObserve point() {
            return new DonneesAInterpreter.PointObserve("Poids", new BigDecimal("74"), "kg",
                    MAINTENANT, "de 68 à 72 kg", true);
        }

        private DonneesAInterpreter.ReponseObservee reponse() {
            return new DonneesAInterpreter.ReponseObservee("Q", "Titre", MAINTENANT, List.of());
        }

        private DonneesAInterpreter.AlerteObservee alerte() {
            return new DonneesAInterpreter.AlerteObservee("VIGILANCE", "motif", MAINTENANT,
                    "OUVERTE");
        }
    }

    @Nested
    @DisplayName("Synthèse clinique")
    class Syntheses {

        @Test
        @DisplayName("refuse résumé et signature nuls comme vides")
        void champsNuls() {
            assertThatThrownBy(() -> synthese(null, "signature"))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> synthese("résumé", null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("accepte des listes absentes, qu'elle normalise en listes vides")
        void listesNulles() {
            SyntheseClinique sansRien = new SyntheseClinique(UUID.randomUUID(), USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, DEBUT, MAINTENANT, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "résumé", POUR_USAGER, null, null, null, "signature",
                    null);

            assertThat(sansRien.observations()).isEmpty();
            assertThat(sansRien.pistes()).isEmpty();
            assertThat(sansRien.recommandations()).isEmpty();
            assertThat(sansRien.estStatuee()).isFalse();
        }

        @Test
        @DisplayName("refuse d'exister sans fenêtre bornée")
        void fenetreObligatoire() {
            assertThatThrownBy(() -> new SyntheseClinique(UUID.randomUUID(), USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, null, MAINTENANT, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "résumé", POUR_USAGER, List.of(), List.of(),
                    List.of(), "signature", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SyntheseClinique(UUID.randomUUID(), USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, DEBUT, null, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "résumé", POUR_USAGER, List.of(), List.of(),
                    List.of(), "signature", null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new SyntheseClinique(UUID.randomUUID(), USAGER, null,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, DEBUT, MAINTENANT, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "résumé", POUR_USAGER, List.of(), List.of(),
                    List.of(), "signature", null)).isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("se sait statuée dès qu'une revue existe")
        void statuee() {
            SyntheseClinique statuee = new SyntheseClinique(UUID.randomUUID(), USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, DEBUT, MAINTENANT, 1,
                    NiveauDePreoccupation.RIEN_A_SIGNALER, "résumé", POUR_USAGER, List.of(), List.of(),
                    List.of(), "signature",
                    new RevueProfessionnelle("inf.tremblay", RevueProfessionnelle.Statut.VALIDEE,
                            null, MAINTENANT));

            assertThat(statuee.estStatuee()).isTrue();
        }

        private SyntheseClinique synthese(String resume, String signature) {
            return new SyntheseClinique(UUID.randomUUID(), USAGER, CAPITALE,
                    SyntheseClinique.Declencheur.DEMANDE_USAGER, MAINTENANT, DEBUT, MAINTENANT, 1,
                    NiveauDePreoccupation.A_SURVEILLER, resume, POUR_USAGER, List.of(observation()), List.of(),
                    List.of(), signature, null);
        }
    }
}
