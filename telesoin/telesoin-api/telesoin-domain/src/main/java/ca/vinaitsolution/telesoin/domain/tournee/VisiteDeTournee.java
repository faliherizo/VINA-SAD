package ca.vinaitsolution.telesoin.domain.tournee;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;
import java.util.UUID;

/**
 * Une occurrence de l'horaire de l'intervenant, telle que la tournée l'emporte (critère 6.4 du Devis,
 * ADR-0050) : heures locales de l'établissement et libellés résolus, rien de plus.
 */
public record VisiteDeTournee(UUID occurrence, LocalDate jour, Horaire horaire, Prestation prestation,
                              Optional<IdentifiantUsager> usager, boolean annulee) {

    /** Début et fin, en heures locales (« 09:00 »). */
    public record Horaire(String debut, String fin) {
    }

    /** Mode (domicile, téléphone…), service et lieu, en clair. */
    public record Prestation(String mode, String service, String lieu) {
    }

    public VisiteDeTournee {
        if (occurrence == null || jour == null || horaire == null || prestation == null) {
            throw new RegleMetierViolee("refus.domaine.tournee.visite-tournee-occurrence-jour-horaire-prestation",
                    "Une visite de la tournée a son occurrence, son jour, son horaire et sa "
                    + "prestation.");
        }
        usager = usager == null ? Optional.empty() : usager;
    }
}
