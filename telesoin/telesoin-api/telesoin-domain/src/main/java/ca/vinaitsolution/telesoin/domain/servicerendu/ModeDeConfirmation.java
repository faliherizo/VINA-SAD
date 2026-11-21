package ca.vinaitsolution.telesoin.domain.servicerendu;

/**
 * Les mécanismes de confirmation d'un service (critère 7.6, ADR-0043). Énumération technique : chacun est
 * une stratégie codée — qui peut l'employer, sur quelle occurrence, avec quelle preuve. L'établissement
 * choisit lesquels il offre (paramètre du module) et à quels profils, par les permissions de leurs rôles.
 *
 * <p>Trois mécanismes sont livrés : l'intervenant, la saisie administrative et, depuis le lot I (critère 8.5,
 * ADR-0047), le partenaire sous mandat. La question 7.6 du Devis (signature de l'usager, géolocalisation,
 * appel) reste ouverte, et aucun autre n'est inventé d'ici là.
 */
public enum ModeDeConfirmation {

    /** L'intervenant qui a rendu le service le confirme lui-même, sur une occurrence où il est assigné. */
    PAR_L_INTERVENANT("confirmationParLIntervenant", false),
    /**
     * Une personne de l'administration le saisit a posteriori, d'après une pièce qu'elle cite (feuille de
     * route, appel de l'intervenant) : la provenance est obligatoire.
     */
    SAISIE_ADMINISTRATIVE("saisieAdministrative", true),
    /**
     * Le partenaire confirme le service qu'il a rendu sous un mandat en cours (critère 8.5, ADR-0047), depuis
     * son portail : sur une occurrence issue de la demande qui lui est confiée, et si son type le permet.
     */
    PAR_LE_PARTENAIRE("confirmationParLePartenaire", false);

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
