package ca.vinaitsolution.telesoin.domain.journal;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Page;
import ca.vinaitsolution.telesoin.domain.partage.Pagination;
import java.time.Instant;
import java.util.List;
import java.util.Map;

/**
 * Port du journal d'utilisation.
 *
 * <p>Les agrégations sont exécutées en base : ramener 1,7 million de lignes en mémoire pour les
 * compter reviendrait à faire tomber le serveur au moment où l'équipe d'évaluation en a besoin.
 */
public interface DepotJournal {

    /**
     * Consigne un acte. Ne doit jamais faire échouer l'acte observé : une écriture de journal en
     * défaut se signale en erreur technique, elle ne se propage pas à l'intervenant.
     */
    void consigner(EntreeJournal entree);

    /**
     * Auteurs ayant réalisé au moins un acte clinique abouti sur la période.
     *
     * <p>C'est la définition de l'« intervenant actif » donnée en réponse à la question 9 de l'avis,
     * dont la période est un paramètre pour qu'elle reste recalculable si l'équipe d'évaluation en
     * retient une autre.
     */
    long compterAuteursActifs(ContexteAutorisation contexte, Instant depuis, Instant jusqua);

    /** Répartition des actes par type sur la période — révèle ce que l'équipe fait réellement. */
    Map<ActeJournalise, Long> repartitionParActe(ContexteAutorisation contexte, Instant depuis,
                                                 Instant jusqua);

    /** Nombre d'actes par auteur, du plus actif au moins actif. */
    List<CompteurAuteur> actesParAuteur(ContexteAutorisation contexte, Instant depuis, Instant jusqua,
                                        int limite);

    Page<EntreeJournal> consulter(ContexteAutorisation contexte, Instant depuis, Instant jusqua,
                                  Pagination pagination);

    record CompteurAuteur(String auteur, long actesCliniques, long actesTotaux) {
    }
}
