package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;

/**
 * Aucun compte de l'établissement n'est lié à cette identité citoyenne (US-649, ADR-0264) : la liaison s'établit à
 * l'activation, jamais à la connexion. La personne est authentifiée chez le fournisseur : le lui dire ne révèle que ce
 * qui la concerne, et lui indique la voie, son lien d'invitation.
 */
public class IdentiteNumeriqueNonLiee extends AccesRefuse {

    public IdentiteNumeriqueNonLiee() {
        super("refus.domaine.identite.identite-numerique-non-liee",
                "Aucun compte de cet établissement n'est lié à cette identité numérique. Activez d'abord votre compte "
                + "avec le lien d'invitation reçu de votre équipe de soins, en choisissant « Activer avec l'identité "
                + "numérique ».");
    }
}
