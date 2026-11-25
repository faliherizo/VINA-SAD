package ca.vinaitsolution.telesoin.domain.notification;

import java.util.List;
import java.util.Map;
import java.util.Optional;

/**
 * Port de relecture des reçus d'une passerelle de notifications (critère 6.5, ADR-0109). Comme le canal, il répond
 * sans lever pour un refus attendu : une passerelle injoignable ou qui refuse la requête rend un résultat vide, et
 * la relecture se reprend au passage suivant.
 */
@FunctionalInterface
public interface PasserelleDesRecus {

    /**
     * @return l'état de chaque ticket dont le reçu est prêt (un ticket absent n'est pas encore prêt), ou rien si la
     *         passerelle n'a pas pu répondre
     */
    Optional<Map<String, EtatDuRecu>> relire(List<String> tickets);
}
