package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Seule une représentation désignée par invitation, et encore en attente de l'activation, se lie au compte qui vient de s'ouvrir (US-646).
 */
public class RepresentationSansInvitationEnAttente extends RegleMetierViolee {

    public RepresentationSansInvitationEnAttente() {
        super("refus.domaine.usager.representation-sans-invitation-en-attente",
                "Cette représentation n'attend l'activation d'aucune invitation.");
    }
}
