package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.Optional;
import java.util.UUID;

/**
 * Les saisies de terrain en conflit et leurs décisions de réconciliation (critère 6.9 du Devis, ADR-0084), en
 * ajout seul : une décision s'inscrit une fois par saisie, et la saisie reste telle qu'elle a été reçue.
 */
public interface DepotConflitsDeTerrain {

    /** Le conflit dont cette tâche de réconciliation est née, dans cet établissement seulement. */
    Optional<ConflitDeTerrain> deLaTache(IdentifiantEtablissement etablissement, UUID tache);

    /**
     * Inscrit la décision.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee si une décision l'a devancée
     */
    void decider(DecisionDeReconciliation decision);
}
