package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Contrat 10.26 (ADR-0016) — un module d'intelligence artificielle ne s'active pas sans autorisation
 * écrite de l'organisme en vigueur à la date d'effet.
 */
public class AutorisationIaRequise extends RegleMetierViolee {
    /** Un refus traduisible (critère 1.2, ADR-0123) : sa clé, son gabarit français et les données citées. */
    public AutorisationIaRequise(String cle, String gabarit, ParametreDeRefus... parametres) {
        super(cle, gabarit, parametres);
    }
}
