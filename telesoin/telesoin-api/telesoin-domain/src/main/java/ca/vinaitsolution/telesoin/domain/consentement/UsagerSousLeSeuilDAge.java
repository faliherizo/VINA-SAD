package ca.vinaitsolution.telesoin.domain.consentement;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * L'usager n'a pas atteint le seuil d'âge de l'établissement (US-646, ADR-0263; CCQ art. 14) : il n'a pas son propre
 * compte du portail. Le titulaire de l'autorité parentale ou le tuteur est invité comme représentant.
 */
public class UsagerSousLeSeuilDAge extends RegleMetierViolee {

    public UsagerSousLeSeuilDAge(SeuilDAge seuil) {
        super("refus.domaine.consentement.usager-sous-le-seuil-d-age",
                "L'usager n'a pas {{seuil}} ans : il n'a pas son propre compte. Invitez le titulaire de l'autorité "
                        + "parentale ou le tuteur comme représentant.",
                ParametreDeRefus.texte("seuil", Integer.toString(seuil.ans())));
    }
}
