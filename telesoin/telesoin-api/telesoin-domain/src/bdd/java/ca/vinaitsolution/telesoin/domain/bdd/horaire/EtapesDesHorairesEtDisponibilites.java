package ca.vinaitsolution.telesoin.domain.bdd.horaire;

import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.catchThrowable;

import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.CalculDeDisponibilite;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.horaire.Pause;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.horaire.Quart;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import io.cucumber.java.fr.Alors;
import io.cucumber.java.fr.Etantdonné;
import io.cucumber.java.fr.Quand;
import java.time.DayOfWeek;
import java.time.Instant;
import java.time.LocalDate;
import java.time.LocalDateTime;
import java.time.LocalTime;
import java.time.ZoneId;
import java.util.ArrayList;
import java.util.List;
import java.util.UUID;

/**
 * Étapes de « Horaires, disponibilités et absences des intervenants » (US-425, CE-01 à CE-10). Instants fixes et
 * fuseau de l'établissement donné : le domaine ne lit ni horloge ni fuseau implicite.
 */
public class EtapesDesHorairesEtDisponibilites {

    private static final ZoneId FUSEAU = ZoneId.of("America/Toronto");
    private static final IdentifiantEtablissement ICI = IdentifiantEtablissement.capitaleNationale();
    private static final Instant CONSIGNE_A = Instant.parse("2026-01-01T12:00:00Z");
    private static final IdentifiantValeur MALADIE =
            new IdentifiantValeur(UUID.fromString("00000000-0000-4000-8000-000000000425"));
    private static final List<DayOfWeek> SEMAINE_DE_TRAVAIL = List.of(DayOfWeek.MONDAY, DayOfWeek.TUESDAY,
            DayOfWeek.WEDNESDAY, DayOfWeek.THURSDAY, DayOfWeek.FRIDAY);

    private final List<HoraireType> versions = new ArrayList<>();
    private final List<ExceptionDHoraire> exceptions = new ArrayList<>();
    private final List<Absence> absences = new ArrayList<>();
    private DisponibiliteEffective disponibilite;
    private Throwable refus;

    @Etantdonné("l'horaire type de {string} à compter du {string} : lundi de {string} à {string}, pause de {string} à {string}")
    public void lundiAvecPause(String intervenant, String effet, String debut, String fin, String pauseDebut,
                               String pauseFin) {
        Pause pause = new Pause(LocalTime.parse(pauseDebut), LocalTime.parse(pauseFin));
        versions.add(version(intervenant, 1, effet, List.of(quart(DayOfWeek.MONDAY, debut, fin, List.of(pause)))));
    }

    @Etantdonné("l'horaire type de {string} à compter du {string} : dimanche de {string} à {string}")
    public void dimanche(String intervenant, String effet, String debut, String fin) {
        versions.add(version(intervenant, 1, effet, List.of(quart(DayOfWeek.SUNDAY, debut, fin, List.of()))));
    }

    @Etantdonné("l'horaire type de {string} à compter du {string} : du lundi au vendredi de {string} à {string}")
    public void semaine(String intervenant, String effet, String debut, String fin) {
        versions.add(version(intervenant, 1, effet, semaineDeTravail(debut, fin)));
    }

    @Etantdonné("la version {int} de l'horaire de {string} à compter du {string} : du lundi au vendredi de {string} à {string}")
    public void nouvelleVersion(int numero, String intervenant, String effet, String debut, String fin) {
        versions.add(version(intervenant, numero, effet, semaineDeTravail(debut, fin)));
    }

    @Etantdonné("une absence de {string} du {string} au {string}")
    public void absence(String intervenant, String debut, String fin) {
        absences.add(new Absence(UUID.randomUUID(), ICI, intervenant, MALADIE, periode(debut, fin), null, intervenant,
                CONSIGNE_A, null));
    }

    @Etantdonné("une absence de {string} du {string} au {string}, annulée pour {string}")
    public void absenceAnnulee(String intervenant, String debut, String fin, String motif) {
        absence(intervenant, debut, fin);
        absences.set(absences.size() - 1, absences.getLast().annuler(new Annulation(intervenant, CONSIGNE_A, motif)));
    }

