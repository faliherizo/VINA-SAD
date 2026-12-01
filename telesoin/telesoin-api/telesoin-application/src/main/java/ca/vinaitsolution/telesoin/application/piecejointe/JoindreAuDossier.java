package ca.vinaitsolution.telesoin.application.piecejointe;

import ca.vinaitsolution.telesoin.application.antivirus.ControleAntivirus;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.application.suivi.PorteeDuDossier;
import ca.vinaitsolution.telesoin.domain.antivirus.Analyse;
import ca.vinaitsolution.telesoin.domain.cles.ChiffrementDesDonnees;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantUsager;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.piecejointe.DepotPiecesJointes;
import ca.vinaitsolution.telesoin.domain.piecejointe.EntrepotDeDocuments;
import ca.vinaitsolution.telesoin.domain.piecejointe.FormatDeFichier;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import ca.vinaitsolution.telesoin.domain.referentiel.ValeurDeReferentiel;
import ca.vinaitsolution.telesoin.domain.usager.DepotUsagers;
import java.security.MessageDigest;
import java.security.NoSuchAlgorithmException;
import java.time.Clock;
import java.util.HexFormat;
import java.util.List;
import java.util.UUID;
import java.util.function.Function;
import java.util.function.Supplier;

/**
 * Joindre au dossier d'un usager des documents, photos et autres médias autorisés (critère 3.7, ADR-0061), selon
 * les droits de l'établissement : la permission, la portée d'équipe sur l'usager, la catégorie et ses formats.
 *
 * <p>Le contenu est chiffré par la clé de l'établissement avant d'atteindre l'entrepôt (ADR-0060); son empreinte
 * SHA-256, prise sur le clair, est revérifiée à chaque téléchargement. Il est conservé et détruit avec le dossier.
 *
 * <p>Avant tout autre contrôle du contenu, il passe l'antivirus (ADR-0094) : une menace est refusée — et
 * journalisée comme telle même déguisée en un format que le dossier ne reconnaît pas —, un fichier non analysé l'est
 * selon la règle de la plateforme; le verdict d'une pièce admise reste affiché avec elle.
 */
public class JoindreAuDossier {

    private static final String CONSULTER = "dossier-sante.pieces-jointes.consulter";
    private static final String DEPOSER = "dossier-sante.pieces-jointes.deposer";

    private final Stockage stockage;
    private final Dossiers dossiers;
    private final Clock horloge;
    private final Supplier<UUID> identifiants;

    /**
     * Où vivent la description, le contenu chiffré, par quoi il se chiffre, et le contrôle antivirus qu'il passe avant
     * d'y entrer.
     */
    public record Stockage(DepotPiecesJointes depot, EntrepotDeDocuments entrepot, ChiffrementDesDonnees chiffrement,
                           ControleAntivirus antivirus) {
    }

    /** L'usager, sa portée et les catégories de l'établissement. */
    public record Dossiers(DepotUsagers usagers, PorteeDuDossier portee, ConsulterLesReferentiels referentiels) {
    }

    public JoindreAuDossier(Stockage stockage, Dossiers dossiers, Clock horloge, Supplier<UUID> identifiants) {
        this.stockage = stockage;
        this.dossiers = dossiers;
        this.horloge = horloge;
        this.identifiants = identifiants;
    }

    /** Ce qu'on dépose : la catégorie, un titre, le nom d'origine du fichier et son contenu. */
    public record Depot(UUID categorie, String titre, String nomDuFichier, byte[] contenu) {
    }

    /** Une pièce telle que le dossier la montre, verdict de l'antivirus et retrait compris. */
    public record VuePiece(String identifiant, String categorie, String libelleCategorie, String titre,
                           String nomDuFichier, String typeDuContenu, long taille, String deposeePar,
                           String deposeeLe, String analyse, String detailDeLAnalyse, boolean retiree,
                           String retireePar, String retireeLe, String motifRetrait) {
    }

    /** Le contenu en clair d'une pièce, prêt à télécharger. */
    public record Contenu(String nomDuFichier, String typeDuContenu, byte[] octets) {
    }

    @Journalise(ActeJournalise.DEPOSER_UNE_PIECE_JOINTE)
    public VuePiece deposer(ContexteAutorisation contexte, IdentifiantUsager usager, Depot depot) {
        exiger(contexte, DEPOSER, usager, Role.ROLE_TS_INTERVENANT);
        byte[] contenu = depot.contenu() == null ? new byte[0] : depot.contenu();
        Analyse analyse = stockage.antivirus().exigerAdmissible(depot.nomDuFichier(), contenu);
        FormatDeFichier format = FormatDeFichier.reconnaitre(contenu).orElseThrow(() -> new RegleMetierViolee("refus.application.piecejointe.format-fichier-non-reconnu-seuls-pdf-jpeg",
                "Format de fichier non reconnu : seuls PDF, JPEG, PNG, MP3 et MP4 se joignent au dossier."));
        CategorieDePieceJointe categorie = CategorieDePieceJointe.depuis(dossiers.referentiels().exigerActive(
                contexte.etablissement(), CategorieDePieceJointe.REFERENTIEL, depot.categorie()));
        PieceJointe piece = PieceJointe.deposer(identifiants.get(), contexte.etablissement(), usager, categorie,
                depot.titre(), new PieceJointe.Fichier(depot.nomDuFichier(), format, contenu.length, empreinte(contenu)),
                new PieceJointe.Depot(contexte.identifiantUtilisateur(), horloge.instant(), analyse));
        stockage.entrepot().deposer(contexte.etablissement(), usager, piece.identifiant(),
                stockage.chiffrement().chiffrer(contexte.etablissement(), contenu));
        stockage.depot().deposer(piece);
        return vue(piece, libelles(contexte));
    }

