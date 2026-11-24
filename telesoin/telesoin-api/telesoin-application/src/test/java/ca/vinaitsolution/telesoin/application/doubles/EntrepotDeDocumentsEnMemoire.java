package ca.vinaitsolution.telesoin.application.doubles;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import java.util.LinkedHashMap;
import java.util.Map;
import java.util.Set;
import java.util.UUID;

/** Entrepôt de documents en mémoire, fidèle au contrat du port (suite {@code ContratDeLEntrepotDeDocuments}). */
public class EntrepotDeDocumentsEnMemoire implements EntrepotDeDocuments {

    private final Map<String, byte[]> contenus = new LinkedHashMap<>();

    private static String cle(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece) {
        return etablissement.code() + "/" + usager.valeur() + "/" + piece;
    }

    @Override
    public void deposer(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece, byte[] chiffre) {
        contenus.put(cle(etablissement, usager, piece), chiffre.clone());
    }

    @Override
    public byte[] lire(IdentifiantEtablissement etablissement, IdentifiantUsager usager, UUID piece) {
        byte[] contenu = contenus.get(cle(etablissement, usager, piece));
        if (contenu == null) {
            throw new RessourceIntrouvable("Contenu de la pièce jointe introuvable à l'entrepôt.");
        }
        return contenu.clone();
    }

    @Override
    public int effacerLUsager(IdentifiantEtablissement etablissement, IdentifiantUsager usager) {
        return effacer(etablissement.code() + "/" + usager.valeur() + "/");
    }

    @Override
    public int effacerLEtablissement(IdentifiantEtablissement etablissement) {
        return effacer(etablissement.code() + "/");
    }

    @Override
    public int effacerDesPieces(IdentifiantEtablissement etablissement, IdentifiantUsager usager, Set<UUID> pieces) {
        int avant = contenus.size();
        pieces.forEach(piece -> contenus.remove(cle(etablissement, usager, piece)));
        return avant - contenus.size();
    }

    /** Nombre de contenus rangés, tous établissements confondus. */
    public int nombre() {
        return contenus.size();
    }

    private int effacer(String prefixe) {
        int avant = contenus.size();
        contenus.keySet().removeIf(cle -> cle.startsWith(prefixe));
        return avant - contenus.size();
    }
}
