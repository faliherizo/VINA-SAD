package ca.vinaitsolution.telesoin.application.horaire;

import ca.vinaitsolution.telesoin.domain.horaire.Absence;
import ca.vinaitsolution.telesoin.domain.horaire.CalculDeDisponibilite;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibiliteEffective;
import ca.vinaitsolution.telesoin.domain.horaire.DisponibilitesDesIntervenants;
import ca.vinaitsolution.telesoin.domain.horaire.ExceptionDHoraire;
import ca.vinaitsolution.telesoin.domain.horaire.HoraireType;
import ca.vinaitsolution.telesoin.domain.horaire.Intervalle;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.time.ZoneId;
import java.time.temporal.ChronoUnit;
import java.util.LinkedHashMap;
import java.util.List;
import java.util.Map;
import java.util.Set;
import java.util.TreeSet;
import java.util.stream.Collectors;

/**
 * La disponibilité effective des intervenants, lue en base et calculée au fuseau de l'établissement
 * (critère 5.1 du Devis, ADR-0033) — l'implémentation du port qu'emprunteront la planification (E2) et
 * les remplacements (E3).
 *
 * <p>Trois lectures par appel, quel que soit le nombre d'intervenants : les versions d'horaire, les
 * exceptions et les absences, chacune pour tous à la fois. La fenêtre est bornée : une disponibilité se
 * planifie sur des semaines, et un appel sur des années ne servirait qu'à saturer la base.
 */
public class CalculerLesDisponibilites implements DisponibilitesDesIntervenants {

    /** Un trimestre : l'horizon le plus long qu'une planification ait à lire d'un coup. */
    static final int JOURS_MAXIMUM = 92;

    private final AccesAuxHoraires acces;

    public CalculerLesDisponibilites(SourcesDesHoraires sources) {
        this.acces = new AccesAuxHoraires(sources);
    }

    @Override
    public DisponibiliteEffective de(ContexteAutorisation contexte, String intervenant, LocalDate du, LocalDate au) {
        return de(contexte, Set.of(intervenant), du, au).get(intervenant);
    }

    @Override
    public Map<String, DisponibiliteEffective> de(ContexteAutorisation contexte, Set<String> intervenants,
                                                  LocalDate du, LocalDate au) {
        if (du == null || au == null || au.isBefore(du) || ChronoUnit.DAYS.between(du, au) >= JOURS_MAXIMUM) {
            throw new RegleMetierViolee("refus.application.horaire.disponibilite-lit-jours-plus-premier-dernier-jour",
                    "La disponibilité se lit sur {{joursMaximum}} jours au plus, du premier au dernier jour.",
                    ParametreDeRefus.texte("joursMaximum", String.valueOf(JOURS_MAXIMUM)));
        }
        ZoneId fuseau = acces.fuseau(contexte);
        Set<String> tries = new TreeSet<>(intervenants);
        Intervalle fenetre = new Intervalle(du.minusDays(1).atStartOfDay(fuseau).toInstant(),
                au.plusDays(1).atStartOfDay(fuseau).toInstant());
        SourcesDesHoraires sources = acces.sources();
        Map<String, List<HoraireType>> versions = sources.horaires().versionsDe(contexte, tries);
        Map<String, List<ExceptionDHoraire>> exceptions = sources.exceptions()
                .entre(contexte, tries, du.minusDays(1), au).stream()
                .collect(Collectors.groupingBy(ExceptionDHoraire::intervenant));
        Map<String, List<Absence>> absences = sources.absences().sur(contexte, tries, fenetre).stream()
                .collect(Collectors.groupingBy(Absence::intervenant));
        Map<String, DisponibiliteEffective> resultat = new LinkedHashMap<>();
        for (String intervenant : tries) {
            resultat.put(intervenant, CalculDeDisponibilite.calculer(new CalculDeDisponibilite.Donnees(intervenant,
                    versions.getOrDefault(intervenant, List.of()), exceptions.getOrDefault(intervenant, List.of()),
                    absences.getOrDefault(intervenant, List.of())), fuseau, du, au));
        }
        return resultat;
    }

    @Override
    public DisponibiliteEffective sur(ContexteAutorisation contexte, String intervenant, Intervalle periode) {
        ZoneId fuseau = acces.fuseau(contexte);
        LocalDate du = LocalDate.ofInstant(periode.debut(), fuseau);
        LocalDate au = LocalDate.ofInstant(periode.fin().minusNanos(1), fuseau);
        return de(contexte, intervenant, du, au);
    }
}
