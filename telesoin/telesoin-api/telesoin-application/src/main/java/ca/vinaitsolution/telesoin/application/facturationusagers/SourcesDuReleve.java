package ca.vinaitsolution.telesoin.application.facturationusagers;

import ca.vinaitsolution.telesoin.domain.cles.SelsDePseudonymisation;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotGrillesDePrix;
import ca.vinaitsolution.telesoin.domain.facturationusagers.DepotTypesDeSuivi;
import ca.vinaitsolution.telesoin.domain.facturationusagers.SuivisDuMois;
import ca.vinaitsolution.telesoin.domain.tenant.DepotContrats;

/**
 * Ce que lit le calcul d'un relevé (US-630, ADR-0250) : le contrat, la grille de prix, les suivis du mois, leur type
 * déclaré et le sel qui pseudonymise le détail.
 */
public record SourcesDuReleve(DepotContrats contrats, DepotGrillesDePrix grilles, SuivisDuMois suivis,
                              DepotTypesDeSuivi types, SelsDePseudonymisation sels) {
}
