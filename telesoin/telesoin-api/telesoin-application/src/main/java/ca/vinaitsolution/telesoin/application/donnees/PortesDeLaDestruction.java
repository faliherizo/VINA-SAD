package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.cles.EffacementCryptographique;
import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.EffacementDesContenus;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;

/**
 * Les ports de la destruction, reçus ensemble : le registre des instructions et l'effaceur, qui
 * n'agissent jamais l'un sans l'autre — l'effacement inscrit son journal au registre —, et les comptes
 * subsistants, relus dans la même unité pour constater qu'aucun compte effacé n'existe plus — et donc
 * que leurs sessions sont refusées — avant de l'inscrire. À la fin du contrat, l'effacement cryptographique détruit
 * ensuite la clé maîtresse de l'établissement (ADR-0060).
 */
public record PortesDeLaDestruction(DepotDestructions registre, EffaceurDeDonnees effaceur, ComptesSubsistants comptes,
                                    Hors hors) {

    /** Ce qui vit hors de la base : les contenus des pièces jointes et la clé de l'établissement (ADR-0060, 0061). */
    public record Hors(EffacementDesContenus contenus, EffacementCryptographique cles) {

        public static final Hors AUCUN = new Hors(EffacementDesContenus.AUCUN, EffacementCryptographique.AUCUN);
    }

    /** Sans contenu hors de la base ni service de clés : rien d'autre que la base à effacer. */
    public PortesDeLaDestruction(DepotDestructions registre, EffaceurDeDonnees effaceur, ComptesSubsistants comptes) {
        this(registre, effaceur, comptes, Hors.AUCUN);
    }
}
