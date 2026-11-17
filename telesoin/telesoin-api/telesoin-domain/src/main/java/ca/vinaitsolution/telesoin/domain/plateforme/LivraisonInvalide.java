package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** FONC-S12 — version ou note de livraison mal formée : elle ne doit pas être servie. */
public class LivraisonInvalide extends RegleMetierViolee {
    public LivraisonInvalide(String message) {
        super(message);
    }
}
