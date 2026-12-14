package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import java.time.Instant;
import org.springframework.transaction.PlatformTransactionManager;

/**
 * Compteur de quotas partagé par toutes les instances de l'API, en base (Devis 17.5, 19.2; ADR-0049), en JPQL portable
 * (US-609-h13, ADR-0267).
 *
 * <p>{@link IncrementSousConcurrence} : {@code update … set nombre = nombre + 1} pose le verrou de la ligne de la fenêtre,
 * et la lecture qui suit, dans la même transaction, rend la valeur que cet incrément a écrite. Deux instances qui
 * comptent au même instant pour le même client s'attendent sur ce verrou et obtiennent 1 et 2, jamais 1 et 1. Une
 * fenêtre absente s'ouvre à 1 ({@code on conflict do nothing}); si une autre instance l'ouvre au même instant,
 * l'incrément se rejoue sur la ligne gagnante.
 */
public class CompteurParFenetreJpa implements CompteurParFenetre {

    private final CompteurDeDebitRepository compteurs;
    private final IncrementSousConcurrence increment;

    public CompteurParFenetreJpa(CompteurDeDebitRepository compteurs, PlatformTransactionManager transactions) {
        this.compteurs = compteurs;
        this.increment = new IncrementSousConcurrence(transactions);
    }

    @Override
    public long incrementer(String cle, FenetreDeQuota fenetre) {
        return increment.executer(() -> compteurs.incrementer(cle, fenetre.debut()),
                () -> compteurs.nombre(cle, fenetre.debut()),
                () -> compteurs.ouvrir(cle, fenetre.debut(), fenetre.fin()));
    }

    @Override
    public int oublierLesFenetresCloses(Instant avant) {
        return compteurs.deleteFenetresCloses(avant);
    }
}
