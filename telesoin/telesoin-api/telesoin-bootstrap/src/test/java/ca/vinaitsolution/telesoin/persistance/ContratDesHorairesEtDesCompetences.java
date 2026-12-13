package ca.vinaitsolution.telesoin.persistance;

import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.a;
import static ca.vinaitsolution.telesoin.persistance.DocumentationCliniqueDuContratJpa.dans;
import static org.assertj.core.api.Assertions.assertThat;
import static org.assertj.core.api.Assertions.assertThatThrownBy;

import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.Annulation;
import ca.vinaitsolution.telesoin.domain.horaire.DepotAbsences;
import ca.vinaitsolution.telesoin.domain.horaire.DepotExceptionsDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.DepotHorairesTypes;
import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.horaire.Pause;
import ca.vinaitsolution.telesoin.domain.horaire.PlageDuJour;
import ca.vinaitsolution.telesoin.domain.horaire.Quart;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.planification.CompetenceDIntervenant;
import ca.vinaitsolution.telesoin.domain.planification.DepotCompetencesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.route.AvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotAvisDAffectation;
import ca.vinaitsolution.telesoin.domain.route.DepotJustificationsDEcart;
import ca.vinaitsolution.telesoin.domain.route.JustificationDEcart;
import java.time.DayOfWeek;
import java.time.LocalDate;
import java.time.LocalTime;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import org.junit.jupiter.api.DisplayName;
import org.junit.jupiter.api.Test;
import org.springframework.dao.DataIntegrityViolationException;

/**
 * Contrat des ports des horaires, des compétences et des tournées portés en JPA au lot h-4 (US-609-h4, ADR-0229) —
 * absences, exceptions d'horaire, horaires types, compétences des intervenants, avis d'affectation et motifs d'écart —,
 * joué sur chaque SGBD : chaque écrit se relit à l'identique, facultatifs compris; une annulation ne s'écrit qu'une fois;
 * rien ne franchit l'établissement.
 */
public interface ContratDesHorairesEtDesCompetences extends HorairesEtAffectationsDuContratJpa {

    LocalDate JOUR = LocalDate.of(2026, 11, 2);

    DepotAbsences depotDesAbsences();

    DepotExceptionsDHoraire depotDesExceptions();

    DepotHorairesTypes depotDesHoraires();

    DepotCompetencesDesIntervenants depotDesCompetences();

    DepotAvisDAffectation depotDesAvis();

    DepotJustificationsDEcart depotDesJustifications();

    private DepotAbsences absences() {
        return sousLaPortee(DepotAbsences.class, depotDesAbsences());
    }

    private DepotExceptionsDHoraire exceptions() {
        return sousLaPortee(DepotExceptionsDHoraire.class, depotDesExceptions());
    }

    private DepotHorairesTypes horaires() {
        return sousLaPortee(DepotHorairesTypes.class, depotDesHoraires());
    }

    private DepotCompetencesDesIntervenants competences() {
        return sousLaPortee(DepotCompetencesDesIntervenants.class, depotDesCompetences());
    }

    private DepotAvisDAffectation avis() {
        return sousLaPortee(DepotAvisDAffectation.class, depotDesAvis());
    }

    private DepotJustificationsDEcart justifications() {
        return sousLaPortee(DepotJustificationsDEcart.class, depotDesJustifications());
    }

    private static Absence absence(IdentifiantEtablissement ici, String intervenant, IdentifiantValeur type,
                                   int debut, int fin, String motif) {
        return new Absence(UUID.randomUUID(), ici, intervenant, type, new Intervalle(a(debut), a(fin)), motif,
                "chef.roy", a(0), null);
    }

    private static Absence annulee(Absence absence, String motif, int minutes) {
        return new Absence(absence.identifiant(), absence.etablissement(), absence.intervenant(), absence.type(),
                absence.periode(), absence.motif(), absence.declareePar(), absence.declareeA(),
                new Annulation("chef.roy", a(minutes), motif));
    }

