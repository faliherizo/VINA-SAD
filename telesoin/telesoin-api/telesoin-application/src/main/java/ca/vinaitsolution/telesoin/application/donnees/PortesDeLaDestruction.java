package ca.vinaitsolution.telesoin.application.donnees;

import ca.vinaitsolution.telesoin.domain.donnees.DepotDestructions;
import ca.vinaitsolution.telesoin.domain.donnees.EffaceurDeDonnees;

/**
 * Les deux ports de la destruction, reçus ensemble : le registre des instructions et l'effaceur, qui
 * n'agissent jamais l'un sans l'autre — l'effacement inscrit son journal au registre.
 */
public record PortesDeLaDestruction(DepotDestructions registre, EffaceurDeDonnees effaceur) {
}
