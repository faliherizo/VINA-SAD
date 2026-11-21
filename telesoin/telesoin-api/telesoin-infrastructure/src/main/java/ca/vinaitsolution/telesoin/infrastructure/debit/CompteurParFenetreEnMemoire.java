package ca.vinaitsolution.telesoin.infrastructure.debit;

import ca.vinaitsolution.telesoin.application.debit.CompteurParFenetre;
import ca.vinaitsolution.telesoin.domain.debit.FenetreDeQuota;
import java.time.Instant;
import java.util.Iterator;
import java.util.Map;
import java.util.concurrent.ConcurrentHashMap;
import java.util.concurrent.atomic.AtomicLong;

/**
 * Compteur de quotas propre à une instance (ADR-0049) : pour le poste de développement et les essais,
 * où une écriture en base à chaque requête ralentirait des centaines d'essais pour rien.
 *
 * <p><strong>Limite assumée :</strong> derrière un répartiteur à N instances, chaque instance compte
 * pour elle-même et la limite effective est multipliée par N. La production retient le compteur
 * partagé ({@code telesoin.debit.compteur=partage}, valeur par défaut).
 */
public class CompteurParFenetreEnMemoire implements CompteurParFenetre {

    private record CleDeFenetre(String cle, Instant debut) {
    }

    private record Tranche(Instant fin, AtomicLong nombre) {
    }

    private final Map<CleDeFenetre, Tranche> tranches = new ConcurrentHashMap<>();

    @Override
    public long incrementer(String cle, FenetreDeQuota fenetre) {
        return tranches.computeIfAbsent(new CleDeFenetre(cle, fenetre.debut()),
                        nouvelle -> new Tranche(fenetre.fin(), new AtomicLong()))
                .nombre().incrementAndGet();
    }

    @Override
    public int oublierLesFenetresCloses(Instant avant) {
        int oubliees = 0;
        Iterator<Tranche> parcours = tranches.values().iterator();
        while (parcours.hasNext()) {
            if (!parcours.next().fin().isAfter(avant)) {
                parcours.remove();
                oubliees++;
            }
        }
        return oubliees;
    }
}
