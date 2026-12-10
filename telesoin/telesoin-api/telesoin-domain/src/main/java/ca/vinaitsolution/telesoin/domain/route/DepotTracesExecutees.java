package ca.vinaitsolution.telesoin.domain.route;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.time.LocalDate;
import java.util.List;

/**
 * Les tracés des routes exécutées (critère 6.6, ADR-0207, Liquibase 247), par intervenant et par jour, dans
 * l'établissement du contexte. Leur conservation est bornée : ils s'oublient au terme fixé par l'établissement.
 */
public interface DepotTracesExecutees {

    /**
     * Ajoute ces positions au tracé du jour de l'intervenant; une position déjà reçue au même instant ne s'ajoute pas
     * deux fois — l'appareil renvoie sans crainte un lot dont la réponse s'est perdue.
     *
     * @return le nombre de positions réellement ajoutées
     */
    int ajouter(ContexteAutorisation contexte, String intervenant, LocalDate jour, List<PositionDeTrace> positions);

    /** Le tracé du jour de l'intervenant, dans l'ordre des relevés; vide s'il n'y en a pas. */
    List<PositionDeTrace> de(ContexteAutorisation contexte, String intervenant, LocalDate jour);

    /**
     * Oublie les tracés des jours antérieurs à celui-ci, dans l'établissement du contexte.
     *
     * @return le nombre de positions oubliées
     */
    int oublierAvant(ContexteAutorisation contexte, LocalDate premierJourConserve);
}
