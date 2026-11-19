package ca.vinaitsolution.telesoin.infrastructure.securite;

import ca.vinaitsolution.telesoin.application.identite.CompteurDeTentatives;
import java.time.Clock;
import java.time.Duration;
import java.time.Instant;
import java.util.ArrayDeque;
import java.util.Deque;
import java.util.Map;
import java.util.Optional;
import java.util.concurrent.ConcurrentHashMap;

/**
 * Fenêtre glissante des tentatives, en mémoire de l'instance (devis 18.14; ADR-0025).
 *
 * <p><strong>Limite assumée :</strong> chaque instance compte pour elle-même. Derrière un
 * répartiteur à N instances, la limite effective est multipliée par N au pire; elle reste un frein
 * à la pulvérisation, et le verrouillage par compte — lui, en base — demeure la protection commune.
 * Un compteur partagé (Redis, table) en serait une autre implantation, sans rien changer à l'appelant.
 *
 * <p>La mémoire est bornée : les clés dont la fenêtre est vide sont oubliées au fil des passages,
 * faute de quoi une pulvérisation depuis des milliers d'adresses ferait grossir la carte sans fin.
 */
public class CompteurDeTentativesEnMemoire implements CompteurDeTentatives {

    private static final int CLES_AVANT_NETTOYAGE = 10_000;

    private final Clock horloge;
    private final Map<String, Deque<Instant>> tentatives = new ConcurrentHashMap<>();

    public CompteurDeTentativesEnMemoire(Clock horloge) {
        this.horloge = horloge;
    }

    @Override
    public Optional<Duration> consommer(String cle, int maximum, Duration fenetre) {
        Instant maintenant = horloge.instant();
        Instant debut = maintenant.minus(fenetre);
        if (tentatives.size() > CLES_AVANT_NETTOYAGE) {
            tentatives.values().removeIf(serie -> serie.isEmpty() || !serie.peekLast().isAfter(debut));
        }
        Deque<Instant> serie = tentatives.computeIfAbsent(cle, inconnue -> new ArrayDeque<>());
        synchronized (serie) {
            while (!serie.isEmpty() && !serie.peekFirst().isAfter(debut)) {
                serie.pollFirst();
            }
            if (serie.size() >= maximum) {
                return Optional.of(Duration.between(debut, serie.peekFirst()));
            }
            serie.addLast(maintenant);
            return Optional.empty();
        }
    }
}
