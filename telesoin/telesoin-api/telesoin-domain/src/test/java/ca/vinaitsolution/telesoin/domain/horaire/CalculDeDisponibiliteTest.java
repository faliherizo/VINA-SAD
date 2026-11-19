package ca.vinaitsolution.telesoin.domain.horaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.DayOfWeek;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.List;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;

/**
 * Critère 5.1 — la disponibilité effective, au fuseau de l'établissement : horaire qui change en cours
 * de période, quart qui chevauche minuit, changement d'heure, absence partielle, exceptions.
 */
@DisplayName("Disponibilité effective (critère 5.1)")
class CalculDeDisponibiliteTest {

    private static final ZoneId TORONTO = ZoneId.of("America/Toronto");
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant MAINTENANT = Instant.parse("2026-01-01T12:00:00Z");
    private static final IdentifiantValeur MALADIE = new IdentifiantValeur(UUID.randomUUID());
    private static final LocalDate LUNDI = LocalDate.of(2026, 11, 23);

    private static Quart quart(DayOfWeek jour, String debut, String fin, Pause... pauses) {
        return new Quart(jour, new PlageDuJour(LocalTime.parse(debut), LocalTime.parse(fin), List.of(pauses)));
    }

    private static HoraireType version(int numero, LocalDate effet, Quart... quarts) {
        return new HoraireType(UUID.randomUUID(), ICI, "inf.a", numero, effet, List.of(quarts), List.of(), "pilote",
                MAINTENANT);
    }

    private static HoraireType semaineDeJour(int numero, LocalDate effet, String debut, String fin) {
        return version(numero, effet, quart(DayOfWeek.MONDAY, debut, fin), quart(DayOfWeek.TUESDAY, debut, fin),
                quart(DayOfWeek.WEDNESDAY, debut, fin), quart(DayOfWeek.THURSDAY, debut, fin),
                quart(DayOfWeek.FRIDAY, debut, fin));
    }

    private static Instant local(String dateHeure) {
        return LocalDateTime.parse(dateHeure).atZone(TORONTO).toInstant();
    }

    private static Intervalle periode(String debut, String fin) {
        return new Intervalle(local(debut), local(fin));
    }

    private static Absence absence(String debut, String fin, boolean annulee) {
        Absence absence = new Absence(UUID.randomUUID(), ICI, "inf.a", MALADIE, periode(debut, fin), null, "inf.a",
                MAINTENANT, null);
        return annulee ? absence.annuler(new Annulation("inf.a", MAINTENANT, "Erreur")) : absence;
    }

    private static ExceptionDHoraire exception(LocalDate date, PlageDuJour... plages) {
        return new ExceptionDHoraire(UUID.randomUUID(), ICI, "inf.a", date, List.of(plages), "Échange", "pilote",
                MAINTENANT, null);
    }

    private static DisponibiliteEffective calculer(List<HoraireType> versions, List<ExceptionDHoraire> exceptions,
                                                   List<Absence> absences, LocalDate du, LocalDate au) {
        return CalculDeDisponibilite.calculer(new CalculDeDisponibilite.Donnees("inf.a", versions, exceptions, absences),
                TORONTO, du, au);
    }

    @Test
    @DisplayName("une semaine de jour, pause retirée : 5 jours de 7 h 30")
    void semaineDeJour() {
        HoraireType horaire = version(1, LocalDate.of(2026, 1, 5), quart(DayOfWeek.MONDAY, "08:00", "16:00",
                new Pause(LocalTime.of(12, 0), LocalTime.of(12, 30))));

        DisponibiliteEffective lundi = calculer(List.of(horaire), List.of(), List.of(), LUNDI, LUNDI);

        assertThat(lundi.intervenant()).isEqualTo("inf.a");
        assertThat(lundi.fenetre()).isEqualTo(periode("2026-11-23T00:00", "2026-11-24T00:00"));
        assertThat(lundi.disponibles()).containsExactly(periode("2026-11-23T08:00", "2026-11-23T12:00"),
                periode("2026-11-23T12:30", "2026-11-23T16:00"));
        assertThat(lundi.dureePrevue()).isEqualTo(Duration.ofMinutes(450));
        assertThat(calculer(List.of(semaineDeJour(1, LocalDate.of(2026, 1, 5), "08:00", "15:30")), List.of(), List.of(),
                LUNDI, LUNDI.plusDays(6)).dureeDisponible()).isEqualTo(Duration.ofMinutes(5 * 450));
    }

