package ca.vinaitsolution.telesoin.domain.communication;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalTime;
import java.time.ZoneId;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/**
 * Quand un rappel peut être présenté.
 *
 * <p>Le défaut que ce réglage corrige était une constante de douze heures enfouie dans le code : un
 * usager dont la mesure était attendue à sept heures voyait donc son rappel dès dix-neuf heures la
 * veille — et, s'il ouvrait l'application la nuit, à trois heures du matin. Pour une personne âgée,
 * c'est le meilleur moyen de désinstaller l'application.
 *
 * <p>Le fuseau porte la même charge : sans lui, « rien avant huit heures » se lit en temps
 * universel, ce qui veut dire trois heures du matin, heure de l'Est. Le réglage produirait
 * exactement le défaut qu'il existe pour empêcher.
 */
@DisplayName("Réglage des rappels")
class ReglageDesRappelsTest {

    private static final IdentifiantEtablissement CAPITALE =
            IdentifiantEtablissement.capitaleNationale();
    private static final ZoneId EST = ZoneId.of("America/Toronto");

    /** 15 h 00 heure de l'Est, en novembre — donc 20 h 00 en temps universel. */
    private static final Instant QUINZE_HEURES = Instant.parse("2027-11-15T20:00:00Z");

    /** 3 h 00 heure de l'Est — le cœur de la nuit. */
    private static final Instant TROIS_HEURES = Instant.parse("2027-11-15T08:00:00Z");

    private static ReglageDesRappels reglage() {
        return ReglageDesRappels.parDefaut(CAPITALE, EST);
    }

    @Nested
    @DisplayName("Ce qu'un réglage refuse d'être")
    class Invariantes {

