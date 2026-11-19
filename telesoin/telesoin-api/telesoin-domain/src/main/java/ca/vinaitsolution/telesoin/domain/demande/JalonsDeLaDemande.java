package ca.vinaitsolution.telesoin.domain.demande;

import java.time.Duration;
import java.time.Instant;
import java.util.Comparator;
import java.util.List;
import java.util.Optional;
import java.util.function.Predicate;

/**
 * Les quatre jalons du critère 2.3, lus dans l'historique d'une demande : réception, première
 * assignation à un intervenant, première intervention, première prise en charge.
 *
 * <p>Le <em>premier</em> de chaque : une demande réassignée, suspendue puis reprise n'a été assignée et
 * prise en charge qu'une fois au sens du délai — c'est l'attente de l'usager qui se mesure. Le rapport
 * des délais applique la même règle en base (DepotRapports).
 */
public record JalonsDeLaDemande(Instant reception, Optional<Instant> assignation,
                                Optional<Instant> premiereIntervention, Optional<Instant> priseEnCharge) {

    public static JalonsDeLaDemande de(Instant reception, List<EvenementDeDemande> historique) {
        return new JalonsDeLaDemande(reception, premier(historique, EvenementDeDemande::estUneAssignation),
                premier(historique, evenement -> evenement.nature() == EvenementDeDemande.Nature.PREMIERE_INTERVENTION),
                premier(historique, EvenementDeDemande::estUnePriseEnCharge));
    }

    private static Optional<Instant> premier(List<EvenementDeDemande> historique,
                                             Predicate<EvenementDeDemande> jalon) {
        return historique.stream().filter(jalon).map(EvenementDeDemande::survenueA).min(Comparator.naturalOrder());
    }

    /** Délai entre la réception et un jalon atteint; vide s'il ne l'est pas encore. */
    public static Optional<Duration> depuisLaReception(Instant reception, Optional<Instant> jalon) {
        return jalon.map(atteint -> Duration.between(reception, atteint));
    }
}