    @Test
    @DisplayName("le quart de nuit de la veille déborde sur le premier jour; celui du dernier soir est rogné")
    void quartQuiChevaucheMinuit() {
        HoraireType nuits = version(1, LocalDate.of(2026, 1, 5), quart(DayOfWeek.SUNDAY, "22:00", "06:00"),
                quart(DayOfWeek.MONDAY, "22:00", "06:00"));

        DisponibiliteEffective lundi = calculer(List.of(nuits), List.of(), List.of(), LUNDI, LUNDI);

        assertThat(lundi.disponibles()).containsExactly(periode("2026-11-23T00:00", "2026-11-23T06:00"),
                periode("2026-11-23T22:00", "2026-11-24T00:00"));
    }

    @Test
    @DisplayName("changement d'heure : la nuit du 31 octobre au 1er novembre 2026 compte 9 heures")
    void changementDHeure() {
        HoraireType nuits = version(1, LocalDate.of(2026, 1, 5), quart(DayOfWeek.SATURDAY, "22:00", "06:00"));

        DisponibiliteEffective weekEnd = calculer(List.of(nuits), List.of(), List.of(), LocalDate.of(2026, 10, 31),
                LocalDate.of(2026, 11, 1));

        assertThat(weekEnd.dureeDisponible()).isEqualTo(Duration.ofHours(9));
        assertThat(weekEnd.fenetre().duree()).as("ce week-end compte 49 heures").isEqualTo(Duration.ofHours(49));
    }

    @Test
    @DisplayName("l'horaire qui change en cours de période s'applique jour par jour")
    void horaireQuiChange() {
        HoraireType ancien = semaineDeJour(1, LocalDate.of(2026, 1, 5), "08:00", "16:00");
        HoraireType nouveau = semaineDeJour(2, LUNDI.plusDays(2), "12:00", "20:00");

        DisponibiliteEffective semaine = calculer(List.of(ancien, nouveau), List.of(), List.of(), LUNDI,
                LUNDI.plusDays(6));

        assertThat(semaine.disponibles()).contains(periode("2026-11-24T08:00", "2026-11-24T16:00"),
                periode("2026-11-25T12:00", "2026-11-25T20:00"));
        assertThat(calculer(List.of(nouveau), List.of(), List.of(), LUNDI, LUNDI.plusDays(1)).prevues())
                .as("avant sa première version, aucun quart").isEmpty();
    }

    @Test
    @DisplayName("une absence partielle retire ses heures; une absence annulée ne retire rien")
    void absencePartielle() {
        HoraireType horaire = semaineDeJour(1, LocalDate.of(2026, 1, 5), "08:00", "16:00");
        Absence rendezVous = absence("2026-11-23T13:00", "2026-11-23T15:00", false);

        DisponibiliteEffective lundi = calculer(List.of(horaire), List.of(), List.of(rendezVous,
                absence("2026-11-23T08:00", "2026-11-23T10:00", true),
                absence("2026-12-23T08:00", "2026-12-23T10:00", false)), LUNDI, LUNDI);

        assertThat(lundi.disponibles()).containsExactly(periode("2026-11-23T08:00", "2026-11-23T13:00"),
                periode("2026-11-23T15:00", "2026-11-23T16:00"));
        assertThat(lundi.absences()).singleElement().satisfies(trouvee -> {
            assertThat(trouvee.absence()).isEqualTo(rendezVous.identifiant());
            assertThat(trouvee.type()).isEqualTo(MALADIE);
        });
        Intervalle visite = periode("2026-11-23T14:00", "2026-11-23T15:30");
        assertThat(lundi.couvre(periode("2026-11-23T09:00", "2026-11-23T10:00"))).isTrue();
        assertThat(lundi.couvre(visite)).isFalse();
        assertThat(lundi.manquesSur(visite)).containsExactly(periode("2026-11-23T14:00", "2026-11-23T15:00"));
        assertThat(lundi.absencesSur(visite)).hasSize(1);
        assertThat(lundi.absencesSur(periode("2026-11-23T08:00", "2026-11-23T09:00"))).isEmpty();
    }

