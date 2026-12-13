package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.AccesRefuse;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;

/**
 * Qui lit le détail d'un relevé de facturation des usagers (US-630, ADR-0250) : l'établissement seul, sous
 * pseudonyme. L'exploitation de la plateforme ne voit que des totaux, même si son compte porte aussi un rôle
 * d'établissement — minimisation des renseignements (Loi 5) : VINA n'a pas à savoir qui est suivi.
 */
public final class AccesAuDetailDeLaFacturation {

    /** La permission du contrôle de la facturation par l'établissement. */
    public static final String PERMISSION = "plateforme.facturation-des-usagers.consulter";

    private AccesAuDetailDeLaFacturation() {
    }

    /**
     * Deux refus, dans cet ordre : l'exploitation de la plateforme, quelle que soit sa permission, puis toute personne
     * sans la permission du contrôle.
     */
    public static void exiger(ContexteAutorisation contexte) {
        if (contexte.possede(Role.ROLE_TS_SUPER_ADMIN)) {
            throw new AccesRefuse("refus.domaine.facturationusagers.exploitation-sans-detail",
                    "L'exploitation de la plateforme ne voit que les totaux : le détail de la facturation, même "
                            + "pseudonymisé, est réservé à l'établissement.");
        }
        contexte.exigerPermission(PERMISSION, Role.ROLE_TS_ADMINISTRATION);
    }
}
