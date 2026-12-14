package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Une inaptitude est consignée à la fiche de l'usager (US-646, ADR-0263) : il n'a pas de compte du portail. Son
 * représentant reçoit le sien, assorti d'un consentement de portée « représentation ».
 */
public class UsagerInapte extends RegleMetierViolee {

    public UsagerInapte() {
        super("refus.domaine.consentement.usager-inapte",
                "Une inaptitude est consignée à la fiche : l'usager n'est pas invité au portail. Invitez son "
                        + "représentant.");
    }
}
