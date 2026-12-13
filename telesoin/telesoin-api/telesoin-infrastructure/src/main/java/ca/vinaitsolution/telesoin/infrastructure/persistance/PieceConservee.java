package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.conservation.FaitsDUnePiece;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.time.Instant;
import java.util.UUID;

/**
 * Ce que la conservation lit d'une pièce jointe (ADR-0091) : identifiant, usager, catégorie et son code, dépôt; ni
 * titre ni nom de fichier. Projection JPQL de {@link FaitsDeConservationRepository}.
 */
public record PieceConservee(UUID piece, UUID usager, UUID categorie, String code, Instant deposeeLe) {

    FaitsDUnePiece versDomaine() {
        return new FaitsDUnePiece(piece, usager, new IdentifiantValeur(categorie), code, deposeeLe);
    }
}
