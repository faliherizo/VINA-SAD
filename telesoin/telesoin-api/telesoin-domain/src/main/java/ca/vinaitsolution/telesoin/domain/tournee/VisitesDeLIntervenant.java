package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.List;

/**
 * Port de lecture de l'horaire de la personne connectée (critère 6.4 du Devis, ADR-0050) : les occurrences
 * où elle est assignée, du premier au dernier jour, au calendrier de l'établissement. Implanté sur l'agenda
 * de la planification (ADR-0040); la tournée ne lit pas ses tables.
 */
@FunctionalInterface
public interface VisitesDeLIntervenant {

    List<VisiteDeTournee> visites(ContexteAutorisation contexte, LocalDate du, LocalDate au);
}