        @Test
        @DisplayName("il porte son établissement, ses heures et son fuseau")
        void exigeSesElements() {
            assertThatThrownBy(() -> new ReglageDesRappels(null, LocalTime.of(8, 0),
                    LocalTime.of(20, 0), Duration.ofHours(4), Duration.ofHours(6), EST))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("établissement");
            assertThatThrownBy(() -> new ReglageDesRappels(CAPITALE, null,
                    LocalTime.of(20, 0), Duration.ofHours(4), Duration.ofHours(6), EST))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0), null,
                    Duration.ofHours(4), Duration.ofHours(6), EST))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0),
                    LocalTime.of(20, 0), Duration.ofHours(4), Duration.ofHours(6), null))
                    .as("sans fuseau, « avant 8 h » se lirait en temps universel")
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("trois heures");
        }

        @Test
        @DisplayName("la journée commence avant de finir")
        void journeeOrientee() {
            // Une journée qui finit avant de commencer n'ouvre aucune plage : aucun rappel ne
            // partirait jamais, et rien à l'écran ne le dirait.
            assertThatThrownBy(() -> new ReglageDesRappels(CAPITALE, LocalTime.of(20, 0),
                    LocalTime.of(8, 0), Duration.ofHours(4), Duration.ofHours(6), EST))
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("aucune plage");
            assertThatThrownBy(() -> new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0),
                    LocalTime.of(8, 0), Duration.ofHours(4), Duration.ofHours(6), EST))
                    .isInstanceOf(RegleMetierViolee.class);
        }

        @Test
        @DisplayName("l'avance est positive et n'excède pas vingt-quatre heures")
        void avanceBornee() {
            for (Duration avance : new Duration[] {null, Duration.ZERO, Duration.ofHours(-1)}) {
                assertThatThrownBy(() -> new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0),
                        LocalTime.of(20, 0), avance, Duration.ofHours(6), EST))
                        .as("avance %s", avance).isInstanceOf(RegleMetierViolee.class);
            }
            assertThatThrownBy(() -> new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0),
                    LocalTime.of(20, 0), Duration.ofHours(25), Duration.ofHours(6), EST))
                    .as("annoncé la veille, le rappel est oublié avant l'échéance")
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("oublié");
        }

        @Test
        @DisplayName("la grâce est positive et n'excède pas vingt-quatre heures")
        void graceBornee() {
            for (Duration grace : new Duration[] {null, Duration.ZERO, Duration.ofHours(-1)}) {
                assertThatThrownBy(() -> new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0),
                        LocalTime.of(20, 0), Duration.ofHours(4), grace, EST))
                        .as("grâce %s", grace).isInstanceOf(RegleMetierViolee.class);
            }
            assertThatThrownBy(() -> new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0),
                    LocalTime.of(20, 0), Duration.ofHours(4), Duration.ofHours(25), EST))
                    .as("au-delà, ce n'est plus un rappel mais un reproche")
                    .isInstanceOf(RegleMetierViolee.class).hasMessageContaining("reproche");
        }

        @Test
        @DisplayName("le défaut décrit une journée de service ordinaire, en heure de l'Est")
        void valeursParDefaut() {
            ReglageDesRappels defaut = reglage();

            assertThat(defaut.debutDeLaJournee()).isEqualTo(LocalTime.of(8, 0));
            assertThat(defaut.finDeLaJournee()).isEqualTo(LocalTime.of(20, 0));
            assertThat(defaut.avance()).isEqualTo(Duration.ofHours(4));
            assertThat(defaut.grace()).isEqualTo(Duration.ofHours(6));
            assertThat(defaut.fuseau()).isEqualTo(EST);
            assertThat(defaut.etablissement()).isEqualTo(CAPITALE);
        }
    }

    @Nested
    @DisplayName("Ce qu'il autorise")
    class Autorisation {

        @Test
        @DisplayName("rien n'est présenté avant le délai d'avance")
        void tropTot() {
            Instant echeance = QUINZE_HEURES.plus(Duration.ofHours(3));

            assertThat(reglage().autorise(echeance, QUINZE_HEURES))
                    .as("trois heures avant, avec quatre heures d'avance : c'est dans la fenêtre")
                    .isTrue();
            assertThat(reglage().autorise(QUINZE_HEURES.plus(Duration.ofHours(5)), QUINZE_HEURES))
                    .as("cinq heures avant : trop tôt, il serait oublié")
                    .isFalse();
        }

        @Test
        @DisplayName("rien n'est présenté passé le délai de grâce")
        void tropTard() {
            assertThat(reglage().autorise(QUINZE_HEURES.minus(Duration.ofHours(5)), QUINZE_HEURES))
                    .isTrue();
            assertThat(reglage().autorise(QUINZE_HEURES.minus(Duration.ofHours(7)), QUINZE_HEURES))
                    .as("sept heures après l'échéance, le rappel est devenu un reproche")
                    .isFalse();
        }

        @Test
        @DisplayName("rien n'est présenté la nuit, même si l'échéance le permettrait")
        void heuresDeSilence() {
            /*
             * C'est le défaut que ce réglage existe pour corriger : une mesure attendue au petit
             * matin rendait le rappel « pertinent » en pleine nuit, et l'application réveillait
             * l'usager qu'elle est censée soutenir.
             */
            Instant echeanceDuMatin = TROIS_HEURES.plus(Duration.ofHours(2));

            assertThat(reglage().autorise(echeanceDuMatin, TROIS_HEURES))
                    .as("l'échéance est proche, mais il est trois heures du matin")
                    .isFalse();
            assertThat(reglage().estDansLaJournee(TROIS_HEURES)).isFalse();
            assertThat(reglage().estDansLaJournee(QUINZE_HEURES)).isTrue();
        }

        @Test
        @DisplayName("les bornes de la journée sont inclusives")
        void bornesInclusives() {
            // 8 h 00 pile est une heure ouvrable : exclure la borne ferait taire le premier rappel
            // de la journée, celui de la mesure du matin.
            ReglageDesRappels large = reglage().avecDelais(Duration.ofHours(12),
                    Duration.ofHours(12));
            Instant huitHeures = Instant.parse("2027-11-15T13:00:00Z");
            Instant vingtHeures = Instant.parse("2027-11-16T01:00:00Z");

            assertThat(large.estDansLaJournee(huitHeures)).isTrue();
            assertThat(large.estDansLaJournee(huitHeures.minusSeconds(60))).isFalse();
            assertThat(large.estDansLaJournee(vingtHeures)).isTrue();
            assertThat(large.estDansLaJournee(vingtHeures.plusSeconds(60))).isFalse();
        }

        @Test
        @DisplayName("une échéance ou un instant absents n'autorisent rien")
        void argumentsAbsents() {
            assertThat(reglage().autorise(null, QUINZE_HEURES)).isFalse();
            assertThat(reglage().autorise(QUINZE_HEURES, null)).isFalse();
        }

        @Test
        @DisplayName("le fuseau décide : la même heure universelle tombe ou non dans la journée")
        void leFuseauDecide() {
            /*
             * Trois heures du matin à Montréal, huit heures à Paris. Un réglage sans fuseau
             * appliquerait l'horaire d'un continent aux usagers de l'autre.
             */
            ReglageDesRappels aParis = new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0),
                    LocalTime.of(20, 0), Duration.ofHours(4), Duration.ofHours(6),
                    ZoneId.of("Europe/Paris"));

            assertThat(reglage().estDansLaJournee(TROIS_HEURES)).isFalse();
            assertThat(aParis.estDansLaJournee(TROIS_HEURES)).isTrue();
        }
    }

    @Nested
    @DisplayName("Le défaut, au fuseau de l'établissement (DYN-05)")
    class DefautAuFuseauDeLEtablissement {

        private static final ZoneId VANCOUVER = ZoneId.of("America/Vancouver");

        /** 5 h 30 à Vancouver, 8 h 30 à Toronto : la limite que l'ancien défaut franchissait. */
        private static final Instant AUBE_A_VANCOUVER = Instant.parse("2027-11-15T13:30:00Z");

        @Test
        @DisplayName("à 5 h 30 à Vancouver, le défaut ne dérange personne, même s'il est 8 h 30 à Toronto")
        void leDefautSuitLeFuseauDeLEtablissement() {
            /*
             * L'ancien défaut fixait America/Toronto pour tous : à 5 h 30 heure du Pacifique, il en
             * était 8 h 30 à l'Est, et le rappel partait avant l'aube.
             */
            ReglageDesRappels defaut = ReglageDesRappels.parDefaut(CAPITALE, VANCOUVER);

            assertThat(defaut.fuseau()).isEqualTo(VANCOUVER);
            assertThat(defaut.fuseauImpose()).isFalse();
            assertThat(defaut.estDansLaJournee(AUBE_A_VANCOUVER)).isFalse();
            assertThat(defaut.estDansLaJournee(AUBE_A_VANCOUVER.plus(Duration.ofHours(3)))).isTrue();
        }

        @Test
        @DisplayName("un fuseau nommé explicitement est imposé aux rappels")
        void unFuseauNommeEstImpose() {
            ReglageDesRappels impose = new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0),
                    LocalTime.of(20, 0), Duration.ofHours(4), Duration.ofHours(6), EST);

            assertThat(impose.fuseauImpose()).isTrue();
            assertThat(impose.estDansLaJournee(AUBE_A_VANCOUVER)).isTrue();
        }
    }

    @Nested
    @DisplayName("Ajustements")
    class Ajustements {

        @Test
        @DisplayName("changer l'horaire ou les délais conserve le reste")
        void ajusterSansToutRefaire() {
            ReglageDesRappels ajuste = reglage()
                    .avecHoraire(LocalTime.of(9, 0), LocalTime.of(17, 0))
                    .avecDelais(Duration.ofHours(2), Duration.ofHours(3));

            assertThat(ajuste.debutDeLaJournee()).isEqualTo(LocalTime.of(9, 0));
            assertThat(ajuste.finDeLaJournee()).isEqualTo(LocalTime.of(17, 0));
            assertThat(ajuste.avance()).isEqualTo(Duration.ofHours(2));
            assertThat(ajuste.grace()).isEqualTo(Duration.ofHours(3));
            assertThat(ajuste.fuseau()).isEqualTo(EST);
            assertThat(ajuste.fuseauImpose()).isFalse();
            assertThat(ajuste.etablissement()).isEqualTo(CAPITALE);
        }

        @Test
        @DisplayName("un fuseau imposé le reste après un ajustement")
        void leFuseauImposeSurvitAuxAjustements() {
            ReglageDesRappels impose = new ReglageDesRappels(CAPITALE, LocalTime.of(8, 0),
                    LocalTime.of(20, 0), Duration.ofHours(4), Duration.ofHours(6), EST)
                    .avecHoraire(LocalTime.of(9, 0), LocalTime.of(17, 0))
                    .avecDelais(Duration.ofHours(2), Duration.ofHours(3));

            assertThat(impose.fuseauImpose()).isTrue();
        }

        @Test
        @DisplayName("un ajustement incohérent est refusé au même titre qu'une création")
        void ajustementIncoherent() {
            assertThatThrownBy(() -> reglage().avecHoraire(LocalTime.of(20, 0), LocalTime.of(8, 0)))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> reglage().avecDelais(Duration.ZERO, Duration.ofHours(6)))
                    .isInstanceOf(RegleMetierViolee.class);
        }
    }
}
