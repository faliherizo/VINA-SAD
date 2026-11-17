package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** RG-104-1 — une dépendance du module n'est pas active à la date d'effet. */
public class DependanceInactive extends RegleMetierViolee {
    public DependanceInactive(String message) {
        super(message);
    }
}
