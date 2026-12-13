package ca.vinaitsolution.telesoin.domain.usager;

/**
 * Comment une part de l'invitation au portail parvient à la personne invitée (US-644, ADR-0244) : le lien
 * d'activation, ou le code de remise. Deux canaux voyagent à distance, par des infrastructures tierces lisibles sur un
 * écran verrouillé; deux se remettent en main propre, par le personnel.
 */
public enum CanalDeRemise {

    /** Au courriel inscrit à la fiche, jamais à une adresse saisie au moment de l'envoi. */
    COURRIEL(true),

    /** Au téléphone inscrit à la fiche, par le fournisseur de textos de l'organisme. */
    TEXTO(true),

    /** Une lettre imprimée par le personnel et remise en main propre ou postée. */
    LETTRE(false),

    /** Affiché une seule fois à l'écran du personnel : code dicté, code QR lu par l'appareil de l'usager. */
    EN_PERSONNE(false);

    private final boolean aDistance;

    CanalDeRemise(boolean aDistance) {
        this.aDistance = aDistance;
    }

    /** Vrai si la part voyage par un tiers (relais de courriel, opérateur de textos) sans passer par le personnel. */
    public boolean estADistance() {
        return aDistance;
    }
}
