package ca.vinaitsolution.telesoin.application.analytique;

import ca.vinaitsolution.telesoin.domain.analytique.ActivationsAnalytiques;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;

/**
 * Les droits communs au constructeur de rapports et aux tableaux de bord (critère 11.3, ADR-0098 et ADR-0139) : la
 * permission de construire, puis l'activation par l'établissement. Un seul endroit, pour qu'un tableau de bord ne
 * s'ouvre jamais à qui le constructeur reste fermé.
 */
final class DroitsDuConstructeur {

    static final String PARTAGER = "rapports.vues.partager";

    private DroitsDuConstructeur() {
    }

    static void exiger(ContexteAutorisation contexte, ActivationsAnalytiques activations) {
        contexte.exigerPermission(ConstruireDesRapportsAnalytiques.PERMISSION, Role.ROLE_TS_PILOTAGE,
                Role.ROLE_TS_EXTRACTION);
        activations.de(contexte.etablissement()).exigerLeConstructeur();
    }

    static void exigerLePartage(ContexteAutorisation contexte) {
        contexte.exigerPermission(PARTAGER, Role.ROLE_TS_PILOTAGE);
    }
}
