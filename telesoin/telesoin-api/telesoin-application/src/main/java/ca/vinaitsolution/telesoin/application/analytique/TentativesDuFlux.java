package ca.vinaitsolution.telesoin.application.analytique;

import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Freine qui essaie des mots de passe sur le flux analytique (critère 11.3, ADR-0098; devis 18.14).
 *
 * <p>Le flux s'authentifie par la base, qui ne verrouille rien : sans ce frein, le flux deviendrait un banc d'essai
 * de mots de passe. Après {@value #ECHECS_ADMIS} échecs pour un même compte dans la fenêtre, il est refusé sans
 * interroger la base jusqu'à la fin de la fenêtre. L'état vit dans l'instance : une instance redémarrée oublie, ce
 * qui ne rouvre qu'une fenêtre — la longueur des mots de passe générés fait le reste.
 */
public class TentativesDuFlux {

    static final int ECHECS_ADMIS = 5;
    static final Duration FENETRE = Duration.ofMinutes(15);

    private final Clock horloge;
    private final Map<String, Deque<Instant>> echecs = new ConcurrentHashMap<>();

    public TentativesDuFlux(Clock horloge) {
        this.horloge = horloge;
    }

    /** L'attente restante si ce compte est freiné, vide sinon. */
    public Optional<Duration> attente(String compte) {
        Deque<Instant> recents = recents(compte);
        synchronized (recents) {
            if (recents.size() < ECHECS_ADMIS) {
                return Optional.empty();
            }
            return Optional.of(Duration.between(horloge.instant(), recents.peekFirst().plus(FENETRE)));
        }
    }

    public void echec(String compte) {
        Deque<Instant> recents = recents(compte);
        synchronized (recents) {
            recents.addLast(horloge.instant());
        }
    }

    public void reussite(String compte) {
        echecs.remove(compte);
    }

    private Deque<Instant> recents(String compte) {
        Deque<Instant> recents = echecs.computeIfAbsent(compte, cle -> new ArrayDeque<>());
        Instant limite = horloge.instant().minus(FENETRE);
        synchronized (recents) {
            while (!recents.isEmpty() && !recents.peekFirst().isAfter(limite)) {
                recents.removeFirst();
            }
        }
        return recents;
    }
}
