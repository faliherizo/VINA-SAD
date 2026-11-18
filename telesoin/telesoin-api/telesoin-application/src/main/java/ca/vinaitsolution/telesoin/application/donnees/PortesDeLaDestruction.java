package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;

/**
 * Les ports de la destruction, reçus ensemble : le registre des instructions et l'effaceur, qui
 * n'agissent jamais l'un sans l'autre — l'effacement inscrit son journal au registre —, et les comptes
 * en vigueur, relus dans la même unité pour constater que les sessions des comptes effacés sont
 * refusées avant de l'inscrire.
 */
public record PortesDeLaDestruction(DepotDestructions registre, EffaceurDeDonnees effaceur, ComptesEnVigueur comptes) {
}