    @Etantdonné("une exception « jour non travaillé » pour {string} le {string}, motif {string}")
    public void jourNonTravaille(String intervenant, String jour, String motif) {
        exceptions.add(new ExceptionDHoraire(UUID.randomUUID(), ICI, intervenant, LocalDate.parse(jour), List.of(),
                motif, "pilote", CONSIGNE_A, null));
    }

    @Quand("la disponibilité de {string} est calculée du {string} au {string}")
    public void calculer(String intervenant, String du, String au) {
        refus = catchThrowable(() -> disponibilite = CalculDeDisponibilite.calculer(
                new CalculDeDisponibilite.Donnees(intervenant, versions, exceptions, absences), FUSEAU,
                LocalDate.parse(du), LocalDate.parse(au)));
    }

    @Quand("{string} établit le {string} une version de l'horaire de {string} à compter du {string}")
    public void etablir(String auteur, String aujourdHui, String intervenant, String effet) {
        etablirAvec(auteur, aujourdHui, intervenant, effet, semaineDeTravail("08:00", "16:00"));
    }

    @Quand("{string} établit le {string} une version de l'horaire de {string} à compter du {string}, le lundi de {string} à {string} et de {string} à {string}")
    public void etablirAvecChevauchement(String auteur, String aujourdHui, String intervenant, String effet,
                                         String debut1, String fin1, String debut2, String fin2) {
        etablirAvec(auteur, aujourdHui, intervenant, effet, List.of(quart(DayOfWeek.MONDAY, debut1, fin1, List.of()),
                quart(DayOfWeek.MONDAY, debut2, fin2, List.of())));
    }

    @Quand("l'absence est annulée de nouveau pour {string}")
    public void annulerDeNouveau(String motif) {
        refus = catchThrowable(() -> absences.getLast().annuler(new Annulation("inf.a", CONSIGNE_A, motif)));
    }

    @Alors("{int} minutes sont prévues")
    public void prevues(int minutes) {
        assertThat(refus).isNull();
        assertThat(disponibilite.dureePrevue().toMinutes()).isEqualTo(minutes);
    }

    @Alors("{int} minutes sont disponibles")
    public void disponibles(int minutes) {
        assertThat(refus).isNull();
        assertThat(disponibilite.dureeDisponible().toMinutes()).isEqualTo(minutes);
    }

    @Alors("{int} absence touche la période")
    public void absencesSurLaPeriode(int nombre) {
        assertThat(disponibilite.absences()).hasSize(nombre);
    }

    @Alors("le geste sur l'horaire est refusé : {string}")
    public void refuse(String raison) {
        assertThat(refus).isInstanceOf(RegleMetierViolee.class).hasMessageContaining(raison);
    }

    private void etablirAvec(String auteur, String aujourdHui, String intervenant, String effet, List<Quart> quarts) {
        LocalDate jour = LocalDate.parse(aujourdHui);
        refus = catchThrowable(() -> HoraireType.etablir(UUID.randomUUID(), ICI, intervenant, 1,
                LocalDate.parse(effet), quarts, List.of(),
                new HoraireType.Acte(auteur, jour.atTime(9, 0).atZone(FUSEAU).toInstant(), jour)));
    }

    private static HoraireType version(String intervenant, int numero, String effet, List<Quart> quarts) {
        return new HoraireType(UUID.randomUUID(), ICI, intervenant, numero, LocalDate.parse(effet), quarts, List.of(),
                "pilote", CONSIGNE_A);
    }

    private static List<Quart> semaineDeTravail(String debut, String fin) {
        return SEMAINE_DE_TRAVAIL.stream().map(jour -> quart(jour, debut, fin, List.of())).toList();
    }

    private static Quart quart(DayOfWeek jour, String debut, String fin, List<Pause> pauses) {
        return new Quart(jour, new PlageDuJour(LocalTime.parse(debut), LocalTime.parse(fin), pauses));
    }

    private static Intervalle periode(String debut, String fin) {
        return new Intervalle(local(debut), local(fin));
    }

    private static Instant local(String dateHeure) {
        return LocalDateTime.parse(dateHeure).atZone(FUSEAU).toInstant();
    }
}
