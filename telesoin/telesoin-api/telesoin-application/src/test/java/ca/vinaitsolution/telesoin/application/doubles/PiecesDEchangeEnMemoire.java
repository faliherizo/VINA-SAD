package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.communication.echanges.EntrepotDesPiecesDEchange;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import java.util.HashMap;
import java.util.Map;
import java.util.UUID;

/** L'entrepôt des pièces d'échange en mémoire (ADR-0182) : des octets chiffrés, rangés par établissement. */
public class PiecesDEchangeEnMemoire implements EntrepotDesPiecesDEchange {

    private final Map<String, byte[]> contenus = new HashMap<>();

    @Override
    public void deposer(IdentifiantEtablissement etablissement, UUID piece, byte[] chiffre) {
        contenus.put(etablissement.code() + "/" + piece, chiffre.clone());
    }

    @Override
    public byte[] lire(IdentifiantEtablissement etablissement, UUID piece) {
        byte[] contenu = contenus.get(etablissement.code() + "/" + piece);
        if (contenu == null) {
            throw new RessourceIntrouvable("Contenu introuvable à l'entrepôt.");
        }
        return contenu.clone();
    }

    public int nombre() {
        return contenus.size();
    }

    /** Remplace un contenu, pour éprouver la vérification d'empreinte. */
    public void alterer(IdentifiantEtablissement etablissement, UUID piece, byte[] chiffre) {
        contenus.put(etablissement.code() + "/" + piece, chiffre.clone());
    }
}
