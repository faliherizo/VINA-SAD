package ca.vinaitsolution.telesoin.domain.interfacage;

/**
 * Port de mesure des interfaces (critère 19.6, ADR-0063) : chaque traitement compte, par flux et par statut, pour que la
 * supervision alerte sur une erreur, un rejet ou une indisponibilité — sans attendre qu'on ouvre le tableau de suivi.
 */
public interface CompteurDesInterfaces {

    void compter(String flux, StatutDeMessage statut);

    /** Une réception impossible (journal indisponible) : rien n'est consigné, l'émetteur réémettra. */
    void indisponible(String flux, RuntimeException cause);

    /**
     * La panne d'un traitement : le message est consigné en erreur; la panne est comptée et décrite au journal
     * technique par sa nature et son lieu, jamais par son message, qui peut nommer un usager.
     */
    void panne(String flux, RuntimeException panne);
}
