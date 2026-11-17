package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** RG-103-3 — dépendance vers un module inconnu, ou cycle de dépendances. */
public class DependanceInvalide extends RegleMetierViolee {
    public DependanceInvalide(String message) {
        super(message);
    }
}
