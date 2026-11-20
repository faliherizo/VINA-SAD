package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;

/**
 * Port de lecture des listes de la saisie hors ligne (ADR-0050), lues par les référentiels des services rendus
 * et par la règle de consignation de la personne.
 */
@FunctionalInterface
public interface ListesDeTerrain {

    ListesDeSaisie listes(ContexteAutorisation contexte);
}
