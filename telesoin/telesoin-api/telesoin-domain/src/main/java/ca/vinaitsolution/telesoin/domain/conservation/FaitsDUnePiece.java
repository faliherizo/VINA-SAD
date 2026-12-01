package ca.vinaitsolution.telesoin.domain.conservation;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.time.LocalDate;
import java.time.ZoneId;
import java.util.UUID;

/**
 * Les faits d'une pièce jointe dont court sa durée de conservation (ADR-0091) : son identifiant, l'usager au
 * dossier duquel elle est jointe, sa catégorie documentaire et son dépôt. Ni titre, ni nom de fichier, ni contenu.
 *
 * @param categorie     catégorie de pièce jointe (valeur du référentiel {@code categorie-de-piece-jointe})
 * @param codeCategorie code de cette catégorie, que désigne une catégorie de conservation
 */
public record FaitsDUnePiece(UUID piece, UUID usager, IdentifiantValeur categorie, String codeCategorie,
                             Instant deposeeLe) {

    public FaitsDUnePiece {
        if (piece == null || usager == null || categorie == null || codeCategorie == null || deposeeLe == null) {
            throw new RegleMetierViolee("refus.domaine.conservation.faits-piece-jointe-portent-identifiant-usager-categorie",
                    "Les faits d'une pièce jointe portent son identifiant, son usager, sa catégorie "
                    + "et son dépôt.");
        }
    }

    /** Vrai si la pièce a été déposée avant ce jour, au calendrier de l'établissement. */
    public boolean deposeeAvant(LocalDate seuil, ZoneId zone) {
        return LocalDate.ofInstant(deposeeLe, zone).isBefore(seuil);
    }
}
