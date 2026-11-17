package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Contrat 10.26 (ADR-0016) — un module d'intelligence artificielle ne s'active pas sans autorisation
 * écrite de l'organisme en vigueur à la date d'effet.
 */
public class AutorisationIaRequise extends RegleMetierViolee {
    public AutorisationIaRequise(String message) {
        super(message);
    }
}
