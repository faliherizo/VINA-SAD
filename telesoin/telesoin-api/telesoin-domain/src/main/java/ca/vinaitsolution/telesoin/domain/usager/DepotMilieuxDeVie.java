package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/**
 * Port des milieux de vie déclarés (addenda 1, Q15; ADR-0172), en ajout seul, toujours lus dans l'établissement du
 * contexte.
 */
public interface DepotMilieuxDeVie {

    void declarer(MilieuDeVie milieu);

    /** Toutes les déclarations de l'usager, remplacées comprises, dans n'importe quel ordre. */
    List<MilieuDeVie> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);
}
