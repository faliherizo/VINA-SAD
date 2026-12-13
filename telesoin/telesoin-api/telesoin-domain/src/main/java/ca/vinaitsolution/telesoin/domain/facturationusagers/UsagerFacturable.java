package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

/**
 * Un usager facturable d'un mois, compté une seule fois, et le type sous lequel il l'est (US-630, ADR-0250).
 *
 * <p>Il ne quitte jamais la couche application : la ligne d'un relevé porte un pseudonyme, jamais l'identifiant.
 *
 * @param basculeEnLongTerme vrai s'il est long terme ce mois-ci parce qu'un suivi court terme a dépassé trois mois
 */
public record UsagerFacturable(IdentifiantUsager usager, TypeDeSuivi type, boolean basculeEnLongTerme) {
}
