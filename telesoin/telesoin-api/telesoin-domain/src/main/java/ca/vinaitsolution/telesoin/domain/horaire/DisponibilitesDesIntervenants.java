package ca.vinaitsolution.telesoin.domain.horaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.Map;
import java.util.Set;

/**
 * Lecture de la disponibilité effective des intervenants, offerte aux autres lots (ADR-0033) : la
 * planification des interventions (E2) y détecte les conflits avec une absence ou une période hors
 * horaire (critère 5.3), les transferts et remplacements (E3) y cherchent qui est disponible.
 *
 * <p>Les jours sont ceux du calendrier de l'établissement, et le calcul se fait à son fuseau (DYN-05) :
 * l'appelant n'a pas à le connaître. Cette lecture ne vérifie <strong>aucune permission</strong> : elle
 * sert un cas d'utilisation qui a déjà décidé de ce que la personne peut faire, et qui ne renvoie de la
 * disponibilité que ce qu'il a le droit d'en dire. Elle reste cloisonnée à l'établissement du contexte.
 */
public interface DisponibilitesDesIntervenants {

    /** La disponibilité d'un intervenant du premier au dernier jour inclus. */
    DisponibiliteEffective de(ContexteAutorisation contexte, String intervenant, LocalDate du, LocalDate au);

    /** La disponibilité de plusieurs intervenants, lue en une fois; une entrée par intervenant demandé. */
    Map<String, DisponibiliteEffective> de(ContexteAutorisation contexte, Set<String> intervenants, LocalDate du,
                                           LocalDate au);

    /** La disponibilité d'un intervenant sur les jours civils que touche la période. */
    DisponibiliteEffective sur(ContexteAutorisation contexte, String intervenant, Intervalle periode);
}
