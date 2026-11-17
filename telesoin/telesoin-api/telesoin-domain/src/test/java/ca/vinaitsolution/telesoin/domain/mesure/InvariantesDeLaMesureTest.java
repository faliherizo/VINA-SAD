package ca.vinaitsolution.telesoin.domain.mesure;

import ca.vinaitsolution.telesoin.domain.partage.ModeCollecte;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.protocole.Parametre;
import ca.vinaitsolution.telesoin.domain.protocole.Unite;
import java.math.BigDecimal;
import java.time.Duration;
import java.time.Instant;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Ce qu'une mesure et son occurrence refusent d'être.
 *
 * <p>Une mesure sans usager, sans unité ou sans heure de prise n'est pas une donnée dégradée :
 * c'est une donnée qu'aucune règle d'alerte ne saura évaluer, et qui restera au dossier comme une
 * ligne inexplicable. Le refus à la construction est le seul endroit où l'on peut encore agir.
 */
@DisplayName("Invariantes de la mesure")
class InvariantesDeLaMesureTest {

    private static final IdentifiantUsager USAGER = new IdentifiantUsager(UUID.randomUUID());
    private static final IdentifiantEtablissement CIUSSS = new IdentifiantEtablissement("SQ-CN");
    private static final Instant T0 = Instant.parse("2026-08-18T12:00:00Z");

    private static Mesure mesure(IdentifiantUsager usager, IdentifiantEtablissement etablissement,
            Parametre parametre, BigDecimal valeur, Unite unite, Instant priseA, Instant recueA,
            String serie, ModeCollecte mode) {
        return new Mesure(UUID.randomUUID(), usager, etablissement, parametre, valeur, unite,
                priseA, recueA, serie, mode, null);
    }

    @Nested
    @DisplayName("Mesure")
    class UneMesure {

        @Test
        @DisplayName("elle porte toujours son usager et son établissement")
        void exigeSonRattachement() {
            assertThatThrownBy(() -> mesure(null, CIUSSS, Parametre.POIDS, new BigDecimal("72"),
                    Unite.KILOGRAMME, T0, T0, null, ModeCollecte.SAISIE_USAGER))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager");
            assertThatThrownBy(() -> mesure(USAGER, null, Parametre.POIDS, new BigDecimal("72"),
                    Unite.KILOGRAMME, T0, T0, null, ModeCollecte.SAISIE_USAGER))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Mesure(null, USAGER, CIUSSS, Parametre.POIDS,
                    new BigDecimal("72"), Unite.KILOGRAMME, T0, T0, null,
                    ModeCollecte.SAISIE_USAGER, null))
                    .isInstanceOf(NullPointerException.class);
        }

        @Test
        @DisplayName("elle porte un paramètre, une valeur et une unité")
        void exigeSonContenu() {
            assertThatThrownBy(() -> mesure(USAGER, CIUSSS, null, new BigDecimal("72"),
                    Unite.KILOGRAMME, T0, T0, null, ModeCollecte.SAISIE_USAGER))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("paramètre");
            assertThatThrownBy(() -> mesure(USAGER, CIUSSS, Parametre.POIDS, null,
                    Unite.KILOGRAMME, T0, T0, null, ModeCollecte.SAISIE_USAGER))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> mesure(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("72"),
                    null, T0, T0, null, ModeCollecte.SAISIE_USAGER))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("l'unité doit être celle du paramètre : un poids ne se mesure pas en degrés")
        void uniteIncoherente() {
            // Sans ce contrôle, 37 « kilogrammes » de température entrerait au dossier et
            // déclencherait — ou n'annulerait pas — une alerte, sur une valeur qui n'a aucun sens.
            assertThatThrownBy(() -> mesure(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("37"),
                    Unite.DEGRE_CELSIUS, T0, T0, null, ModeCollecte.SAISIE_USAGER))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("canonique");
        }

        @Test
        @DisplayName("elle porte les deux heures : leur écart est une donnée d'évaluation")
        void exigeLesDeuxHeures() {
            assertThatThrownBy(() -> mesure(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("72"),
                    Unite.KILOGRAMME, null, T0, null, ModeCollecte.SAISIE_USAGER))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> mesure(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("72"),
                    Unite.KILOGRAMME, T0, null, null, ModeCollecte.SAISIE_USAGER))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("le mode de collecte est obligatoire, et l'instrumental identifie son appareil")
        void exigeLeModeEtLAppareil() {
            /*
             * Une mesure « automatique » sans numéro de série ne se rattache à aucun appareil du
             * parc : impossible de savoir, plus tard, si l'appareil était en défaut ce jour-là.
             */
            assertThatThrownBy(() -> mesure(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("72"),
                    Unite.KILOGRAMME, T0, T0, null, null))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("mode de collecte");
            assertThatThrownBy(() -> mesure(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("72"),
                    Unite.KILOGRAMME, T0, T0, "  ", ModeCollecte.AUTOMATIQUE))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("appareil");
            assertThatThrownBy(() -> mesure(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("72"),
                    Unite.KILOGRAMME, T0, T0, null, ModeCollecte.AUTOMATIQUE))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("une heure de prise absente n'est jamais plausible")
        void heureDePriseAbsente() {
            assertThat(Mesure.heureDePrisePlausible(null, T0)).isFalse();
            assertThat(Mesure.heureDePrisePlausible(T0, T0)).isTrue();
            assertThat(Mesure.heureDePrisePlausible(T0.plus(Duration.ofHours(2)), T0)).isFalse();
        }
    }

