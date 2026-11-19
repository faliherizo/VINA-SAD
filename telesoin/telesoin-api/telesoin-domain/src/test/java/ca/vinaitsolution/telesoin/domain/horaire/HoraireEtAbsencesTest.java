package ca.vinaitsolution.telesoin.domain.horaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.Arrays;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Nested;
import org.junit.jupiter.api.Test;

/** Critère 5.1 — horaire type daté sans rétroactivité, exceptions ponctuelles, absences annulables. */
@DisplayName("Horaire type, exceptions et absences (critère 5.1)")
class HoraireEtAbsencesTest {

    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-11-23T15:00:00Z");
    private static final LocalDate AUJOURD_HUI = LocalDate.of(2026, 11, 23);
    private static final HoraireType.Acte ACTE = new HoraireType.Acte("pilote", MAINTENANT, AUJOURD_HUI);
    private static final UUID ID = UUID.randomUUID();

    private static Quart quart(DayOfWeek jour, String debut, String fin) {
        return new Quart(jour, new PlageDuJour(LocalTime.parse(debut), LocalTime.parse(fin)));
    }

    private static HoraireType version(int numero, LocalDate effet, Quart... quarts) {
        return new HoraireType(UUID.randomUUID(), ICI, "inf.a", numero, effet, Arrays.asList(quarts), List.of(),
                "pilote", MAINTENANT);
    }

    @Nested
    @DisplayName("Horaire type")
    class Horaires {

