package ca.vinaitsolution.telesoin.domain.communication.echanges;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.UUID;

/**
 * Port de l'entrepôt des contenus des pièces d'échange (ADR-0182, ADR-0061) : des octets déjà chiffrés par la clé de
 * l'établissement, rangés par établissement, pour qu'une destruction les efface avec lui. L'entrepôt ne voit jamais de
 * contenu en clair.
 */
public interface EntrepotDesPiecesDEchange {

    void deposer(IdentifiantEtablissement etablissement, UUID piece, byte[] chiffre);

    /** Le contenu chiffré; {@code RessourceIntrouvable} s'il n'existe pas. */
    byte[] lire(IdentifiantEtablissement etablissement, UUID piece);
}
