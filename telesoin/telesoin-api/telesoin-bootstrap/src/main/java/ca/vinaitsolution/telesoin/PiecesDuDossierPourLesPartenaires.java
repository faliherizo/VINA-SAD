package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.util.HexFormat;
import java.util.List;
import java.util.Optional;
import java.util.UUID;

/**
 * Adaptateur du port {@link PiecesPourLesPartenaires} (critère 8.2, ADR-0080), tenu à la racine de composition : le
 * module « partenaires » ne lit pas les agrégats des pièces jointes. Le contenu est déchiffré puis revérifié contre son
 * empreinte, comme au téléchargement depuis le dossier : une pièce altérée ne sort pas.
 */
public class PiecesDuDossierPourLesPartenaires implements PiecesPourLesPartenaires {

    /** Le dépôt, l'entrepôt et le chiffrement des pièces jointes. */
    public record Stockage(DepotPiecesJointes depot, EntrepotDeDocuments entrepot, ChiffrementDesDonnees chiffrement) {
    }

    /** Celui des pièces jointes du dossier (ADR-0061). */
    static final String ALGORITHME = "SHA-256";

    private final Stockage stockage;
    private final ConsulterLesReferentiels referentiels;

    public PiecesDuDossierPourLesPartenaires(Stockage stockage, ConsulterLesReferentiels referentiels) {
        this.stockage = stockage;
        this.referentiels = referentiels;
    }

    @Override
    public List<PieceDecrite> deLUsager(ContexteAutorisation contexte, IdentifiantUsager usager) {
        return stockage.depot().deLUsager(contexte, usager).stream().filter(piece -> !piece.estRetiree())
                .map(piece -> decrire(contexte, piece)).toList();
    }

    @Override
    public Optional<PieceDecrite> piece(ContexteAutorisation contexte, IdentifiantUsager usager, UUID piece) {
        return trouver(contexte, usager, piece).map(trouvee -> decrire(contexte, trouvee));
    }

    @Override
    public Contenu contenu(ContexteAutorisation contexte, IdentifiantUsager usager, UUID piece) {
        PieceJointe trouvee = trouver(contexte, usager, piece).filter(une -> !une.estRetiree())
                .orElseThrow(() -> new RessourceIntrouvable("refus.demarrage.demarrage.piece-introuvable-dossier-usager",
                        "Pièce introuvable au dossier de l'usager."));
        byte[] clair = stockage.chiffrement().dechiffrer(contexte.etablissement(),
                stockage.entrepot().lire(contexte.etablissement(), usager, piece));
        if (!empreinte(ALGORITHME, clair).equals(trouvee.fichier().empreinte())) {
            throw new IllegalStateException("Le contenu de la pièce " + piece + " ne correspond plus à son empreinte.");
        }
        return new Contenu(trouvee.fichier().nom(), trouvee.fichier().format().typeDuContenu(), clair);
    }

    private Optional<PieceJointe> trouver(ContexteAutorisation contexte, IdentifiantUsager usager, UUID piece) {
        return stockage.depot().piece(contexte, piece).filter(trouvee -> trouvee.usager().equals(usager));
    }

    private PieceDecrite decrire(ContexteAutorisation contexte, PieceJointe piece) {
        String categorie = referentiels.resolveur(contexte.etablissement(), CategorieDePieceJointe.REFERENTIEL)
                .apply(piece.description().categorie()).libelles().francais();
        return new PieceDecrite(piece.identifiant(), piece.description().titre(), piece.description().categorie(),
                categorie, piece.fichier().nom(), piece.estRetiree());
    }

    /**
     * Condensat hexadécimal par l'algorithme nommé; l'algorithme est un paramètre pour que le rattrapage, imposé par
     * {@code MessageDigest.getInstance}, soit atteint par un essai (comme {@code EmpreinteDuContenu}).
     */
    static String empreinte(String algorithme, byte[] contenu) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance(algorithme).digest(contenu));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException(absent);
        }
    }
}
