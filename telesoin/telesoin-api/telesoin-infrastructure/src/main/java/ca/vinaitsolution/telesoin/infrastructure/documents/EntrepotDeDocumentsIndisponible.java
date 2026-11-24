package ca.vinaitsolution.telesoin.infrastructure.documents;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import java.util.Set;
import java.util.UUID;

/**
 * Aucun entrepôt configuré (développement sans bac à sable) : aucune pièce ne se dépose ni ne se lit, nommément; la
 * destruction n'y trouve rien à effacer. La production exige l'entrepôt au démarrage (ADR-0061).
 */
public class EntrepotDeDocumentsIndisponible implements EntrepotDeDocuments {

    static final String MESSAGE = "Aucun entrepôt de documents n'est configuré (telesoin.documents.entrepot) : les "
            + "pièces jointes sont indisponibles.";

    @Override
    public void deposer(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece, byte[] chiffre) {
        throw new IllegalStateException(MESSAGE);
    }

    @Override
    public byte[] lire(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece) {
        throw new IllegalStateException(MESSAGE);
    }

    @Override
    public int effacerLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return 0;
    }

    @Override
    public int effacerLEtablissement(IdentifiantEtablissement etablissement) {
        return 0;
    }

    @Override
    public int effacerDesPieces(IdentifiantEtablissement etablissement, IdentifiantUsager usager, Set<UUID> pieces) {
        return 0;
    }
}