    @Test
    @DisplayName("absences : relues à l'identique sur la période visée; annulées une seule fois, la première fait foi")
    default void absencesDesIntervenants() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur conge = valeur(ici, "type-d-absence");
        Absence matin = absence(ici, "inf.roy", conge, 60, 120, "Rendez-vous");
        Absence soir = absence(ici, "inf.roy", conge, 600, 700, null);
        Absence autre = absence(ici, "inf.cote", conge, 60, 700, "Formation");
        List.of(matin, soir, autre).forEach(absences()::enregistrer);

        assertThat(absences().absence(dans(ici), matin.identifiant())).contains(matin);
        assertThat(absences().absence(dans(ici), UUID.randomUUID())).isEmpty();
        assertThat(absences().sur(dans(ici), List.of("inf.roy"), new Intervalle(a(0), a(1000))))
                .containsExactly(matin, soir);
        assertThat(absences().sur(dans(ici), List.of("inf.roy", "inf.cote"), new Intervalle(a(120), a(600))))
                .containsExactly(autre);
        assertThat(absences().sur(dans(ici), List.of(), new Intervalle(a(0), a(1000)))).isEmpty();

        absences().enregistrer(matin);
        Absence annulation = annulee(matin, "Rendez-vous déplacé", 30);
        absences().enregistrer(annulation);
        absences().enregistrer(annulee(matin, "Seconde annulation", 40));
        assertThat(absences().absence(dans(ici), matin.identifiant())).contains(annulation);

