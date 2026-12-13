package ca.vinaitsolution.telesoin.domain.facturationusagers;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Deux gestes de facturation simultanés visaient la même place — même version de grille, même rang d'avoir : un seul
 * l'a prise, l'autre est à reprendre sur l'état à jour (US-630, ADR-0250).
 */
public class EmissionConcurrente extends RegleMetierViolee {

    public EmissionConcurrente() {
        super("refus.domaine.facturationusagers.emission-concurrente",
                "Un autre geste vient d'être enregistré pour ce même établissement : rechargez puis recommencez.");
    }
}
