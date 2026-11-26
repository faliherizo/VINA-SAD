package ca.vinaitsolution.telesoin.domain.planification;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Un intervenant retiré d'une occurrence et celui qui le remplace (critères 2.7 et 5.5, ADR-0044) : qui
 * l'a décidé, quand, pourquoi, et le transfert de charge dont le retrait fait partie, s'il y en a un.
 *
 * <p>L'assignation d'origine reste lisible (ADR-0040) : le retrait s'y ajoute, il ne l'efface pas.
 */
public record Retrait(String intervenant, String remplacant, MotifDeChangement motif, String par, Instant le,
                      Optional<UUID> transfert) {

    public Retrait {
        if (intervenant == null || intervenant.isBlank() || remplacant == null || remplacant.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.planification.remplacement-nomme-intervenant-retire-celui",
                    "Un remplacement nomme l'intervenant retiré et celui qui le remplace.");
        }
        if (motif == null) {
            throw new RegleMetierViolee("refus.domaine.planification.remplacement-dit-pourquoi-choisissez-motif",
                    "Un remplacement dit pourquoi : choisissez un motif.");
        }
        if (par == null || par.isBlank() || le == null) {
            throw new RegleMetierViolee("refus.domaine.planification.remplacement-nomme-son-auteur-sa-date",
                    "Un remplacement nomme son auteur et sa date.");
        }
        intervenant = intervenant.strip();
        remplacant = remplacant.strip();
        transfert = transfert == null ? Optional.empty() : transfert;
        if (remplacant.equals(intervenant)) {
            throw new RegleMetierViolee("refus.domaine.planification.intervenant-remplace-lui-meme",
                    "Un intervenant ne se remplace pas lui-même.");
        }
    }
}
