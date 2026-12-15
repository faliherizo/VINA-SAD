package ca.vinaitsolution.telesoin.domain.plateforme.vhp;

/**
 * Port : l'état du module SAD pour un tenant, au dire de la plateforme VHP (US-639, écart G-1).
 *
 * <p>Contrat : ne lève jamais pour une panne. Plateforme injoignable, jeton refusé ou réponse illisible se disent
 * {@link EtatDuModuleVhp#INVERIFIABLE}, que l'appelant refuse : un oubli de traitement d'erreur n'ouvre ainsi rien.
 */
@FunctionalInterface
public interface EtatDesModulesVhp {

    EtatDuModuleVhp etat(LocataireVhp locataire);
}
