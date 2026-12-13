package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Port de transport d'un message d'invitation au portail vers un canal à distance (US-644, ADR-0244).
 *
 * <p>Contrat commun à toute implémentation, éprouvé par une même suite contre chacune :
 *
 * <ul>
 *   <li>{@link #canal()} est un canal à distance, et ne change pas;</li>
 *   <li>indisponible, elle ne tente rien et lève {@link CanalDeRemiseIndisponible};</li>
 *   <li>un transport qui échoue lève {@link RemiseNonAboutie}, sans citer le destinataire;</li>
 *   <li>le message transporté ne porte que sa part : le lien, ou le code, jamais les deux.</li>
 * </ul>
 */
public interface MessagerieDesInvitations {

    /** Le canal servi, déclaré par l'adaptateur et non déduit de la configuration. */
    CanalDeRemise canal();

    /** Vrai si un fournisseur est configuré : relais SMTP, opérateur de textos ou simulateur de démonstration. */
    boolean estDisponible();

    /**
     * Transporte le message.
     *
     * @throws CanalDeRemiseIndisponible si aucun fournisseur n'est configuré
     * @throws RemiseNonAboutie          si le fournisseur a refusé ou n'a pas répondu
     */
    void remettre(MessageDInvitation message);
}