        Absence dejaAnnulee = annulee(absence(ici, "inf.roy", conge, 900, 960, null), "Saisie en double", 5);
        absences().enregistrer(dejaAnnulee);
        assertThat(absences().absence(dans(ici), dejaAnnulee.identifiant())).contains(dejaAnnulee);
    }

    private static ExceptionDHoraire exception(IdentifiantEtablissement ici, String intervenant, LocalDate date,
                                               List<PlageDuJour> plages, int minutes) {
        return new ExceptionDHoraire(UUID.randomUUID(), ici, intervenant, date, plages, "Formation", "chef.roy",
                a(minutes), null);
    }

    @Test
    @DisplayName("exceptions d'horaire : relues avec leurs plages entre deux jours; annulées une seule fois")
    default void exceptionsDHoraire() {
        IdentifiantEtablissement ici = etablissementNeuf();
        ExceptionDHoraire deuxPlages = exception(ici, "inf.roy", JOUR, List.of(
                new PlageDuJour(LocalTime.of(13, 0), LocalTime.of(17, 0)),
                new PlageDuJour(LocalTime.of(8, 0), LocalTime.of(11, 30))), 2);
        ExceptionDHoraire conge = exception(ici, "inf.roy", JOUR.plusDays(3), List.of(), 1);
        ExceptionDHoraire horsPeriode = exception(ici, "inf.roy", JOUR.plusDays(30), List.of(), 3);
        ExceptionDHoraire collegue = exception(ici, "inf.cote", JOUR, List.of(
                new PlageDuJour(LocalTime.of(22, 0), LocalTime.of(6, 0))), 1);
        List.of(deuxPlages, conge, horsPeriode, collegue).forEach(exceptions()::enregistrer);

        assertThat(exceptions().exception(dans(ici), deuxPlages.identifiant())).contains(deuxPlages);
        assertThat(exceptions().exception(dans(ici), UUID.randomUUID())).isEmpty();
        assertThat(exceptions().entre(dans(ici), List.of("inf.roy", "inf.cote"), JOUR, JOUR.plusDays(3)))
                .containsExactlyInAnyOrder(deuxPlages, collegue, conge);
        assertThat(exceptions().entre(dans(ici), List.of("inf.roy"), JOUR, JOUR.plusDays(3)))
                .containsExactly(deuxPlages, conge);
        assertThat(exceptions().entre(dans(ici), List.of(), JOUR, JOUR.plusDays(3))).isEmpty();

        ExceptionDHoraire annulee = new ExceptionDHoraire(conge.identifiant(), ici, "inf.roy", conge.date(),
                List.of(), "Formation", "chef.roy", a(1), new Annulation("chef.roy", a(9), "Formation reportée"));
        exceptions().enregistrer(conge);
        exceptions().enregistrer(annulee);
        exceptions().enregistrer(new ExceptionDHoraire(conge.identifiant(), ici, "inf.roy", conge.date(), List.of(),
                "Formation", "chef.roy", a(1), new Annulation("chef.roy", a(19), "Seconde")));
        assertThat(exceptions().exception(dans(ici), conge.identifiant())).contains(annulee);

        ExceptionDHoraire dejaAnnulee = new ExceptionDHoraire(UUID.randomUUID(), ici, "inf.cote", JOUR.plusDays(5),
                List.of(new PlageDuJour(LocalTime.of(9, 0), LocalTime.of(12, 0))), "Formation", "chef.roy", a(4),
                new Annulation("chef.roy", a(5), "Saisie en double"));
        exceptions().enregistrer(dejaAnnulee);
        assertThat(exceptions().exception(dans(ici), dejaAnnulee.identifiant())).contains(dejaAnnulee);
    }

    private static HoraireType version(IdentifiantEtablissement ici, String intervenant, int numero,
                                       List<Quart> quarts, List<String> secteurs) {
        return new HoraireType(UUID.randomUUID(), ici, intervenant, numero, JOUR.plusDays(numero), quarts, secteurs,
                "chef.roy", a(numero));
    }

    @Test
    @DisplayName("horaires types : chaque version relue avec ses quarts, leurs pauses et ses secteurs, par intervenant")
    default void horairesTypes() {
        IdentifiantEtablissement ici = etablissementNeuf();
        HoraireType premiere = version(ici, "inf.roy", 1, List.of(
                new Quart(DayOfWeek.MONDAY, new PlageDuJour(LocalTime.of(8, 0), LocalTime.of(16, 0), List.of(
                        new Pause(LocalTime.of(12, 0), LocalTime.of(12, 30)),
                        new Pause(LocalTime.of(10, 0), LocalTime.of(10, 15))))),
                new Quart(DayOfWeek.SATURDAY, new PlageDuJour(LocalTime.of(22, 0), LocalTime.of(6, 0)))),
                List.of("NORD", "EST"));
        HoraireType seconde = version(ici, "inf.roy", 2, List.of(
                new Quart(DayOfWeek.TUESDAY, new PlageDuJour(LocalTime.of(9, 0), LocalTime.of(17, 0)))), List.of());
        HoraireType collegue = version(ici, "inf.cote", 1, List.of(), List.of("SUD"));
        List.of(seconde, premiere, collegue).forEach(horaires()::ajouter);

        assertThat(horaires().versionsDe(dans(ici), "inf.roy")).containsExactly(premiere, seconde);
        assertThat(horaires().versionsDe(dans(ici), "inf.inconnu")).isEmpty();
        Map<String, List<HoraireType>> parIntervenant = horaires().versionsDe(dans(ici),
                List.of("inf.roy", "inf.cote", "inf.inconnu"));
        assertThat(parIntervenant).containsOnlyKeys("inf.roy", "inf.cote");
        assertThat(parIntervenant.get("inf.cote")).containsExactly(collegue);
        assertThat(parIntervenant.get("inf.roy")).containsExactly(premiere, seconde);
        assertThat(horaires().versionsDe(dans(ici), List.of())).isEmpty();
        assertThatThrownBy(() -> horaires().ajouter(version(ici, "inf.roy", 2, List.of(), List.of())))
                .as("deux versions de même numéro").isInstanceOf(DataIntegrityViolationException.class);
    }

    private static CompetenceDIntervenant competence(IdentifiantEtablissement ici, String intervenant,
                                                     IdentifiantValeur competence, int minutes, LocalDate jusquau) {
        return new CompetenceDIntervenant(ici, intervenant, competence, "chef.roy", a(minutes),
                Optional.ofNullable(jusquau));
    }

    @Test
    @DisplayName("compétences : reconnues une fois, renouvelées par leur seule validité, lues par échéance, retirées")
    default void competencesDesIntervenants() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur permis = valeur(ici, "competence");
        IdentifiantValeur soins = valeur(ici, "competence");
        CompetenceDIntervenant permisRoy = competence(ici, "inf.roy", permis, 1, JOUR.plusDays(10));
        CompetenceDIntervenant soinsRoy = competence(ici, "inf.roy", soins, 2, null);
        CompetenceDIntervenant permisCote = competence(ici, "inf.cote", permis, 3, JOUR.plusDays(5));
        List.of(permisRoy, soinsRoy, permisCote).forEach(competences()::attribuer);

        assertThat(competences().de(dans(ici), "inf.roy")).containsExactly(permisRoy, soinsRoy);
        assertThat(competences().echeantAuPlusTard(dans(ici), JOUR.plusDays(10))).containsExactly(permisCote,
                permisRoy);
        assertThat(competences().echeantAuPlusTard(dans(ici), JOUR.plusDays(9))).containsExactly(permisCote);

        CompetenceDIntervenant renouvelee = competence(ici, "inf.roy", permis, 50, JOUR.plusDays(400));
        competences().attribuer(renouvelee);
        CompetenceDIntervenant lue = competence(ici, "inf.roy", permis, 1, JOUR.plusDays(400));
        assertThat(competences().de(dans(ici), "inf.roy")).as("auteur et date d'origine gardés")
                .containsExactly(lue, soinsRoy);
        assertThat(competences().reconnuesDeChacun(dans(ici), List.of("inf.roy", "inf.cote", "inf.neuve")))
                .containsExactly(Map.entry("inf.cote", List.of(permisCote)), Map.entry("inf.neuve", List.of()),
                        Map.entry("inf.roy", List.of(lue, soinsRoy)));
        assertThat(competences().reconnuesDeChacun(dans(ici), List.of())).isEmpty();

        assertThat(competences().retirer(dans(ici), "inf.roy", permis)).isTrue();
        assertThat(competences().retirer(dans(ici), "inf.roy", permis)).isFalse();
        assertThat(competences().de(dans(ici), "inf.roy")).containsExactly(soinsRoy);
    }

    private static AvisDAffectation unAvis(IdentifiantEtablissement ici, String intervenant, UUID occurrence,
                                           AvisDAffectation.Nature nature, int minutes) {
        return new AvisDAffectation(UUID.randomUUID(), ici, intervenant, occurrence, a(600), nature,
                "Réaffectation de la tournée", "chef.roy", a(minutes), Optional.empty());
    }

    @Test
    @DisplayName("avis d'affectation : relus depuis une date, les plus récents d'abord; la première prise de "
            + "connaissance fait foi")
    default void avisDAffectation() {
        IdentifiantEtablissement ici = etablissementNeuf();
        UUID occurrence = UUID.randomUUID();
        AvisDAffectation ancien = unAvis(ici, "inf.roy", occurrence, AvisDAffectation.Nature.CONFIEE, 1);
        AvisDAffectation recent = unAvis(ici, "inf.roy", occurrence, AvisDAffectation.Nature.RETIREE, 5);
        AvisDAffectation collegue = unAvis(ici, "inf.cote", occurrence, AvisDAffectation.Nature.CONFIEE, 5);
        sous(ici, () -> {
            depotDesAvis().ajouter(List.of(ancien, recent, collegue));
            return null;
        });

        assertThat(avis().deLIntervenant(dans(ici), "inf.roy", a(0))).containsExactly(recent, ancien);
        assertThat(avis().deLIntervenant(dans(ici), "inf.roy", a(2))).containsExactly(recent);
        assertThat(avis().avis(dans(ici), UUID.randomUUID())).isEmpty();

        avis().prendreConnaissance(dans(ici), ancien.identifiant(), a(10));
        avis().prendreConnaissance(dans(ici), ancien.identifiant(), a(20));
        avis().prendreConnaissance(dans(ici), UUID.randomUUID(), a(20));
        AvisDAffectation lu = new AvisDAffectation(ancien.identifiant(), ici, "inf.roy", occurrence, a(600),
                AvisDAffectation.Nature.CONFIEE, "Réaffectation de la tournée", "chef.roy", a(1),
                Optional.of(a(10)));
        assertThat(avis().avis(dans(ici), ancien.identifiant())).contains(lu);
        assertThat(avis().deLIntervenant(dans(ici), "inf.roy", a(0))).containsExactly(recent, lu);
    }

    @Test
    @DisplayName("motifs d'écart de route : la justification la plus récente de chaque visite l'emporte")
    default void justificationsDEcart() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantValeur motif = valeur(ici, "motif-d-ecart-de-route");
        UUID visite = UUID.randomUUID();
        UUID autre = UUID.randomUUID();
        JustificationDEcart premiere = new JustificationDEcart(UUID.randomUUID(), ici, visite, motif, null,
                "inf.roy", a(1));
        JustificationDEcart derniere = new JustificationDEcart(UUID.randomUUID(), ici, visite, motif, "Détour",
                "inf.roy", a(2));
        JustificationDEcart ailleurs = new JustificationDEcart(UUID.randomUUID(), ici, autre, motif, null,
                "inf.roy", a(1));
        List.of(derniere, premiere, ailleurs).forEach(justifications()::ajouter);

        assertThat(justifications().desOccurrences(dans(ici), List.of(visite, autre, UUID.randomUUID())))
                .containsExactlyInAnyOrderEntriesOf(Map.of(visite, derniere, autre, ailleurs));
        assertThat(justifications().desOccurrences(dans(ici), List.of())).isEmpty();
    }

    @Test
    @DisplayName("rien des horaires, des compétences ni des tournées ne franchit l'établissement, même en le nommant")
    default void rienNeFranchitLEtablissementDesHoraires() {
        IdentifiantEtablissement ici = etablissementNeuf();
        IdentifiantEtablissement ailleurs = etablissementNeuf();
        Absence absence = absence(ici, "inf.roy", valeur(ici, "type-d-absence"), 60, 120, null);
        absences().enregistrer(absence);
        ExceptionDHoraire exception = exception(ici, "inf.roy", JOUR, List.of(), 1);
        exceptions().enregistrer(exception);
        horaires().ajouter(version(ici, "inf.roy", 1, List.of(), List.of("NORD")));
        competences().attribuer(competence(ici, "inf.roy", valeur(ici, "competence"), 1, JOUR));
        AvisDAffectation unAvis = unAvis(ici, "inf.roy", UUID.randomUUID(), AvisDAffectation.Nature.CONFIEE, 1);
        sous(ici, () -> {
            depotDesAvis().ajouter(List.of(unAvis));
            return null;
        });
        UUID visite = UUID.randomUUID();
        justifications().ajouter(new JustificationDEcart(UUID.randomUUID(), ici, visite,
                valeur(ici, "motif-d-ecart-de-route"), null, "inf.roy", a(1)));

        assertThat(absences().absence(dans(ailleurs), absence.identifiant())).isEmpty();
        assertThat(absences().sur(dans(ailleurs), List.of("inf.roy"), new Intervalle(a(0), a(1000)))).isEmpty();
        assertThat(exceptions().exception(dans(ailleurs), exception.identifiant())).isEmpty();
        assertThat(exceptions().entre(dans(ailleurs), List.of("inf.roy"), JOUR, JOUR)).isEmpty();
        assertThat(horaires().versionsDe(dans(ailleurs), "inf.roy")).isEmpty();
        assertThat(competences().de(dans(ailleurs), "inf.roy")).isEmpty();
        assertThat(competences().echeantAuPlusTard(dans(ailleurs), JOUR)).isEmpty();
        assertThat(avis().avis(dans(ailleurs), unAvis.identifiant())).isEmpty();
        assertThat(avis().deLIntervenant(dans(ailleurs), "inf.roy", a(0))).isEmpty();
        assertThat(justifications().desOccurrences(dans(ailleurs), List.of(visite))).isEmpty();
    }
}
