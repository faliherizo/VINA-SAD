package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** DYN-04 — un rôle d'établissement, ou son attribution, viole une règle. */
public class RoleInvalide extends RegleMetierViolee {
    public RoleInvalide(String message) {
        super(message);
    }
}