    @Nested
    @DisplayName("Planification d'une mesure")
    class Planification {

        @Test
        @DisplayName("elle porte usager, établissement, paramètre, échéance et tolérance")
        void exigeSesElements() {
            assertThatThrownBy(() -> new PlanificationMesure(null, CIUSSS, Parametre.POIDS, T0,
                    Duration.ofHours(4), 1))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("usager");
            assertThatThrownBy(() -> new PlanificationMesure(USAGER, null, Parametre.POIDS, T0,
                    Duration.ofHours(4), 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlanificationMesure(USAGER, CIUSSS, null, T0,
                    Duration.ofHours(4), 1))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("paramètre");
            assertThatThrownBy(() -> new PlanificationMesure(USAGER, CIUSSS, Parametre.POIDS, null,
                    Duration.ofHours(4), 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlanificationMesure(USAGER, CIUSSS, Parametre.POIDS, T0,
                    null, 1))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlanificationMesure(USAGER, CIUSSS, Parametre.POIDS, T0,
                    Duration.ofHours(-1), 1))
                    .as("une tolérance négative fermerait la fenêtre avant de l'ouvrir")
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }

    @Nested
    @DisplayName("Occurrence attendue")
    class Occurrence {

        private MesureAttendue attendue() {
            return MesureAttendue.planifier(new PlanificationMesure(USAGER, CIUSSS,
                    Parametre.POIDS, T0, Duration.ofHours(4), 1));
        }

        @Test
        @DisplayName("une occurrence déjà résolue ne s'annule plus")
        void annulerUneOccurrenceResolue() {
            /*
             * Annuler après coup effacerait du taux de complétude une mesure réellement transmise,
             * et l'indicateur remis à l'équipe d'évaluation deviendrait plus flatteur que la
             * réalité.
             */
            MesureAttendue occurrence = attendue();
            occurrence.annuler(T0);

            assertThatThrownBy(() -> occurrence.annuler(T0.plusSeconds(60)))
                    .isInstanceOf(RegleMetierViolee.class)
                    .hasMessageContaining("déjà résolue");
        }

        @Test
        @DisplayName("elle ne se rattache pas à la mesure d'un autre usager ni d'un autre paramètre")
        void rattachementRefuse() {
            MesureAttendue occurrence = attendue();
            IdentifiantUsager autre = new IdentifiantUsager(UUID.randomUUID());

            assertThat(occurrence.rapprocher(null, T0)).isFalse();
            assertThat(occurrence.rapprocher(Mesure.saisie(autre, CIUSSS, Parametre.POIDS,
                    new BigDecimal("72"), T0, T0, ModeCollecte.SAISIE_USAGER), T0)).isFalse();
            assertThat(occurrence.rapprocher(Mesure.saisie(USAGER, CIUSSS,
                    Parametre.TEMPERATURE, new BigDecimal("37"), T0, T0,
                    ModeCollecte.SAISIE_USAGER), T0)).isFalse();
            assertThat(occurrence.planification().parametre()).isEqualTo(Parametre.POIDS);
        }

        @Test
        @DisplayName("elle se rattache à la mesure qui lui correspond, et une seule fois")
        void rattachementAccepte() {
            MesureAttendue occurrence = attendue();
            Mesure bonne = Mesure.saisie(USAGER, CIUSSS, Parametre.POIDS, new BigDecimal("72"),
                    T0, T0, ModeCollecte.SAISIE_USAGER);

            assertThat(occurrence.rapprocher(bonne, T0)).isTrue();
            assertThat(occurrence.rapprocher(bonne, T0))
                    .as("une occurrence satisfaite n'accepte pas une deuxième mesure")
                    .isFalse();
        }
    }

    @Nested
    @DisplayName("Statut d'une occurrence")
    class Statut {

        @Test
        @DisplayName("planifiée et non prise restent ouvertes ; les trois autres sont résolues")
        void resolution() {
            assertThat(StatutMesureAttendue.PLANIFIEE.estResolue()).isFalse();
            assertThat(StatutMesureAttendue.NON_PRISE.estResolue()).isFalse();
            assertThat(StatutMesureAttendue.SATISFAITE.estResolue()).isTrue();
            assertThat(StatutMesureAttendue.PRISE_NON_TRANSMISE.estResolue()).isTrue();
            assertThat(StatutMesureAttendue.ANNULEE.estResolue()).isTrue();
        }

        @Test
        @DisplayName("une annulation ne compte pas comme une transmission réussie")
        void completude() {
            /*
             * C'est la distinction qui rend le taux de complétude honnête : une occurrence annulée
             * parce que le suivi s'est terminé n'a pas été transmise, et la compter comme telle
             * gonflerait l'indicateur d'autant.
             */
            assertThat(StatutMesureAttendue.SATISFAITE.compteCommeTransmise()).isTrue();
            assertThat(StatutMesureAttendue.PRISE_NON_TRANSMISE.compteCommeTransmise()).isTrue();
            assertThat(StatutMesureAttendue.ANNULEE.compteCommeTransmise()).isFalse();
            assertThat(StatutMesureAttendue.NON_PRISE.compteCommeTransmise()).isFalse();
            assertThat(StatutMesureAttendue.PLANIFIEE.compteCommeTransmise()).isFalse();
        }
    }
}