    @Journalise(ActeJournalise.CONSULTER_LES_PIECES_JOINTES)
    public List<VuePiece> pieces(ContexteAutorisation contexte, IdentifiantUsager usager) {
        exiger(contexte, CONSULTER, usager, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        Function<IdentifiantValeur, ValeurDeReferentiel> categories = libelles(contexte);
        return stockage.depot().deLUsager(contexte, usager).stream().map(piece -> vue(piece, categories)).toList();
    }

    /** Le contenu d'une pièce non retirée, déchiffré et revérifié contre son empreinte. */
    @Journalise(ActeJournalise.TELECHARGER_UNE_PIECE_JOINTE)
    public Contenu telecharger(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        exiger(contexte, CONSULTER, usager, Role.ROLE_TS_INTERVENANT, Role.ROLE_TS_PILOTAGE);
        PieceJointe piece = piece(contexte, usager, identifiant);
        if (piece.estRetiree()) {
            throw new RegleMetierViolee("refus.application.piecejointe.piece-ete-retiree-dossier-telecharge-plus",
                    "Cette pièce a été retirée du dossier : elle ne se télécharge plus.");
        }
        byte[] clair = stockage.chiffrement().dechiffrer(contexte.etablissement(),
                stockage.entrepot().lire(contexte.etablissement(), usager, identifiant));
        if (!empreinte(clair).equals(piece.fichier().empreinte())) {
            throw new IllegalStateException("Le contenu de la pièce " + identifiant + " ne correspond plus à son "
                    + "empreinte.");
        }
        return new Contenu(piece.fichier().nom(), piece.fichier().format().typeDuContenu(), clair);
    }

    @Journalise(ActeJournalise.RETIRER_UNE_PIECE_JOINTE)
    public VuePiece retirer(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant, String motif) {
        exiger(contexte, DEPOSER, usager, Role.ROLE_TS_INTERVENANT);
        PieceJointe retiree = piece(contexte, usager, identifiant).retirer(new PieceJointe.Retrait(
                contexte.identifiantUtilisateur(), horloge.instant(), motif));
        stockage.depot().retirer(retiree);
        return vue(retiree, libelles(contexte));
    }

    private void exiger(ContexteAutorisation contexte, String permission, IdentifiantUsager usager, Role... roles) {
        contexte.exigerPermission(permission, roles);
        dossiers.usagers().parIdentifiant(contexte, usager)
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.piecejointe.usager-introuvable",
                        "Usager introuvable."));
        dossiers.portee().exiger(contexte, permission, usager);
    }

    private PieceJointe piece(ContexteAutorisation contexte, IdentifiantUsager usager, UUID identifiant) {
        return stockage.depot().piece(contexte, identifiant).filter(piece -> piece.usager().equals(usager))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.piecejointe.piece-jointe-introuvable-dossier",
                        "Pièce jointe introuvable dans ce dossier."));
    }

    private Function<IdentifiantValeur, ValeurDeReferentiel> libelles(ContexteAutorisation contexte) {
        return dossiers.referentiels().resolveur(contexte.etablissement(), CategorieDePieceJointe.REFERENTIEL);
    }

    private static VuePiece vue(PieceJointe piece, Function<IdentifiantValeur, ValeurDeReferentiel> categories) {
        PieceJointe.Fichier fichier = piece.fichier();
        return new VuePiece(piece.identifiant().toString(), piece.description().categorie().valeur().toString(),
                categories.apply(piece.description().categorie()).libelles().francais(), piece.description().titre(),
                fichier.nom(), fichier.format().typeDuContenu(), fichier.taille(), piece.depot().par(),
                piece.depot().le().toString(), piece.depot().analyse().etat().name(), piece.depot().analyse().detail(),
                piece.estRetiree(),
                piece.retrait().map(PieceJointe.Retrait::par).orElse(null),
                piece.retrait().map(retrait -> retrait.le().toString()).orElse(null),
                piece.retrait().map(PieceJointe.Retrait::motif).orElse(null));
    }

    static String empreinte(byte[] contenu) {
        try {
            return HexFormat.of().formatHex(MessageDigest.getInstance("SHA-256").digest(contenu));
        } catch (NoSuchAlgorithmException absent) {
            throw new IllegalStateException(absent);
        }
    }
}
