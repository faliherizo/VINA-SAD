package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.cles.EffacementCryptographique;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;

/**
 * Les ports de la destruction, reçus ensemble : le registre des instructions et l'effaceur, qui
 * n'agissent jamais l'un sans l'autre — l'effacement inscrit son journal au registre —, et les comptes
 * subsistants, relus dans la même unité pour constater qu'aucun compte effacé n'existe plus — et donc
 * que leurs sessions sont refusées — avant de l'inscrire. À la fin du contrat, l'effacement cryptographique détruit
 * ensuite la clé maîtresse de l'établissement (ADR-0060).
 */
public record PortesDeLaDestruction(DepotDestructions registre, EffaceurDeDonnees effaceur, ComptesSubsistants comptes,
                                    EffacementCryptographique cles) {

    /** Sans service de clés : rien n'est chiffré par établissement, rien n'est à effacer cryptographiquement. */
    public PortesDeLaDestruction(DepotDestructions registre, EffaceurDeDonnees effaceur, ComptesSubsistants comptes) {
        this(registre, effaceur, comptes, EffacementCryptographique.AUCUN);
    }
}
