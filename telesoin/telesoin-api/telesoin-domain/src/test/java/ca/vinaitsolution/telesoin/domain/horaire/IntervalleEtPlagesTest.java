package ca.vinaitsolution.telesoin.domain.horaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 5.1 — périodes, plages, pauses et quarts : la mécanique des heures, fuseau et minuit compris. */
@DisplayName("Périodes, plages et quarts (critère 5.1)")
class IntervalleEtPlagesTest {

    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final Instant T0 = Instant.parse("2026-11-23T13:00:00Z");

    private static Intervalle de(int debut, int fin) {
        return new Intervalle(T0.plusSeconds(debut * 3600L), T0.plusSeconds(fin * 3600L));
    }

    private static LocalTime h(String heure) {
        return LocalTime.parse(heure);
    }

    @Nested
    @DisplayName("Intervalle")
    class Intervalles {

        @Test
        @DisplayName("une période a un début, une fin, et finit après son début")
        void validation() {
            assertThatThrownBy(() -> new Intervalle(null, T0)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervalle(T0, null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Intervalle(T0, T0)).hasMessageContaining("finit après son début");
            assertThat(Intervalle.siNonVide(T0, T0)).isEmpty();
            assertThat(Intervalle.siNonVide(T0, T0.plusSeconds(1))).isPresent();
            assertThat(de(0, 2).duree()).isEqualTo(Duration.ofHours(2));
        }

        @Test
        @DisplayName("chevauchement, inclusion, intersection : fin exclue")
        void relations() {
            assertThat(de(0, 2).chevauche(de(1, 3))).isTrue();
            assertThat(de(0, 2).chevauche(de(2, 3))).as("se touchent sans se chevaucher").isFalse();
            assertThat(de(2, 3).chevauche(de(0, 2))).isFalse();
            assertThat(de(0, 4).contient(de(1, 2))).isTrue();
            assertThat(de(1, 4).contient(de(0, 2))).isFalse();
            assertThat(de(0, 2).contient(de(1, 3))).isFalse();
            assertThat(de(0, 2).inter(de(1, 3))).contains(de(1, 2));
            assertThat(de(1, 3).inter(de(0, 2))).contains(de(1, 2));
            assertThat(de(0, 1).inter(de(2, 3))).isEmpty();
        }

        @Test
        @DisplayName("retirer une période en laisse rien, une part ou deux")
        void moins() {
            assertThat(de(0, 2).moins(de(3, 4))).containsExactly(de(0, 2));
            assertThat(de(0, 4).moins(de(1, 2))).containsExactly(de(0, 1), de(2, 4));
            assertThat(de(0, 4).moins(de(0, 2))).containsExactly(de(2, 4));
            assertThat(de(1, 2).moins(de(0, 4))).isEmpty();
        }

        @Test
        @DisplayName("fusionner réunit ce qui se chevauche ou se touche, dans l'ordre")
        void fusionner() {
            assertThat(Intervalle.fusionner(List.of(de(5, 6), de(0, 2), de(1, 3), de(3, 4), de(0, 1))))
                    .containsExactly(de(0, 4), de(5, 6));
            assertThat(Intervalle.soustraire(List.of(de(0, 4), de(6, 8)), List.of(de(1, 2), de(7, 9))))
                    .containsExactly(de(0, 1), de(2, 4), de(6, 7));
            assertThat(Intervalle.total(List.of(de(0, 1), de(2, 4)))).isEqualTo(Duration.ofHours(3));
        }
    }

    @Nested
    @DisplayName("Pause, plage et quart")
    class Plages {

        @Test
        @DisplayName("une pause et une plage ont deux heures distinctes")
        void validation() {
            assertThatThrownBy(() -> new Pause(null, h("12:00"))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Pause(h("12:00"), null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Pause(h("12:00"), h("12:00"))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlageDuJour(null, h("12:00"))).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlageDuJour(h("12:00"), null)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new PlageDuJour(h("08:00"), h("08:00")))
                    .hasMessageContaining("un quart de 24 heures se saisit en deux");
            assertThat(new PlageDuJour(h("08:00"), h("16:00"), null).pauses()).isEmpty();
        }

