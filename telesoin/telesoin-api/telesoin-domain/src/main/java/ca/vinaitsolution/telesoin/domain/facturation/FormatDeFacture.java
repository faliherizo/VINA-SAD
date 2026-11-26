package ca.vinaitsolution.telesoin.domain.facturation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import java.time.Instant;
import java.util.Optional;
import java.util.UUID;

/**
 * Une version d'un format d'import des factures (critère 9.1, ADR-0110), pour un prestataire ou pour tous. Une version
 * ne se modifie pas : une correction en est une nouvelle.
 */
public record FormatDeFacture(UUID identifiant, IdentifiantEtablissement etablissement, Optional<UUID> prestataire,
                              int numero, String nom, DescriptionDeFormat description, String creePar,
                              Instant creeLe) {

    public static final int NOM_MAXIMUM = 80;

    public FormatDeFacture {
        if (identifiant == null || etablissement == null || prestataire == null || numero < 1 || description == null
                || creePar == null || creePar.isBlank() || creeLe == null) {
            throw new RegleMetierViolee("refus.domaine.facturation.version-format-numero-description-auteur-instant",
                    "Une version de format a un numéro, une description, un auteur et un instant.");
        }
        nom = TexteDeFormat.exiger(nom, NOM_MAXIMUM, "Le nom du format");
    }
}
