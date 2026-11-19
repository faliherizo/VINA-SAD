package ca.vinaitsolution.telesoin.domain.demande;

/**
 * Clés des référentiels que déclare le module des demandes de services (ADR-0004, ADR-0029).
 *
 * <p>La priorité et la provenance sont des <strong>listes</strong> de l'établissement : il en ajoute,
 * en renomme, en désactive sans livraison. Le code ne lit jamais le code d'une valeur, seulement ses
 * attributs : le rang ordonne la file, « urgente » la range parmi les urgences.
 */
public final class ReferentielsDesDemandes {

    /** Priorités d'une demande ou d'une inscription en liste d'attente. */
    public static final String PRIORITE = "priorite-de-demande";

    /** Provenances d'une demande : qui l'adresse au soutien à domicile. */
    public static final String PROVENANCE = "provenance-de-demande";

    /** Attribut entier de la priorité : 1 passe avant 2. */
    public static final String RANG = "rang";

    /** Attribut booléen de la priorité : la demande paraît parmi les urgentes de la file. */
    public static final String URGENTE = "urgente";

    private ReferentielsDesDemandes() {
    }
}
