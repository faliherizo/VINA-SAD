package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * Les mécanismes de confirmation d'un service (critère 7.6, ADR-0043). Énumération technique : chacun est
 * une stratégie codée — qui peut l'employer, sur quelle occurrence, avec quelle preuve. L'établissement
 * choisit lesquels il offre (paramètre du module) et à quels profils, par les permissions de leurs rôles.
 *
 * <p>Seuls deux mécanismes sont livrés : la question 7.6 du Devis (signature de l'usager, géolocalisation,
 * appel, portail partenaire) reste ouverte, et aucun n'est inventé d'ici là.
 */
public enum ModeDeConfirmation {

    /** L'intervenant qui a rendu le service le confirme lui-même, sur une occurrence où il est assigné. */
    PAR_L_INTERVENANT("confirmationParLIntervenant", false),
    /**
     * Une personne de l'administration le saisit a posteriori, d'après une pièce qu'elle cite (feuille de
     * route, appel de l'intervenant) : la provenance est obligatoire.
     */
    SAISIE_ADMINISTRATIVE("saisieAdministrative", true);

    private final String parametre;
    private final boolean exigeUneProvenance;

    ModeDeConfirmation(String parametre, boolean exigeUneProvenance) {
        this.parametre = parametre;
        this.exigeUneProvenance = exigeUneProvenance;
    }

    /** Clé du paramètre booléen de module qui offre ce mécanisme dans l'établissement. */
    public String parametre() {
        return parametre;
    }

    public boolean exigeUneProvenance() {
        return exigeUneProvenance;
    }
}
