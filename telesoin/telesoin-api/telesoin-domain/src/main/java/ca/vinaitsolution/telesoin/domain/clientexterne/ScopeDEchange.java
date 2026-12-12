package ca.vinaitsolution.telesoin.domain.clientexterne;

import java.util.Arrays;
import java.util.Optional;

/**
 * Ce qu'un système partenaire peut faire par l'API d'échange externe (critères 8.4 et 19.2 du Devis, ADR-0096).
 *
 * <p>Un jeton n'ouvre une adresse que s'il porte son scope <em>et</em> que l'établissement l'a accordé au client :
 * l'émetteur dit ce que le client demande, l'établissement ce qu'il admet. Les codes sont ceux que l'émetteur inscrit
 * dans la revendication {@code scope}; ils ne changent pas d'une version de l'API à l'autre.
 */
public enum ScopeDEchange {

    DEMANDES_LIRE("telesoin.demandes.lire", "Lire les demandes orientées, les mandats, les services déclarés et les "
            + "pièces déposées"),
    DEMANDES_REPONDRE("telesoin.demandes.repondre", "Accepter, refuser et commenter les demandes orientées"),
    MANDATS_ECHANGER("telesoin.mandats.echanger", "Écrire à l'établissement sur un mandat en cours"),
    SERVICES_DECLARER("telesoin.services.declarer", "Déclarer les services rendus sous mandat"),
    PIECES_DEPOSER("telesoin.pieces.deposer", "Déposer une pièce sur un mandat en cours (en quarantaine)"),
    /*
     * Critère 17.6 (addenda no 3; ADR-0231) : un système de l'organisme relève chaque jour les horaires de
     * l'établissement entier. Ce scope n'ouvre rien d'autre, et rien d'autre ne l'ouvre.
     */
    HORAIRES_RELEVER("telesoin.horaires.relever", "Relever les horaires de rendez-vous en vigueur et planifiés "
            + "(affectations, dates, heures, adresses, tâches)");

    private final String code;
    private final String libelle;

    ScopeDEchange(String code, String libelle) {
        this.code = code;
        this.libelle = libelle;
    }

    public String code() {
        return code;
    }

    public String libelle() {
        return libelle;
    }

    /** Le scope de ce code, s'il en est un; un code inconnu n'ouvre rien. */
    public static Optional<ScopeDEchange> deCode(String code) {
        return Arrays.stream(values()).filter(scope -> scope.code.equals(code)).findFirst();
    }
}
