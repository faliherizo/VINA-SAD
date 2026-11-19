package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.util.List;
import java.util.UUID;

/**
 * La disponibilité effective d'un intervenant sur une fenêtre (critère 5.1 du Devis, ADR-0033) : ce que
 * prévoyait son horaire — quarts, moins les pauses, exceptions appliquées —, ce qu'il en reste une fois
 * ses absences retirées, et ces absences elles-mêmes.
 *
 * <p>C'est la lecture que la planification des interventions (lot E2, critère 5.3) consomme pour détecter
 * une indisponibilité : {@link #couvre(Intervalle)} dit si une visite tient dans le temps disponible,
 * {@link #manquesSur(Intervalle)} dit quelle part n'y tient pas, et {@link #absencesSur(Intervalle)}
 * pourquoi.
 */
public record DisponibiliteEffective(String intervenant, Intervalle fenetre, List<Intervalle> prevues,
                                     List<Intervalle> disponibles, List<AbsenceSurLaPeriode> absences) {

    public DisponibiliteEffective {
        prevues = List.copyOf(prevues);
        disponibles = List.copyOf(disponibles);
        absences = List.copyOf(absences);
    }

    /** Une absence active, rognée à la fenêtre calculée. */
    public record AbsenceSurLaPeriode(UUID absence, IdentifiantValeur type, Intervalle periode) {
    }

    /** Vrai si la période tient entière dans une seule plage disponible. */
    public boolean couvre(Intervalle periode) {
        return disponibles.stream().anyMatch(disponible -> disponible.contient(periode));
    }

    /** Les parts de la période où l'intervenant n'est pas disponible; vide si elle est couverte. */
    public List<Intervalle> manquesSur(Intervalle periode) {
        return Intervalle.soustraire(List.of(periode), disponibles);
    }

    /** Les absences qui touchent la période. */
    public List<AbsenceSurLaPeriode> absencesSur(Intervalle periode) {
        return absences.stream().filter(absence -> absence.periode().chevauche(periode)).toList();
    }

    /** Le temps prévu à l'horaire sur la fenêtre, pauses retirées. */
    public Duration dureePrevue() {
        return Intervalle.total(prevues);
    }

    /** Le temps disponible sur la fenêtre, absences retirées. */
    public Duration dureeDisponible() {
        return Intervalle.total(disponibles);
    }
}
