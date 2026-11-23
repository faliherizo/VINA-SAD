package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Duration;
import java.time.Instant;
import java.time.LocalDate;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.Set;

/**
 * Ce que la plateforme sait d'un prestataire sur la période d'une facture (critère 9.1, ADR-0067) : les usagers par
 * NAM, les services par code, ce que couvrent ses ententes et leurs tarifs, ce qu'autorisent ses mandats, ce qui a été
 * réalisé, et ce qui a déjà été facturé.
 */
public record FaitsDuPrestataire(Map<String, IdentifiantUsager> usagers, Map<String, IdentifiantValeur> services,
                                 List<Couverture> couvertures, List<Tarif> tarifs, List<Autorisation> autorisations,
                                 List<Realise> realises, Set<String> dejaFactures) {

    /** Un service qu'une entente en vigueur couvre, sur sa période. */
    public record Couverture(IdentifiantValeur service, LocalDate du, Optional<LocalDate> au) {

        boolean couvre(IdentifiantValeur leService, LocalDate jour) {
            return service.equals(leService) && !jour.isBefore(du) && au.filter(jour::isAfter).isEmpty();
        }
    }

    /** Un mandat confié au prestataire : l'usager, le service, de sa confiance à sa fin. */
    public record Autorisation(IdentifiantUsager usager, IdentifiantValeur service, Instant du, Optional<Instant> au) {
    }

    /** Un service réalisé : l'usager, le service, le jour, la durée. */
    public record Realise(IdentifiantUsager usager, IdentifiantValeur service, LocalDate jour, Duration duree) {
    }

    public FaitsDuPrestataire {
        usagers = Map.copyOf(usagers);
        services = Map.copyOf(services);
        couvertures = List.copyOf(couvertures);
        tarifs = List.copyOf(tarifs);
        autorisations = List.copyOf(autorisations);
        realises = List.copyOf(realises);
        dejaFactures = Set.copyOf(dejaFactures);
    }
}
