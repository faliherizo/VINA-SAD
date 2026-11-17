package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** RG-104-8 — un module socle est toujours actif : il ne s'active ni ne se désactive. */
public class ModuleSocle extends RegleMetierViolee {
    public ModuleSocle(String message) {
        super(message);
    }
}
