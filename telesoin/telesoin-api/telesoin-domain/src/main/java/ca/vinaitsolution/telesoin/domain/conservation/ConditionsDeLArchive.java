package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.LocalDate;
import java.util.Optional;

/**
 * La durée de conservation et le lieu d'une archive scellée (critère 3.8, ADR-0138), tels que les réglages de
 * l'établissement les disaient le jour de l'archivage : inscrits à l'archivage, au manifeste du paquet, et vérifiés
 * dans le paquet produit avant qu'il ne soit scellé.
 *
 * @param conserverJusquAu dernier jour de conservation, pour une durée en mois; absent pour une archive permanente
 * @param destination      le conteneur dédié, ou à qui le paquet est remis
 */
public record ConditionsDeLArchive(DureeDeConservation duree, Optional<LocalDate> conserverJusquAu,
                                   LieuDArchivage lieu, Optional<String> destination) {

    public ConditionsDeLArchive {
        if (duree == null || conserverJusquAu == null || lieu == null || destination == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.archive-conditions",
                    "Une archive porte sa durée de conservation et son lieu.");
        }
        if (!duree.estEnMois() && !duree.permanente()) {
            throw new RegleMetierViolee("refus.domaine.conservation.archive-duree-a-fixer",
                    "La durée de conservation d'une archive est fixée : en mois, ou permanente.");
        }
        if (duree.estEnMois() != conserverJusquAu.isPresent()) {
            throw new RegleMetierViolee("refus.domaine.conservation.archive-echeance",
                    "Une archive conservée en mois dit jusqu'à quel jour; une archive permanente n'a pas d'échéance.");
        }
    }

    /** « Conservée 120 mois, jusqu'au 2036-11-26 · lieu · destination », pour le rapport, le manifeste et l'écran. */
    public String enClair() {
        String duree = conserverJusquAu.map(jour -> "Archive conservée %s, jusqu'au %s".formatted(
                this.duree.enClair(), jour)).orElse("Archive en conservation permanente");
        return duree + " · " + lieu.libelle() + destination.map(nommee -> " · " + nommee).orElse("");
    }
}
