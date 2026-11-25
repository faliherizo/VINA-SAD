package ca.vinaitsolution.telesoin.domain.billetterie;

import ca.vinaitsolution.telesoin.domain.incident.RespectDeLaCible;
import java.time.Duration;
import java.util.List;
import java.util.Optional;

/**
 * Le respect d'un délai du soutien sur un ensemble de demandes (Devis 13.8 : « délais de prise en charge et de
 * rétablissement »; ADR-0105) : combien ont tenu la cible, l'ont dépassée, courent encore ou n'en ont pas, et les
 * délais réels mesurés — moyen et plus long, en heures d'horloge.
 */
public record IndicateursDeDelai(long respectes, long depasses, long enCours, long sansCible,
                                 Optional<Duration> moyen, Optional<Duration> plusLong) {

    static IndicateursDeDelai de(List<Echeance> echeances) {
        List<Duration> reels = echeances.stream().flatMap(echeance -> echeance.delaiReel().stream()).toList();
        return new IndicateursDeDelai(compter(echeances, RespectDeLaCible.RESPECTEE),
                compter(echeances, RespectDeLaCible.DEPASSEE), compter(echeances, RespectDeLaCible.EN_COURS),
                compter(echeances, RespectDeLaCible.SANS_CIBLE),
                reels.isEmpty() ? Optional.empty()
                        : Optional.of(reels.stream().reduce(Duration.ZERO, Duration::plus).dividedBy(reels.size())),
                reels.stream().max(Duration::compareTo));
    }

    private static long compter(List<Echeance> echeances, RespectDeLaCible respect) {
        return echeances.stream().filter(echeance -> echeance.respect() == respect).count();
    }
}