        @Test
        @DisplayName("chaque élément obligatoire est exigé, avec un message qui dit quoi corriger")
        void validation() {
            LocalDate effet = AUJOURD_HUI;
            assertThatThrownBy(() -> new HoraireType(null, ICI, "a", 1, effet, List.of(), List.of(), "p", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new HoraireType(ID, null, "a", 1, effet, List.of(), List.of(), "p", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new HoraireType(ID, ICI, "a", 1, effet, List.of(), List.of(), null, MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new HoraireType(ID, ICI, "a", 1, effet, List.of(), List.of(), " ", MAINTENANT))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new HoraireType(ID, ICI, "a", 1, effet, List.of(), List.of(), "p", null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new HoraireType(ID, ICI, null, 1, effet, List.of(), List.of(), "p", MAINTENANT))
                    .hasMessageContaining("nomme son intervenant");
            assertThatThrownBy(() -> new HoraireType(ID, ICI, " ", 1, effet, List.of(), List.of(), "p", MAINTENANT))
                    .hasMessageContaining("nomme son intervenant");
            assertThatThrownBy(() -> new HoraireType(ID, ICI, "a", 0, effet, List.of(), List.of(), "p", MAINTENANT))
                    .hasMessageContaining("à partir de 1");
            assertThatThrownBy(() -> new HoraireType(ID, ICI, "a", 1, null, List.of(), List.of(), "p", MAINTENANT))
                    .hasMessageContaining("date d'effet");
        }

        @Test
        @DisplayName("les secteurs sont des codes de territoire normalisés; sans quart ni secteur, l'horaire est vide")
        void normalisation() {
            HoraireType vide = new HoraireType(ID, ICI, " inf.a ", 1, AUJOURD_HUI, null, null, "p", MAINTENANT);
            assertThat(vide.intervenant()).isEqualTo("inf.a");
            assertThat(vide.quarts()).isEmpty();
            assertThat(vide.secteurs()).isEmpty();
            HoraireType secteurs = new HoraireType(ID, ICI, "a", 1, AUJOURD_HUI, List.of(),
                    Arrays.asList("haute-gaspesie", null, " ", "ROCHER-PERCE", " Haute-Gaspesie "), "p", MAINTENANT);
            assertThat(secteurs.secteurs()).containsExactly("HAUTE-GASPESIE", "ROCHER-PERCE");
        }

        @Test
        @DisplayName("deux quarts ne se chevauchent pas, y compris le quart de dimanche soir sur le lundi")
        void quartsDisjoints() {
            assertThatThrownBy(() -> version(1, AUJOURD_HUI, quart(DayOfWeek.MONDAY, "08:00", "16:00"),
                    quart(DayOfWeek.MONDAY, "15:00", "20:00"))).hasMessageContaining("lundi à 08:00");
            assertThatThrownBy(() -> version(1, AUJOURD_HUI, quart(DayOfWeek.MONDAY, "05:00", "09:00"),
                    quart(DayOfWeek.SUNDAY, "22:00", "06:00"))).hasMessageContaining("se chevauchent");
            HoraireType semaine = version(1, AUJOURD_HUI, quart(DayOfWeek.SUNDAY, "22:00", "06:00"),
                    quart(DayOfWeek.MONDAY, "06:00", "14:00"), quart(DayOfWeek.MONDAY, "16:00", "20:00"));
            assertThat(semaine.quarts()).extracting(Quart::jour).as("rangés dans la semaine")
                    .containsExactly(DayOfWeek.MONDAY, DayOfWeek.MONDAY, DayOfWeek.SUNDAY);
            assertThat(semaine.quartsDu(DayOfWeek.MONDAY)).hasSize(2);
            assertThat(semaine.quartsDu(DayOfWeek.TUESDAY)).isEmpty();
        }

        @Test
        @DisplayName("une nouvelle version s'applique aujourd'hui ou plus tard, jamais avant")
        void sansRetroactivite() {
            assertThatThrownBy(() -> HoraireType.etablir(ID, ICI, "a", 1, AUJOURD_HUI.minusDays(1), List.of(), List.of(),
                    ACTE)).hasMessageContaining("rétroactivement");
            assertThatThrownBy(() -> HoraireType.etablir(ID, ICI, "a", 1, null, List.of(), List.of(), ACTE))
                    .hasMessageContaining("date d'effet");
            HoraireType aujourdhui = HoraireType.etablir(ID, ICI, "a", 1, AUJOURD_HUI, List.of(), List.of(), ACTE);
            assertThat(aujourdhui.auteur()).isEqualTo("pilote");
            assertThat(aujourdhui.consigneA()).isEqualTo(MAINTENANT);
        }

        @Test
        @DisplayName("la version en vigueur : dernière date d'effet atteinte, puis le plus grand numéro")
        void enVigueur() {
            HoraireType premiere = version(1, LocalDate.of(2026, 1, 5));
            HoraireType seconde = version(2, LocalDate.of(2026, 12, 1));
            HoraireType correction = version(3, LocalDate.of(2026, 12, 1));
            List<HoraireType> versions = List.of(premiere, seconde, correction);

            assertThat(HoraireType.enVigueurLe(versions, LocalDate.of(2026, 1, 4))).isEmpty();
            assertThat(HoraireType.enVigueurLe(versions, LocalDate.of(2026, 11, 30))).contains(premiere);
            assertThat(HoraireType.enVigueurLe(versions, LocalDate.of(2026, 12, 1))).contains(correction);
        }
    }

    @Nested
    @DisplayName("Exception d'horaire")
    class Exceptions {

        private ExceptionDHoraire exception(List<PlageDuJour> plages) {
            return new ExceptionDHoraire(ID, ICI, " inf.a ", AUJOURD_HUI, plages, " Échange de quart ", "pilote",
                    MAINTENANT, null);
        }

        @Test
        @DisplayName("chaque élément obligatoire est exigé; le motif aussi")
        void validation() {
            assertThatThrownBy(() -> new ExceptionDHoraire(null, ICI, "a", AUJOURD_HUI, null, "m", "p", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, null, "a", AUJOURD_HUI, null, "m", "p", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, ICI, "a", AUJOURD_HUI, null, "m", null, MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, ICI, "a", AUJOURD_HUI, null, "m", " ", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, ICI, "a", AUJOURD_HUI, null, "m", "p", null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, ICI, null, AUJOURD_HUI, null, "m", "p", MAINTENANT, null))
                    .hasMessageContaining("intervenant");
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, ICI, " ", AUJOURD_HUI, null, "m", "p", MAINTENANT, null))
                    .hasMessageContaining("intervenant");
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, ICI, "a", null, null, "m", "p", MAINTENANT, null))
                    .hasMessageContaining("vise un jour");
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, ICI, "a", AUJOURD_HUI, null, null, "p", MAINTENANT, null))
                    .hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, ICI, "a", AUJOURD_HUI, null, " ", "p", MAINTENANT, null))
                    .hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> new ExceptionDHoraire(ID, ICI, "a", AUJOURD_HUI, null, "x".repeat(513), "p",
                    MAINTENANT, null)).hasMessageContaining("512");
        }

        @Test
        @DisplayName("sans plage, le jour n'est pas travaillé; deux plages ne se chevauchent pas")
        void plages() {
            assertThat(exception(null).plages()).isEmpty();
            assertThat(exception(null).motif()).isEqualTo("Échange de quart");
            assertThat(exception(null).intervenant()).isEqualTo("inf.a");
            assertThatThrownBy(() -> exception(List.of(new PlageDuJour(LocalTime.of(13, 0), LocalTime.of(17, 0)),
                    new PlageDuJour(LocalTime.of(8, 0), LocalTime.of(14, 0))))).hasMessageContaining("se chevauchent");
            assertThat(exception(List.of(new PlageDuJour(LocalTime.of(13, 0), LocalTime.of(17, 0)),
                    new PlageDuJour(LocalTime.of(8, 0), LocalTime.of(12, 0)))).plages())
                    .extracting(PlageDuJour::debut).containsExactly(LocalTime.of(8, 0), LocalTime.of(13, 0));
        }

        @Test
        @DisplayName("une exception ne vise pas un jour passé, et s'annule une seule fois, avec un motif")
        void prevoirEtAnnuler() {
            assertThatThrownBy(() -> ExceptionDHoraire.prevoir(ID, ICI, "a", AUJOURD_HUI.minusDays(1), List.of(), "m", ACTE))
                    .hasMessageContaining("jour passé");
            assertThatThrownBy(() -> ExceptionDHoraire.prevoir(ID, ICI, "a", null, List.of(), "m", ACTE))
                    .hasMessageContaining("vise un jour");
            ExceptionDHoraire prevue = ExceptionDHoraire.prevoir(ID, ICI, "a", AUJOURD_HUI, List.of(), "Formation", ACTE);
            assertThat(prevue.estActive()).isTrue();
            assertThat(prevue.annulationEventuelle()).isEmpty();

            ExceptionDHoraire annulee = prevue.annuler(new Annulation("pilote", MAINTENANT, "Formation reportée"));
            assertThat(annulee.estActive()).isFalse();
            assertThat(annulee.annulationEventuelle()).map(Annulation::motif).contains("Formation reportée");
            assertThatThrownBy(() -> annulee.annuler(new Annulation("pilote", MAINTENANT, "encore")))
                    .hasMessageContaining("déjà annulée");
        }
    }

    @Nested
    @DisplayName("Absence et annulation")
    class Absences {

        private final IdentifiantValeur maladie = new IdentifiantValeur(UUID.randomUUID());
        private final Intervalle periode = new Intervalle(MAINTENANT, MAINTENANT.plusSeconds(7200));

        @Test
        @DisplayName("chaque élément obligatoire est exigé; le motif est facultatif et borné")
        void validation() {
            assertThatThrownBy(() -> new Absence(null, ICI, "a", maladie, periode, null, "p", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Absence(ID, null, "a", maladie, periode, null, "p", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Absence(ID, ICI, "a", maladie, periode, null, null, MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Absence(ID, ICI, "a", maladie, periode, null, " ", MAINTENANT, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Absence(ID, ICI, "a", maladie, periode, null, "p", null, null))
                    .isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Absence(ID, ICI, null, maladie, periode, null, "p", MAINTENANT, null))
                    .hasMessageContaining("intervenant");
            assertThatThrownBy(() -> new Absence(ID, ICI, " ", maladie, periode, null, "p", MAINTENANT, null))
                    .hasMessageContaining("intervenant");
            assertThatThrownBy(() -> new Absence(ID, ICI, "a", null, periode, null, "p", MAINTENANT, null))
                    .hasMessageContaining("type");
            assertThatThrownBy(() -> new Absence(ID, ICI, "a", maladie, null, null, "p", MAINTENANT, null))
                    .hasMessageContaining("début et une fin");
            assertThatThrownBy(() -> new Absence(ID, ICI, "a", maladie, periode, "x".repeat(513), "p", MAINTENANT, null))
                    .hasMessageContaining("512");
            assertThat(new Absence(ID, ICI, " a ", maladie, periode, " ", "p", MAINTENANT, null).motif()).isNull();
            assertThat(new Absence(ID, ICI, " a ", maladie, periode, " Rendez-vous ", "p", MAINTENANT, null))
                    .satisfies(absence -> {
                        assertThat(absence.motif()).isEqualTo("Rendez-vous");
                        assertThat(absence.intervenant()).isEqualTo("a");
                    });
        }

        @Test
        @DisplayName("une absence s'annule une seule fois, avec un motif, et reste lisible")
        void annuler() {
            Absence absence = new Absence(ID, ICI, "a", maladie, periode, null, "a", MAINTENANT, null);
            assertThat(absence.estActive()).isTrue();
            assertThat(absence.annulationEventuelle()).isEmpty();
            Absence annulee = absence.annuler(new Annulation("a", MAINTENANT, " Déclarée par erreur "));
            assertThat(annulee.estActive()).isFalse();
            assertThat(annulee.annulationEventuelle()).map(Annulation::motif).contains("Déclarée par erreur");
            assertThatThrownBy(() -> annulee.annuler(new Annulation("a", MAINTENANT, "encore")))
                    .hasMessageContaining("déjà annulée");
        }

        @Test
        @DisplayName("une annulation nomme son auteur, sa date et son motif")
        void annulation() {
            assertThatThrownBy(() -> new Annulation(null, MAINTENANT, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Annulation(" ", MAINTENANT, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Annulation("p", null, "m")).isInstanceOf(RegleMetierViolee.class);
            assertThatThrownBy(() -> new Annulation("p", MAINTENANT, null)).hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> new Annulation("p", MAINTENANT, " ")).hasMessageContaining("motif est obligatoire");
            assertThatThrownBy(() -> new Annulation("p", MAINTENANT, "x".repeat(513))).hasMessageContaining("512");
        }
    }
}
