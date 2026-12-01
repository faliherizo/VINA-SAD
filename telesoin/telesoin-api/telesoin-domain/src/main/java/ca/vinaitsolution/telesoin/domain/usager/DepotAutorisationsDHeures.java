package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.List;

/**
 * Port des heures autorisées en allocation directe (addenda 1, Q27; ADR-0174), en ajout seul, toujours lues dans
 * l'établissement du contexte. Il n'y a ni lecture ni écriture d'heures effectuées : elles restent au Centre de
 * traitement du CES/AAD.
 */
public interface DepotAutorisationsDHeures {

    /**
     * Inscrit l'autorisation. Une autorisation ne se remplace qu'une fois : l'implémentation refuse, par
     * {@link ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee}, une seconde autorisation qui en remplacerait
     * une déjà remplacée.
     */
    void autoriser(AutorisationDHeures autorisation);

    /** Toutes les autorisations de l'usager, remplacées comprises, dans n'importe quel ordre. */
    List<AutorisationDHeures> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager);
}
