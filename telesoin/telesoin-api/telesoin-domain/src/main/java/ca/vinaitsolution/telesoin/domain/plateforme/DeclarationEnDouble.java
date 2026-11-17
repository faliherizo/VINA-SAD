package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/** RG-103-2 — deux déclarations revendiquent la même clé ou le même contexte métier. */
public class DeclarationEnDouble extends RegleMetierViolee {
    public DeclarationEnDouble(String message) {
        super(message);
    }
}
