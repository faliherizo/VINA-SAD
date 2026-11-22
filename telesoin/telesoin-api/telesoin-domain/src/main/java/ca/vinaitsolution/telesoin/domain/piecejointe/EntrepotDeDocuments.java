package ca.vinaitsolution.telesoin.domain.piecejointe;

import ca.vinaitsolution.telesoin.domain.donnees.EffacementDesContenus;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import java.util.UUID;

/**
 * Port de l'entrepôt des contenus de documents (critère 3.7, ADR-0061) : des octets déjà chiffrés, rangés par
 * établissement et par usager, pour qu'une destruction les efface sans parcourir la base. L'entrepôt ne voit jamais
 * de contenu en clair.
 */
public interface EntrepotDeDocuments extends EffacementDesContenus {

    void deposer(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece, byte[] chiffre);

    /** Le contenu chiffré; {@code RessourceIntrouvable} s'il n'existe pas. */
    byte[] lire(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece);

}
