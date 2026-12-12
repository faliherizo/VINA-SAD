package ca.vinaitsolution.telesoin.application.usager;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;

/**
 * Port : l'usager a-t-il consenti à l'usage du portail (critère 16.18, ADR-0028)? L'invitation de l'usager l'exige
 * (US-642, ADR-0244).
 */
@FunctionalInterface
public interface ConsentementAuPortail {

    /** Refuse, motif en clair, si la finalité « portail » n'est pas accordée à cet usager. */
    void exigerAccorde(IdentifiantEtablissement etablissement, IdentifiantUsager usager);
}
