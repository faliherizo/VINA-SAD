package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * L'établissement a retiré de son référentiel le moyen de recueil « par la demande d'accès de l'usager » (US-650) :
 * l'accord coché ne peut pas être consigné avec sa vraie source, et la demande attend.
 */
public class MoyenDeLaDemandeAbsent extends RegleMetierViolee {

    public MoyenDeLaDemandeAbsent() {
        super("refus.application.usager.moyen-de-la-demande-absent",
                "Le moyen de recueil « par la demande d'accès de l'usager » est retiré du référentiel de votre "
                        + "établissement : rétablissez-le pour accepter les demandes d'accès.");
    }
}
