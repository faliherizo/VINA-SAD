package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.incident.RespectDeLaCible;
import java.time.Duration;
import java.time.Instant;
import java.util.Optional;

/**
 * Un délai du soutien au regard de sa cible (Contrat 10.19.03; ADR-0105) : l'échéance, si une cible est fixée,
 * l'instant où le geste attendu a eu lieu, s'il a eu lieu, et le jugement qui s'en déduit à l'instant de la question.
 *
 * @param depuis   le point de départ du délai : réception pour la réponse, prise en charge pour la résolution
 * @param limite   vide si aucune cible n'est fixée, ou si le délai n'a pas encore commencé à courir
 * @param atteinte l'instant de la prise en charge ou de la résolution; vide tant qu'elle n'a pas eu lieu
 */
public record Echeance(Optional<Instant> depuis, Optional<Instant> limite, Optional<Instant> atteinte,
                       RespectDeLaCible respect) {

    static Echeance evaluer(Optional<Instant> depuis, Optional<Instant> limite, Optional<Instant> atteinte,
                            Instant maintenant) {
        return new Echeance(depuis, limite, atteinte, juger(limite, atteinte, maintenant));
    }

    private static RespectDeLaCible juger(Optional<Instant> limite, Optional<Instant> atteinte, Instant maintenant) {
        if (limite.isEmpty()) {
            return RespectDeLaCible.SANS_CIBLE;
        }
        Instant mesure = atteinte.orElse(maintenant);
        if (mesure.isAfter(limite.get())) {
            return RespectDeLaCible.DEPASSEE;
        }
        return atteinte.isPresent() ? RespectDeLaCible.RESPECTEE : RespectDeLaCible.EN_COURS;
    }

    /** Le délai réel, en heures d'horloge, du départ au geste; vide tant que l'un ou l'autre manque. */
    public Optional<Duration> delaiReel() {
        return depuis.flatMap(debut -> atteinte.map(fin -> Duration.between(debut, fin)));
    }
}