        @Test
        @DisplayName("une pause tient strictement à l'intérieur, sans en chevaucher une autre")
        void pauses() {
            assertThatThrownBy(() -> new PlageDuJour(h("08:00"), h("16:00"), List.of(new Pause(h("15:00"), h("17:00")))))
                    .hasMessageContaining("ne tient pas à l'intérieur");
            assertThatThrownBy(() -> new PlageDuJour(h("08:00"), h("16:00"), List.of(new Pause(h("16:30"), h("17:00")))))
                    .hasMessageContaining("ne tient pas");
            assertThatThrownBy(() -> new PlageDuJour(h("08:00"), h("16:00"), List.of(new Pause(h("08:00"), h("09:00")))))
                    .as("collée au début : c'est une plage plus courte").hasMessageContaining("ne tient pas");
            assertThatThrownBy(() -> new PlageDuJour(h("08:00"), h("16:00"), List.of(new Pause(h("12:00"), h("11:00")))))
                    .hasMessageContaining("ne tient pas");
            assertThatThrownBy(() -> new PlageDuJour(h("08:00"), h("16:00"),
                    List.of(new Pause(h("12:00"), h("13:00")), new Pause(h("12:30"), h("14:00")))))
                    .hasMessageContaining("se chevauchent");
            PlageDuJour triee = new PlageDuJour(h("08:00"), h("16:00"),
                    List.of(new Pause(h("14:00"), h("14:15")), new Pause(h("12:00"), h("12:30"))));
            assertThat(triee.pauses()).extracting(Pause::debut).containsExactly(h("12:00"), h("14:00"));
        }

        @Test
        @DisplayName("une journée de 8 h avec une pause de 30 min laisse deux périodes de travail")
        void travailDeJour() {
            PlageDuJour plage = new PlageDuJour(h("08:00"), h("16:00"), List.of(new Pause(h("12:00"), h("12:30"))));
            List<Intervalle> travail = plage.travailLe(LocalDate.of(2026, 11, 23), TORONTO);

            assertThat(plage.chevaucheMinuit()).isFalse();
            assertThat(plage.dureeEnSecondes()).isEqualTo(8 * 3600);
            assertThat(travail).containsExactly(
                    new Intervalle(Instant.parse("2026-11-23T13:00:00Z"), Instant.parse("2026-11-23T17:00:00Z")),
                    new Intervalle(Instant.parse("2026-11-23T17:30:00Z"), Instant.parse("2026-11-23T21:00:00Z")));
        }

        @Test
        @DisplayName("un quart de nuit chevauche minuit, sa pause aussi")
        void quartDeNuit() {
            PlageDuJour nuit = new PlageDuJour(h("22:00"), h("06:00"), List.of(new Pause(h("23:45"), h("00:15"))));

            assertThat(nuit.chevaucheMinuit()).isTrue();
            assertThat(new PlageDuJour(h("16:00"), h("00:00")).chevaucheMinuit()).as("fin à minuit : le lendemain")
                    .isTrue();
            assertThat(Intervalle.total(nuit.travailLe(LocalDate.of(2026, 11, 23), TORONTO)))
                    .isEqualTo(Duration.ofMinutes(7 * 60 + 30));
            assertThat(nuit.travailLe(LocalDate.of(2026, 11, 23), TORONTO).getLast().fin())
                    .isEqualTo(Instant.parse("2026-11-24T11:00:00Z"));
        }

        @Test
        @DisplayName("changement d'heure : la nuit de l'automne dure 9 h, celle du printemps 7 h")
        void changementDHeure() {
            PlageDuJour nuit = new PlageDuJour(h("22:00"), h("06:00"));

            assertThat(Intervalle.total(nuit.travailLe(LocalDate.of(2026, 10, 31), TORONTO)))
                    .as("retour à l'heure normale le 1er novembre 2026").isEqualTo(Duration.ofHours(9));
            assertThat(Intervalle.total(nuit.travailLe(LocalDate.of(2026, 3, 7), TORONTO)))
                    .as("passage à l'heure avancée le 8 mars 2026").isEqualTo(Duration.ofHours(7));
            assertThat(new PlageDuJour(h("02:30"), h("03:00")).travailLe(LocalDate.of(2026, 3, 8), TORONTO))
                    .as("2 h 30 n'existe pas : reportée à 3 h 30, la plage ne finit plus après son début").isEmpty();
        }

        @Test
        @DisplayName("un quart nomme son jour et sa plage; son jour s'écrit en français")
        void quart() {
            PlageDuJour plage = new PlageDuJour(h("08:00"), h("16:00"));
            assertThatThrownBy(() -> new Quart(null, plage)).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Quart(DayOfWeek.MONDAY, null)).isInstanceOf(RegleMetierViolee.class);
            Quart dimanche = new Quart(DayOfWeek.SUNDAY, new PlageDuJour(h("22:00"), h("06:00")));
            assertThat(dimanche.libelleDuJour()).isEqualTo("dimanche");
            assertThat(dimanche.finDansLaSemaine()).as("déborde sur la semaine suivante")
                    .isEqualTo(7 * 24 * 3600 + 6 * 3600);
        }
    }
}
