package ca.vinaitsolution.telesoin.domain.evaluation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/**
 * Port du sel de pseudonymisation (Devis 16.10, 18.11; ADR-0101) : le sel en vigueur pour les extractions d'un
 * établissement.
 *
 * <p>Contrat commun, éprouvé par une suite de tests de contrat contre chaque implémentation : le sel rendu compte
 * au moins {@value SelDePseudonymisation#LONGUEUR_MINIMALE} caractères; tant qu'il n'est pas renouvelé, il est le
 * même à chaque demande — deux extractions successives se recoupent.
 */
public interface SelsDePseudonymisation {

    /** Le sel en vigueur pour cet établissement, créé au premier besoin s'il n'existe pas encore. */
    SelDePseudonymisation courant(IdentifiantEtablissement etablissement);
}
