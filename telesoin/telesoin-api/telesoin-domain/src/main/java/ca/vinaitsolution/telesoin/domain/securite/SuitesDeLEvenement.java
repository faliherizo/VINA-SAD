package ca.vinaitsolution.telesoin.domain.securite;

import java.util.Comparator;
import java.util.List;
import java.util.Optional;

/**
 * Ce qui a suivi l'ouverture d'un événement : le signalement, les inscriptions dans l'ordre où elles ont
 * été signées, et le rapport post-événement.
 *
 * @param signalement {@code null} tant que l'événement n'est pas signalé
 * @param rapport     {@code null} tant que le rapport n'est pas produit
 */
public record SuitesDeLEvenement(Signalement signalement, List<InscriptionAuRegistre> inscriptions,
                                 RapportPostEvenement rapport) {

    public SuitesDeLEvenement {
        inscriptions = (inscriptions == null ? List.<InscriptionAuRegistre>of() : inscriptions).stream()
                .sorted(Comparator.comparing(inscription -> inscription.signature().a()))
                .toList();
    }

    public static SuitesDeLEvenement aucune() {
        return new SuitesDeLEvenement(null, List.of(), null);
    }

    public Optional<Signalement> signalementEventuel() {
        return Optional.ofNullable(signalement);
    }

    public Optional<RapportPostEvenement> rapportEventuel() {
        return Optional.ofNullable(rapport);
    }
}
