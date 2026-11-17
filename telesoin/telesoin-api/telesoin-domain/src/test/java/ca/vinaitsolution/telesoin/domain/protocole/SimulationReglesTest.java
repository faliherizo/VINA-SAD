package ca.vinaitsolution.telesoin.domain.protocole;

import static org.assertj.core.api.Assertions.assertThat;

import ca.vinaitsolution.telesoin.domain.alerte.NiveauAlerte;
import ca.vinaitsolution.telesoin.domain.mesure.Mesure;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayList;
import java.util.List;
import java.util.Map;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Le banc d'essai d'un jeu de règles avant publication.
 *
 * <p>Un pilote clinique s'en sert pour répondre à une seule question : « si je publie ces règles,
 * combien d'alertes vont tomber, et sur combien d'usagers ? » Un décompte faux vaut moins que pas
 * de simulation du tout — il donnerait confiance dans un paramétrage qui va noyer les
 * intervenantes.
 */
@DisplayName("Simulation d'un jeu de règles")
class SimulationReglesTest {

    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-01T09:00:00Z");

    private static SimulationRegles.HistoriqueUsager historique(IdentifiantUsager usager,
            List<Integer> saturations) {
        List<Mesure> mesures = new ArrayList<>();
        Instant quand = T0;
        for (int valeur : saturations) {
            mesures.add(Mesure.automatique(usager, CIUSSS, Parametre.SATURATION_OXYGENE,
                    new BigDecimal(valeur), quand, quand, "OX-1"));
            quand = quand.plus(Duration.ofHours(24));
        }
        return new SimulationRegles.HistoriqueUsager(usager, mesures,
                JeuDeSeuils.initial(usager, T0, "p.tremblay",
                        Map.of(Parametre.SATURATION_OXYGENE, Seuil.auMoins(92))));
    }

    private static final RegleAlerte SPO2_BAS =
            new RegleAlerte.HorsSeuil("SPO2-BAS", Parametre.SATURATION_OXYGENE,
                    NiveauAlerte.URGENTE);

    @Test
    @DisplayName("elle compte toutes les mesures examinées, y compris celles qui ne déclenchent rien")
    void compteLesMesuresExaminees() {
        SimulationRegles.Resultat resultat = SimulationRegles.simuler(List.of(SPO2_BAS),
                List.of(historique(usager(), List.of(97, 96, 88, 95))));

        assertThat(resultat.mesuresExaminees())
                .as("le dénominateur est le volume observé, pas le nombre d'alertes")
                .isEqualTo(4);
        assertThat(resultat.declenchements()).isEqualTo(1);
    }

    @Test
    @DisplayName("un usager n'est compté qu'une fois, quel que soit son nombre d'alertes")
    void compteChaqueUsagerUneSeuleFois() {
        /*
         * C'est la distinction qui compte pour le pilote : cent alertes sur deux usagers appellent
         * un ajustement de seuils, cent alertes sur cinquante usagers appellent une réserve de
         * personnel.
         */
        SimulationRegles.Resultat resultat = SimulationRegles.simuler(List.of(SPO2_BAS), List.of(
                historique(usager(), List.of(88, 87, 86)),
                historique(usager(), List.of(97, 96)),
                historique(usager(), List.of(85))));

        assertThat(resultat.declenchements()).isEqualTo(4);
        assertThat(resultat.usagersConcernes()).isEqualTo(2);
        assertThat(resultat.mesuresExaminees()).isEqualTo(6);
    }

    @Test
    @DisplayName("elle ventile les déclenchements par niveau et par règle")
    void ventileParNiveauEtParRegle() {
        SimulationRegles.Resultat resultat = SimulationRegles.simuler(List.of(SPO2_BAS),
                List.of(historique(usager(), List.of(88, 87))));

        assertThat(resultat.parNiveau()).containsExactly(Map.entry(NiveauAlerte.URGENTE, 2));
        assertThat(resultat.parRegle()).containsExactly(Map.entry("SPO2-BAS", 2));
    }

    @Test
    @DisplayName("l'échantillon s'arrête à vingt déclenchements")
    void echantillonPlafonne() {
        /*
         * L'échantillon sert à illustrer, pas à tout restituer : sans plafond, un jeu de règles
         * trop large renverrait des dizaines de milliers de lignes à l'écran.
         */
        List<Integer> vingtCinqBasses = new ArrayList<>();
        for (int i = 0; i < 25; i++) {
            vingtCinqBasses.add(85);
        }

        SimulationRegles.Resultat resultat = SimulationRegles.simuler(List.of(SPO2_BAS),
                List.of(historique(usager(), vingtCinqBasses)));

        assertThat(resultat.declenchements())
                .as("le décompte reste complet même quand l'échantillon est tronqué")
                .isEqualTo(25);
        assertThat(resultat.echantillon()).hasSize(20);
        assertThat(resultat.echantillon().getFirst().codeRegle()).isEqualTo("SPO2-BAS");
        assertThat(resultat.echantillon().getFirst().niveau()).isEqualTo(NiveauAlerte.URGENTE);
    }

    @Test
    @DisplayName("sans historique, tout est à zéro plutôt qu'en erreur")
    void sansHistorique() {
        SimulationRegles.Resultat resultat =
                SimulationRegles.simuler(List.of(SPO2_BAS), List.of());

        assertThat(resultat.mesuresExaminees()).isZero();
        assertThat(resultat.declenchements()).isZero();
        assertThat(resultat.usagersConcernes()).isZero();
        assertThat(resultat.echantillon()).isEmpty();
        assertThat(resultat.parNiveau()).isEmpty();
        assertThat(resultat.parRegle()).isEmpty();
    }

    @Test
    @DisplayName("un jeu de règles qui ne déclenche rien ne concerne aucun usager")
    void aucunDeclenchement() {
        SimulationRegles.Resultat resultat = SimulationRegles.simuler(List.of(SPO2_BAS),
                List.of(historique(usager(), List.of(97, 98))));

        assertThat(resultat.mesuresExaminees()).isEqualTo(2);
        assertThat(resultat.declenchements()).isZero();
        assertThat(resultat.usagersConcernes()).isZero();
    }

    private static IdentifiantUsager usager() {
        return new IdentifiantUsager(UUID.randomUUID());
    }
}
