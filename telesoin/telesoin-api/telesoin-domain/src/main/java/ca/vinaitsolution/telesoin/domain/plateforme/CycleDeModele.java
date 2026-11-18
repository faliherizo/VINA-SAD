package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.cyclevie.DefinitionDeCycleDeVie;

/**
 * Le cycle de vie qu'un établissement pilote a configuré pour un objet (DYN-06, DYN-08) : le contenu
 * de sa version en vigueur, que l'application publiera, validée, dans l'établissement cible.
 */
public record CycleDeModele(String objet, DefinitionDeCycleDeVie.Contenu contenu) {
}
