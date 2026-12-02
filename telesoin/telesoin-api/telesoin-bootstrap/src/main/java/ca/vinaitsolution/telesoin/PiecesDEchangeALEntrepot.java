package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.domain.communication.echanges.EntrepotDesPiecesDEchange;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import java.nio.charset.StandardCharsets;
import java.util.UUID;

/**
 * Adaptateur du port {@link EntrepotDesPiecesDEchange} (ADR-0182) sur l'entrepôt des documents de l'établissement
 * (ADR-0061, ADR-0161) : les contenus, déjà chiffrés par la clé de l'établissement, sont rangés sous son préfixe, dans
 * un dossier réservé aux échanges qui ne désigne aucun usager. La destruction de fin de contrat, qui efface le préfixe
 * de l'établissement, les emporte; l'effacement cryptographique de sa clé les rend illisibles avant même.
 */
public class PiecesDEchangeALEntrepot implements EntrepotDesPiecesDEchange {

    /** Le dossier réservé aux échanges : un identifiant fixe, qu'aucun usager ne porte (UUID de nom, version 3). */
    static final IdentifiantUsager DOSSIER_DES_ECHANGES = new IdentifiantUsager(
            UUID.nameUUIDFromBytes("telesoin:echanges-entre-intervenants".getBytes(StandardCharsets.UTF_8)));

    private final EntrepotDeDocuments entrepot;

    public PiecesDEchangeALEntrepot(EntrepotDeDocuments entrepot) {
        this.entrepot = entrepot;
    }

    @Override
    public void deposer(IdentifiantEtablissement etablissement, UUID piece, byte[] chiffre) {
        entrepot.deposer(etablissement, DOSSIER_DES_ECHANGES, piece, chiffre);
    }

    @Override
    public byte[] lire(IdentifiantEtablissement etablissement, UUID piece) {
        return entrepot.lire(etablissement, DOSSIER_DES_ECHANGES, piece);
    }
}
