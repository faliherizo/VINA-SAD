package ca.vinaitsolution.telesoin.domain.protocole;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.mesure.MesureAttendue;
import ca.vinaitsolution.telesoin.domain.mesure.PlanificationMesure;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

@DisplayName("Moteur de règles d'alerte")
class MoteurDeReglesTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement ETABLISSEMENT = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2027-11-15T08:00:00Z");

    private JeuDeSeuils seuils(Map<Parametre, Seuil> valeurs) {
        return JeuDeSeuils.initial(USAGER, MAINTENANT.minus(Duration.ofDays(30)), "pilote.clinique", valeurs);
    }

    private Mesure mesure(Parametre parametre, String valeur, Instant priseA) {
        return Mesure.automatique(USAGER, ETABLISSEMENT, parametre, new BigDecimal(valeur),
                priseA, priseA, "APP-001");
    }

    @Nested
    @DisplayName("Règle « hors seuil »")
    class HorsSeuil {

        private final RegleAlerte.HorsSeuil regle = new RegleAlerte.HorsSeuil(
                "SPO2-BAS", Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE);

        @Test
        @DisplayName("se déclenche sous la borne inférieure et rapporte le seuil appliqué")
        void seDeclencheSousLaBorne() {
            JeuDeSeuils jeu = seuils(Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)));

            List<MoteurDeRegles.Declenchement> resultats = MoteurDeRegles.evaluer(List.of(regle),
                    mesure(Parametre.SATURATION_OXYGENE, "88", MAINTENANT), jeu, MoteurDeRegles.Historique.vide());

            assertThat(resultats).hasSize(1);
            assertThat(resultats.getFirst().niveau()).isEqualTo(NiveauAlerte.URGENTE);
            assertThat(resultats.getFirst().seuilApplique()).isEqualTo(Seuil.auMoins(92));
            assertThat(resultats.getFirst().numeroVersionSeuils()).isEqualTo(1);
            assertThat(resultats.getFirst().explication()).contains("88").contains("≥ 92");
        }

        @Test
        @DisplayName("reste muette lorsque la valeur est dans les bornes")
        void resteMuetteDansLesBornes() {
            JeuDeSeuils jeu = seuils(Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)));

            assertThat(MoteurDeRegles.evaluer(List.of(regle),
                    mesure(Parametre.SATURATION_OXYGENE, "95", MAINTENANT), jeu,
                    MoteurDeRegles.Historique.vide())).isEmpty();
        }

        @Test
        @DisplayName("reste muette si aucun seuil n'est défini pour ce paramètre")
        void resteMuetteSansSeuil() {
            JeuDeSeuils jeu = seuils(Map.of(Parametre.POIDS, Seuil.entre(60, 90)));

            assertThat(MoteurDeRegles.evaluer(List.of(regle),
                    mesure(Parametre.SATURATION_OXYGENE, "70", MAINTENANT), jeu,
                    MoteurDeRegles.Historique.vide())).isEmpty();
        }

        @Test
        @DisplayName("respecte les seuils personnalisés par usager")
        void respecteLesSeuilsPersonnalises() {
            // Un usager MPOC vit habituellement autour de 89 % : son seuil est abaissé.
            JeuDeSeuils jeu = seuils(Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(86)));

            assertThat(MoteurDeRegles.evaluer(List.of(regle),
                    mesure(Parametre.SATURATION_OXYGENE, "88", MAINTENANT), jeu,
                    MoteurDeRegles.Historique.vide())).isEmpty();
        }
    }

    @Nested
    @DisplayName("Règle « variation sur fenêtre »")
    class Variation {

        private final RegleAlerte.VariationSurFenetre regle = new RegleAlerte.VariationSurFenetre(
                "POIDS-DELTA", Parametre.POIDS, NiveauAlerte.VIGILANCE,
                new BigDecimal("2.0"), Duration.ofDays(3));

        @Test
        @DisplayName("détecte une prise de poids rapide, signal de décompensation cardiaque")
        void detecteUnePriseDePoidsRapide() {
            MoteurDeRegles.Historique historique = new MoteurDeRegles.Historique(List.of(
                    mesure(Parametre.POIDS, "78.0", MAINTENANT.minus(Duration.ofDays(2))),
                    mesure(Parametre.POIDS, "78.9", MAINTENANT.minus(Duration.ofDays(1)))));

            List<MoteurDeRegles.Declenchement> resultats = MoteurDeRegles.evaluer(List.of(regle),
                    mesure(Parametre.POIDS, "80.5", MAINTENANT), seuils(Map.of()), historique);

            assertThat(resultats).hasSize(1);
            assertThat(resultats.getFirst().explication()).contains("2.5").contains("3 jour");
        }

        @Test
        @DisplayName("ignore une variation antérieure à la fenêtre d'observation")
        void ignoreHorsFenetre() {
            MoteurDeRegles.Historique historique = new MoteurDeRegles.Historique(List.of(
                    mesure(Parametre.POIDS, "78.0", MAINTENANT.minus(Duration.ofDays(10)))));

            assertThat(MoteurDeRegles.evaluer(List.of(regle),
                    mesure(Parametre.POIDS, "82.0", MAINTENANT), seuils(Map.of()), historique)).isEmpty();
        }

        @Test
        @DisplayName("reste muette sans historique — une première mesure ne varie pas")
        void resteMuetteSansHistorique() {
            assertThat(MoteurDeRegles.evaluer(List.of(regle),
                    mesure(Parametre.POIDS, "80.0", MAINTENANT), seuils(Map.of()),
                    MoteurDeRegles.Historique.vide())).isEmpty();
        }
    }

    @Nested
    @DisplayName("Règle « absence de mesure »")
    class Absence {

        private final RegleAlerte.AbsenceDeMesure regle = new RegleAlerte.AbsenceDeMesure(
                "POIDS-ABSENT", Parametre.POIDS, NiveauAlerte.VIGILANCE, 3);

        private MesureAttendue occurrence(Instant echeance, boolean nonPrise) {
            MesureAttendue attendue = MesureAttendue.planifier(new PlanificationMesure(
                    USAGER, ETABLISSEMENT, Parametre.POIDS, echeance, Duration.ofHours(2), 1));
            if (nonPrise) {
                attendue.echoir(echeance.plus(Duration.ofHours(3)));
            }
            return attendue;
        }

        @Test
        @DisplayName("se déclenche après trois occurrences non prises consécutives")
        void seDeclencheApresTroisAbsences() {
            List<MesureAttendue> occurrences = List.of(
                    occurrence(MAINTENANT.minus(Duration.ofDays(3)), true),
                    occurrence(MAINTENANT.minus(Duration.ofDays(2)), true),
                    occurrence(MAINTENANT.minus(Duration.ofDays(1)), true));

            List<MoteurDeRegles.Declenchement> resultats =
                    MoteurDeRegles.evaluerAbsences(List.of(regle), occurrences);

            assertThat(resultats).hasSize(1);
            assertThat(resultats.getFirst().niveau()).isEqualTo(NiveauAlerte.VIGILANCE);
        }

        @Test
        @DisplayName("ne se déclenche pas en deçà du nombre d'occurrences configuré")
        void neSeDeclenchePasTropTot() {
            List<MesureAttendue> occurrences = List.of(
                    occurrence(MAINTENANT.minus(Duration.ofDays(2)), true),
                    occurrence(MAINTENANT.minus(Duration.ofDays(1)), true));

            assertThat(MoteurDeRegles.evaluerAbsences(List.of(regle), occurrences)).isEmpty();
        }

        @Test
        @DisplayName("une mesure satisfaite interrompt la série d'absences")
        void uneMesureSatisfaiteInterrompLaSerie() {
            MesureAttendue satisfaite = occurrence(MAINTENANT.minus(Duration.ofDays(2)), false);
            satisfaite.rapprocher(mesure(Parametre.POIDS, "78.0", MAINTENANT.minus(Duration.ofDays(2))),
                    MAINTENANT.minus(Duration.ofDays(2)));

            List<MesureAttendue> occurrences = List.of(
                    occurrence(MAINTENANT.minus(Duration.ofDays(4)), true),
                    occurrence(MAINTENANT.minus(Duration.ofDays(3)), true),
                    satisfaite,
                    occurrence(MAINTENANT.minus(Duration.ofDays(1)), true));

            assertThat(MoteurDeRegles.evaluerAbsences(List.of(regle), occurrences)).isEmpty();
        }
    }

    @Nested
    @DisplayName("Conjonction de règles")
    class Conjonction {

        @Test
        @DisplayName("ne se déclenche que si toutes les composantes se déclenchent")
        void toutesLesComposantes() {
            RegleAlerte.HorsSeuil spo2 = new RegleAlerte.HorsSeuil(
                    "SPO2-BAS", Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE);
            RegleAlerte.VariationSurFenetre variation = new RegleAlerte.VariationSurFenetre(
                    "SPO2-CHUTE", Parametre.SATURATION_OXYGENE, NiveauAlerte.VIGILANCE,
                    new BigDecimal("3"), Duration.ofDays(2));
            RegleAlerte.Conjonction conjonction = new RegleAlerte.Conjonction(
                    "MPOC-DETERIORATION", Parametre.SATURATION_OXYGENE, NiveauAlerte.CRITIQUE,
                    List.of(spo2, variation));

            JeuDeSeuils jeu = seuils(Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)));
            MoteurDeRegles.Historique historique = new MoteurDeRegles.Historique(List.of(
                    mesure(Parametre.SATURATION_OXYGENE, "94", MAINTENANT.minus(Duration.ofDays(1)))));

            List<MoteurDeRegles.Declenchement> avecLesDeux = MoteurDeRegles.evaluer(List.of(conjonction),
                    mesure(Parametre.SATURATION_OXYGENE, "88", MAINTENANT), jeu, historique);
            assertThat(avecLesDeux).hasSize(1);
            assertThat(avecLesDeux.getFirst().niveau()).isEqualTo(NiveauAlerte.CRITIQUE);
            assertThat(avecLesDeux.getFirst().explication()).contains(" ET ");

            // Valeur basse mais stable : la composante « variation » se tait, donc la conjonction aussi.
            MoteurDeRegles.Historique stable = new MoteurDeRegles.Historique(List.of(
                    mesure(Parametre.SATURATION_OXYGENE, "89", MAINTENANT.minus(Duration.ofDays(1)))));
            assertThat(MoteurDeRegles.evaluer(List.of(conjonction),
                    mesure(Parametre.SATURATION_OXYGENE, "88", MAINTENANT), jeu, stable)).isEmpty();
        }
    }

    @Test
    @DisplayName("est une fonction pure : deux évaluations identiques donnent le même résultat")
    void estUneFonctionPure() {
        RegleAlerte.HorsSeuil regle = new RegleAlerte.HorsSeuil(
                "SPO2-BAS", Parametre.SATURATION_OXYGENE, NiveauAlerte.URGENTE);
        JeuDeSeuils jeu = seuils(Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92)));
        Mesure mesure = mesure(Parametre.SATURATION_OXYGENE, "88", MAINTENANT);

        assertThat(MoteurDeRegles.evaluer(List.of(regle), mesure, jeu, MoteurDeRegles.Historique.vide()))
                .isEqualTo(MoteurDeRegles.evaluer(List.of(regle), mesure, jeu, MoteurDeRegles.Historique.vide()));
    }
}