    @Test
    @DisplayName("une absence sur plusieurs jours, rognée à la fenêtre, vide les jours qu'elle couvre")
    void absenceLongue() {
        HoraireType horaire = semaineDeJour(1, LocalDate.of(2026, 1, 5), "08:00", "16:00");

        DisponibiliteEffective semaine = calculer(List.of(horaire), List.of(),
                List.of(absence("2026-11-20T00:00", "2026-11-25T00:00", false)), LUNDI, LUNDI.plusDays(6));

        assertThat(semaine.absences()).singleElement().extracting(DisponibiliteEffective.AbsenceSurLaPeriode::periode)
                .isEqualTo(periode("2026-11-23T00:00", "2026-11-25T00:00"));
        assertThat(semaine.disponibles()).first().isEqualTo(periode("2026-11-25T08:00", "2026-11-25T16:00"));
    }

    @Test
    @DisplayName("une exception remplace les quarts du jour : d'autres heures, ou aucune; annulée, elle ne vaut plus")
    void exceptions() {
        HoraireType horaire = semaineDeJour(1, LocalDate.of(2026, 1, 5), "08:00", "16:00");
        ExceptionDHoraire tot = exception(LUNDI, new PlageDuJour(LocalTime.of(6, 0), LocalTime.of(10, 0)));
        ExceptionDHoraire conge = exception(LUNDI.plusDays(1));
        ExceptionDHoraire annulee = exception(LUNDI.plusDays(2))
                .annuler(new Annulation("pilote", MAINTENANT, "Formation annulée"));

        DisponibiliteEffective semaine = calculer(List.of(horaire), List.of(tot, conge, annulee), List.of(), LUNDI,
                LUNDI.plusDays(2));

        assertThat(semaine.disponibles()).containsExactly(periode("2026-11-23T06:00", "2026-11-23T10:00"),
                periode("2026-11-25T08:00", "2026-11-25T16:00"));
    }

    @Test
    @DisplayName("de deux exceptions actives du même jour, la dernière lue l'emporte")
    void deuxExceptions() {
        DisponibiliteEffective lundi = calculer(List.of(), List.of(exception(LUNDI,
                new PlageDuJour(LocalTime.of(6, 0), LocalTime.of(10, 0))), exception(LUNDI,
                new PlageDuJour(LocalTime.of(14, 0), LocalTime.of(18, 0)))), List.of(), LUNDI, LUNDI);

        assertThat(lundi.disponibles()).containsExactly(periode("2026-11-23T14:00", "2026-11-23T18:00"));
    }

    @Test
    @DisplayName("la période va d'un jour au même jour ou à un jour suivant")
    void periodeInvalide() {
        assertThatThrownBy(() -> calculer(List.of(), List.of(), List.of(), null, LUNDI))
                .hasMessageContaining("période de disponibilité");
        assertThatThrownBy(() -> calculer(List.of(), List.of(), List.of(), LUNDI, null))
                .hasMessageContaining("période de disponibilité");
        assertThatThrownBy(() -> calculer(List.of(), List.of(), List.of(), LUNDI, LUNDI.minusDays(1)))
                .hasMessageContaining("période de disponibilité");
    }
}
