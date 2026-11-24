package ca.vinaitsolution.telesoin.infrastructure.conservation;

import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.conservation.EntrepotDesArchives;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import java.util.UUID;

/**
 * Les paquets d'archive rangés à l'entrepôt de documents de l'usager (ADR-0061, ADR-0092), chiffrés au repos par la
 * clé de l'établissement (ADR-0060) : l'entrepôt ne voit jamais de contenu en clair, et la destruction de l'usager
 * emporte ses paquets avec ses autres contenus.
 */
public class EntrepotDesArchivesParLesDocuments implements EntrepotDesArchives {

    private final EntrepotDeDocuments entrepot;
    private final ChiffrementDesDonnees chiffrement;

    public EntrepotDesArchivesParLesDocuments(EntrepotDeDocuments entrepot, ChiffrementDesDonnees chiffrement) {
        this.entrepot = entrepot;
        this.chiffrement = chiffrement;
    }

    @Override
    public void deposer(IdentifiantEtablissement etablissement, UUID usager, UUID paquet, byte[] octets) {
        entrepot.deposer(etablissement, new IdentifiantUsager(usager), paquet, chiffrement.chiffrer(etablissement, octets));
    }

    @Override
    public byte[] lire(IdentifiantEtablissement etablissement, UUID usager, UUID paquet) {
        return chiffrement.dechiffrer(etablissement, entrepot.lire(etablissement, new IdentifiantUsager(usager), paquet));
    }
}
