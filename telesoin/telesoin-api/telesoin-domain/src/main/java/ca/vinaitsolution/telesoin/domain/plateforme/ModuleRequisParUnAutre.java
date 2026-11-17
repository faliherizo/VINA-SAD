package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** RG-104-2 — un module actif requiert celui qu'on veut désactiver. */
public class ModuleRequisParUnAutre extends RegleMetierViolee {
    public ModuleRequisParUnAutre(String message) {
        super(message);
    }
}
