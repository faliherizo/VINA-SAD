package ca.vinaitsolution.telesoin.domain.protocole;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.EtatPersisteOccurrence;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.mesure.StatutMesureAttendue;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ce que les règles refusent d'être, et ce que le moteur écarte.
 *
 * <p>Une règle mal formée ne se signale pas : elle ne se déclenche simplement jamais. Le pilote qui
 * l'a écrite la croit active, l'écran la montre dans la liste des règles du protocole, et personne
 * ne saura qu'une surveillance annoncée n'a jamais eu lieu — jusqu'à ce qu'un événement qu'elle
 * devait détecter passe inaperçu.
 */
@DisplayName("Invariantes du moteur et des règles")
class InvariantesDuMoteurEtDesReglesTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");

    private static Mesure mesure(Parametre parametre, String valeur, Instant priseA) {
        return Mesure.saisie(USAGER, CIUSSS, parametre, new BigDecimal(valeur), priseA, priseA,
                ModeCollecte.SAISIE_USAGER);
    }

    @Nested
    @DisplayName("Règles d'alerte")
    class Regles {

        @Test
        @DisplayName("toute règle porte un code, un paramètre et un niveau")
        void exigeCodeParametreNiveau() {
            assertThatThrownBy(() -> new RegleAlerte.HorsSeuil(null, Parametre.POIDS,
                    NiveauAlerte.URGENTE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("code");
            assertThatThrownBy(() -> new RegleAlerte.HorsSeuil("  ", Parametre.POIDS,
                    NiveauAlerte.URGENTE))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleAlerte.HorsSeuil("R", null, NiveauAlerte.URGENTE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("paramètre");
            assertThatThrownBy(() -> new RegleAlerte.HorsSeuil("R", Parametre.POIDS, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une variation déclenchante est strictement positive")
        void variationStrictementPositive() {
            /*
             * Une variation nulle déclencherait à chaque mesure, une variation négative jamais.
             * Les deux paraissent enregistrées, et la liste des règles du protocole les affiche
             * comme les autres.
             */
            for (String delta : new String[] {"0", "-1"}) {
                assertThatThrownBy(() -> new RegleAlerte.VariationSurFenetre("R", Parametre.POIDS,
                        NiveauAlerte.URGENTE, new BigDecimal(delta), Duration.ofDays(3)))
                        .as("delta %s", delta)
                        .isInstanceOf(RegleMetierViolee.class)
                        .hasMessageContaining("strictement positive");
            }
            assertThatThrownBy(() -> new RegleAlerte.VariationSurFenetre("R", Parametre.POIDS,
                    NiveauAlerte.URGENTE, null, Duration.ofDays(3)))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une fenêtre d'observation est strictement positive")
        void fenetreStrictementPositive() {
            for (Duration fenetre : new Duration[] {null, Duration.ZERO, Duration.ofDays(-1)}) {
                assertThatThrownBy(() -> new RegleAlerte.VariationSurFenetre("R", Parametre.POIDS,
                        NiveauAlerte.URGENTE, new BigDecimal("2"), fenetre))
                        .as("fenêtre %s", fenetre)
                        .isInstanceOf(RegleMetierViolee.class);
            }
        }

        @Test
        @DisplayName("une règle sur réponse désigne son questionnaire et sa question")
        void regleSurReponseExigeSesCodes() {
            assertThatThrownBy(() -> new RegleAlerte.ReponseAuQuestionnaire("R", Parametre.POIDS,
                    NiveauAlerte.URGENTE, null, "TOUX", Set.of("OUI"), Duration.ofDays(1), false))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("questionnaire");
            assertThatThrownBy(() -> new RegleAlerte.ReponseAuQuestionnaire("R", Parametre.POIDS,
                    NiveauAlerte.URGENTE, "  ", "TOUX", Set.of("OUI"), Duration.ofDays(1), false))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleAlerte.ReponseAuQuestionnaire("R", Parametre.POIDS,
                    NiveauAlerte.URGENTE, "MPOC-J", null, Set.of("OUI"), Duration.ofDays(1), false))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new RegleAlerte.ReponseAuQuestionnaire("R", Parametre.POIDS,
                    NiveauAlerte.URGENTE, "MPOC-J", "  ", Set.of("OUI"), Duration.ofDays(1), false))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("la fenêtre d'une règle sur réponse est positive et n'excède pas trente jours")
        void fenetreDUneRegleSurReponse() {
            // Au-delà, une réponse ancienne armerait la règle des semaines après avoir été donnée,
            // sur un état qui n'a plus rien à voir.
            for (Duration fenetre : new Duration[] {null, Duration.ZERO, Duration.ofDays(-1)}) {
                assertThatThrownBy(() -> new RegleAlerte.ReponseAuQuestionnaire("R",
                        Parametre.POIDS, NiveauAlerte.URGENTE, "MPOC-J", "TOUX", Set.of("OUI"),
                        fenetre, false))
                        .isInstanceOf(RegleMetierViolee.class);
            }
            assertThatThrownBy(() -> new RegleAlerte.ReponseAuQuestionnaire("R", Parametre.POIDS,
                    NiveauAlerte.URGENTE, "MPOC-J", "TOUX", Set.of("OUI"), Duration.ofDays(31),
                    false))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("trente jours");
        }

        @Test
        @DisplayName("les valeurs déclenchantes sont élaguées, et une règle sans valeur est refusée")
        void valeursDeclenchantes() {
            RegleAlerte.ReponseAuQuestionnaire regle = new RegleAlerte.ReponseAuQuestionnaire("R",
                    Parametre.POIDS, NiveauAlerte.URGENTE, "MPOC-J", "TOUX",
                    Set.of(" OUI ", "NON"), Duration.ofDays(1), false);

            assertThat(regle.valeursDeclenchantes()).containsExactlyInAnyOrder("OUI", "NON");
            assertThatThrownBy(() -> new RegleAlerte.ReponseAuQuestionnaire("R", Parametre.POIDS,
                    NiveauAlerte.URGENTE, "MPOC-J", "TOUX", null, Duration.ofDays(1), false))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une conjonction requiert au moins deux composantes")
        void conjonctionExigeDeuxComposantes() {
            // Une conjonction à une seule règle est cette règle : la présenter comme une
            // combinaison ferait croire à une condition plus stricte qu'elle ne l'est.
            RegleAlerte seule = new RegleAlerte.HorsSeuil("A", Parametre.POIDS,
                    NiveauAlerte.URGENTE);

            assertThatThrownBy(() -> new RegleAlerte.Conjonction("C", Parametre.POIDS,
                    NiveauAlerte.URGENTE, List.of(seule)))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("deux règles");
            assertThatThrownBy(() -> new RegleAlerte.Conjonction("C", Parametre.POIDS,
                    NiveauAlerte.URGENTE, null))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Jeu de seuils")
    class Seuils {

        @Test
        @DisplayName("il porte l'auteur de sa version et au moins un seuil")
        void exigeAuteurEtSeuils() {
            Map<Parametre, Seuil> unSeuil = Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92));

            assertThatThrownBy(() -> JeuDeSeuils.initial(USAGER, T0, null, unSeuil))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> JeuDeSeuils.initial(USAGER, T0, "  ", unSeuil))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("un jeu sans seuil est licite : tout paramètre suivi n'en demande pas")
        void jeuSansSeuil() {
            /*
             * La prise de médicament ou la détection de chute se surveillent par des règles
             * d'absence ou d'événement, sans borne numérique. Refuser un jeu vide interdirait ces
             * protocoles-là.
             */
            for (Map<Parametre, Seuil> aucun : List.of(Map.<Parametre, Seuil>of())) {
                JeuDeSeuils jeu = JeuDeSeuils.initial(USAGER, T0, "p.tremblay", aucun);
                assertThat(jeu.pour(Parametre.POIDS)).isEmpty();
            }
            assertThat(JeuDeSeuils.initial(USAGER, T0, "p.tremblay", null)
                    .pour(Parametre.POIDS)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Moteur de règles")
    class Moteur {

        private final JeuDeSeuils seuils = JeuDeSeuils.initial(USAGER, T0, "p.tremblay",
                Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)));

        @Test
        @DisplayName("un historique sans mesure ni réponse vaut listes vides, non une erreur")
        void historiqueAbsent() {
            MoteurDeRegles.Historique vide = new MoteurDeRegles.Historique(null, null);

            assertThat(vide.mesures()).isEmpty();
            assertThat(vide.reponses()).isEmpty();
        }

        @Test
        @DisplayName("une règle qui observe un autre paramètre est écartée sans être évaluée")
        void regleSurUnAutreParametre() {
            /*
             * Sans cette garde, une règle de poids serait évaluée contre une saturation : le seuil
             * du poids ne s'appliquerait à rien, et selon l'implémentation elle se déclencherait
             * toujours ou jamais.
             */
            RegleAlerte reglePoids = new RegleAlerte.HorsSeuil("POIDS", Parametre.POIDS,
                    NiveauAlerte.URGENTE);

            List<MoteurDeRegles.Declenchement> declenchements = MoteurDeRegles.evaluer(
                    List.of(reglePoids), mesure(Parametre.SATURATION_OXYGENE, "85", T0), seuils,
                    new MoteurDeRegles.Historique(List.of(), List.of()));

            assertThat(declenchements).isEmpty();
        }

        @Test
        @DisplayName("une règle sur réponse exigeant une mesure hors seuil se tait si la mesure est normale")
        void symptomeSurMesureNormale() {
            /*
             * C'est l'intérêt même de la combinaison : un essoufflement déclaré sur une saturation
             * normale n'est pas une décompensation. En faire une alerte noierait celles qui en
             * sont.
             */
            RegleAlerte regle = new RegleAlerte.ReponseAuQuestionnaire("EXACERBATION",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE, "MPOC-J", "ESSOUFFLEMENT",
                    Set.of("BEAUCOUP_PLUS"), Duration.ofHours(24), true);
            MoteurDeRegles.Historique avecReponse = new MoteurDeRegles.Historique(List.of(),
                    List.of(new MoteurDeRegles.ReponseObservee("MPOC-J", "ESSOUFFLEMENT",
                            "BEAUCOUP_PLUS", T0)));

            assertThat(MoteurDeRegles.evaluer(List.of(regle),
                    mesure(Parametre.SATURATION_OXYGENE, "97", T0), seuils, avecReponse))
                    .as("saturation normale : la combinaison ne se déclenche pas")
                    .isEmpty();
            assertThat(MoteurDeRegles.evaluer(List.of(regle),
                    mesure(Parametre.SATURATION_OXYGENE, "85", T0), seuils, avecReponse))
                    .as("saturation basse et symptôme déclaré : la combinaison se déclenche")
                    .hasSize(1);
        }

        @Test
        @DisplayName("une occurrence satisfaite interrompt la série d'absences")
        void serieInterrompue() {
            /*
             * Compter les absences à travers une mesure réellement transmise ferait partir une
             * alerte « trois jours sans mesure » chez quelqu'un qui a mesuré hier.
             */
            RegleAlerte absence = new RegleAlerte.AbsenceDeMesure("ABSENCE",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE, 2);

            assertThat(MoteurDeRegles.evaluerAbsences(List.of(absence), List.of(
                    occurrence(T0, StatutMesureAttendue.NON_PRISE),
                    occurrence(T0.minus(Duration.ofDays(1)), StatutMesureAttendue.SATISFAITE),
                    occurrence(T0.minus(Duration.ofDays(2)), StatutMesureAttendue.NON_PRISE))))
                    .as("une seule absence depuis la dernière mesure transmise")
                    .isEmpty();

            assertThat(MoteurDeRegles.evaluerAbsences(List.of(absence), List.of(
                    occurrence(T0, StatutMesureAttendue.NON_PRISE),
                    occurrence(T0.minus(Duration.ofDays(1)), StatutMesureAttendue.NON_PRISE))))
                    .hasSize(1);
        }

        @Test
        @DisplayName("une règle qui n'est pas une règle d'absence est ignorée par ce passage")
        void reglesNonPertinentesIgnorees() {
            RegleAlerte horsSeuil = new RegleAlerte.HorsSeuil("SPO2",
                    Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE);

            assertThat(MoteurDeRegles.evaluerAbsences(List.of(horsSeuil),
                    List.of(occurrence(T0, StatutMesureAttendue.NON_PRISE)))).isEmpty();
        }

        @Test
        @DisplayName("une mesure hors de la fenêtre d'observation n'entre pas dans la comparaison")
        void mesureHorsFenetre() {
            RegleAlerte variation = new RegleAlerte.VariationSurFenetre("POIDS-VAR",
                    Parametre.POIDS, NiveauAlerte.URGENTE, new BigDecimal("2"),
                    Duration.ofDays(3));
            Mesure ancienne = mesure(Parametre.POIDS, "70", T0.minus(Duration.ofDays(10)));

            assertThat(MoteurDeRegles.evaluer(List.of(variation),
                    mesure(Parametre.POIDS, "75", T0),
                    JeuDeSeuils.initial(USAGER, T0, "p.tremblay",
                            Map.of(Parametre.POIDS, Seuil.auPlus(80))),
                    new MoteurDeRegles.Historique(List.of(ancienne), List.of())))
                    .as("une pesée d'il y a dix jours ne sert pas de référence à une fenêtre de trois")
                    .isEmpty();
        }

        private MesureAttendue occurrence(Instant echeance, StatutMesureAttendue statut) {
            return MesureAttendue.reconstituer(UUID.randomUUID(),
                    new PlanificationMesure(USAGER, CIUSSS, Parametre.SATURATION_OXYGENE,
                            echeance, Duration.ofHours(4), 1),
                    new EtatPersisteOccurrence(statut, null, null, null));
        }
    }
}
