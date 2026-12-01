package ca.vinaitsolution.telesoin.application.partenaire;

import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.application.partenaire.AccesAuxPartenaires.AuPortail;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partenaire.DepotPartagesDePieces;
import ca.vinaitsolution.telesoin.domain.partenaire.FonctionDuPortail;
import ca.vinaitsolution.telesoin.domain.partenaire.Mandat;
import ca.vinaitsolution.telesoin.domain.partenaire.PartageDePiece;
import ca.vinaitsolution.telesoin.domain.partenaire.Partenaire;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires.PieceDecrite;
import ca.vinaitsolution.telesoin.domain.partenaire.PiecesPourLesPartenaires;
import ca.vinaitsolution.telesoin.domain.partenaire.ReglesDuTypeDePartenaire;
import java.util.List;
import java.util.Map;
import java.util.Optional;
import java.util.UUID;
import java.util.function.Function;
import java.util.stream.Collectors;

/**
 * Les pièces jointes du dossier ouvertes aux partenaires (critères 8.2 et 8.4, ADR-0080). Rien n'est partagé par
 * défaut : l'équipe qui suit un mandat en cours ouvre une pièce précise au partenaire mandaté, si l'usager admet le
 * partage avec les partenaires, et peut retirer ce partage. Le partenaire lit et télécharge, depuis son portail, les
 * pièces de ses mandats en cours — et rien d'autre du dossier.
 */
public class PartagerLesPieces {

    private final AccesAuxPartenaires acces;
    private final DepotPartagesDePieces partages;
    private final PiecesPourLesPartenaires pieces;

    public PartagerLesPieces(SourcesDesPartenaires sources, DepotPartagesDePieces partages,
                             PiecesPourLesPartenaires pieces) {
        this.acces = new AccesAuxPartenaires(sources);
        this.partages = partages;
        this.pieces = pieces;
    }

    /** Une pièce partagée, telle que l'établissement ou le partenaire la voit. */
    public record VuePartage(String identifiant, String mandat, String piece, String titre, String categorie,
                             String nomDuFichier, String par, String le, boolean actif) {
    }

    /** Une pièce du dossier que l'équipe peut partager sur le mandat. */
    public record VuePieceDisponible(String piece, String titre, String categorie, String nomDuFichier) {
    }

    /** Les partages d'un mandat, et les pièces du dossier qu'on peut encore y ouvrir. */
    public record VuePartagesDuMandat(String mandat, List<VuePartage> partages, List<VuePieceDisponible> disponibles) {
    }

    @Journalise(ActeJournalise.CONSULTER_LES_MANDATS_DES_PARTENAIRES)
    public VuePartagesDuMandat duMandat(ContexteAutorisation contexte, String mandat) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        return vue(contexte, acces.mandatDesEquipes(contexte, mandat, AccesAuxPartenaires.GERER_LES_MANDATS));
    }

    @Journalise(ActeJournalise.PARTAGER_UNE_PIECE_AVEC_UN_PARTENAIRE)
    public VuePartagesDuMandat partager(ContexteAutorisation contexte, String mandat, UUID piece) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        Mandat lu = acces.mandatDesEquipes(contexte, mandat, AccesAuxPartenaires.GERER_LES_MANDATS);
        lu.exigerEnCours();
        acces.exigerLePartage(contexte, lu.usager());
        PieceDecrite decrite = pieces.piece(contexte, lu.usager(), piece).filter(trouvee -> !trouvee.retiree())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.piece-introuvable-dossier-usager",
                        "Pièce introuvable au dossier de l'usager : {{piece}}",
                        ParametreDeRefus.texte("piece", String.valueOf(piece))));
        acces.reglesDuMandat(contexte, lu).exigerVisible(decrite.cleDeCategorie());
        boolean dejaPartagee = partages.desMandats(contexte, List.of(lu.identifiant())).stream()
                .anyMatch(partage -> partage.estActif() && partage.piece().equals(decrite.piece()));
        if (dejaPartagee) {
            throw new RegleMetierViolee("refus.application.partenaire.piece-deja-ouverte-partenaire-mandat",
                    "Cette pièce est déjà ouverte au partenaire sur ce mandat.");
        }
        partages.ajouter(new PartageDePiece(acces.nouvelIdentifiant(), contexte.etablissement(), lu.identifiant(),
                lu.partenaire(), lu.usager(), decrite.piece(), contexte.identifiantUtilisateur(),
                acces.maintenant(contexte), null));
        return vue(contexte, lu);
    }

    @Journalise(ActeJournalise.RETIRER_UN_PARTAGE_DE_PIECE)
    public VuePartagesDuMandat retirer(ContexteAutorisation contexte, String mandat, String partage, String motif) {
        AccesAuxPartenaires.exigerLaGestionDesMandats(contexte);
        Mandat lu = acces.mandatDesEquipes(contexte, mandat, AccesAuxPartenaires.GERER_LES_MANDATS);
        PartageDePiece trouve = partages.partage(contexte, AccesAuxPartenaires.cle(partage, "Partage"))
                .filter(candidat -> candidat.mandat().equals(lu.identifiant()))
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.partage-introuvable",
                        "Partage introuvable : {{partage}}",
                        ParametreDeRefus.texte("partage", String.valueOf(partage))));
        partages.retirer(trouve.retirer(new PartageDePiece.Retrait(contexte.identifiantUtilisateur(),
                acces.maintenant(contexte), motif)));
        return vue(contexte, lu);
    }

    /**
     * Au portail : les pièces lisibles des mandats en cours du partenaire de la personne, dans la durée maximale de son
     * type et des catégories que son type voit (ADR-0141).
     */
    @Journalise(ActeJournalise.CONSULTER_LE_PORTAIL_PARTENAIRE)
    public List<VuePartage> auPortail(ContexteAutorisation contexte) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.PIECES_PARTAGEES);
        Map<UUID, Mandat> mandats = acces.sources().mandats().duPartenaire(contexte, auPortail.partenaire().identifiant())
                .stream().collect(Collectors.toMap(Mandat::identifiant, Function.identity()));
        return partages.desMandats(contexte, mandats.keySet()).stream()
                .filter(partage -> lisible(contexte, auPortail, partage, mandats.get(partage.mandat())))
                .flatMap(partage -> pieceLisible(contexte, auPortail, partage).stream()
                        .map(decrite -> vue(contexte, partage, decrite)))
                .toList();
    }

    /** Au portail : le contenu d'une pièce partagée et lisible, et rien d'autre. */
    @Journalise(ActeJournalise.TELECHARGER_UNE_PIECE_PARTAGEE)
    public PiecesPourLesPartenaires.Contenu telecharger(ContexteAutorisation contexte, String partage) {
        AccesAuxPartenaires.exigerLePortail(contexte);
        AuPortail auPortail = acces.exigerLaFonction(contexte, FonctionDuPortail.PIECES_PARTAGEES);
        Partenaire partenaire = auPortail.partenaire();
        PartageDePiece trouve = partages.partage(contexte, AccesAuxPartenaires.cle(partage, "Partage"))
                .filter(candidat -> candidat.partenaire().equals(partenaire.identifiant()))
                .filter(candidat -> lisible(contexte, auPortail, candidat, acces.mandatDuPartenaire(contexte,
                        candidat.mandat().toString(), partenaire)))
                .filter(candidat -> pieceLisible(contexte, auPortail, candidat).isPresent())
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.partenaire.piece-partagee-introuvable",
                        "Pièce partagée introuvable : {{partage}}",
                        ParametreDeRefus.texte("partage", String.valueOf(partage))));
        return pieces.contenu(contexte, trouve.usager(), trouve.piece());
    }

    private boolean lisible(ContexteAutorisation contexte, AuPortail auPortail, PartageDePiece partage, Mandat mandat) {
        return mandat != null && partage.lisiblePar(mandat, acces.admetLePartage(contexte, partage.usager()))
                && auPortail.regles().mandatDansLaDuree(mandat.confieLe(), acces.maintenant(contexte));
    }

    /** La pièce du partage, si elle est encore au dossier et que le type du partenaire voit sa catégorie. */
    private Optional<PieceDecrite> pieceLisible(ContexteAutorisation contexte, AuPortail auPortail,
                                                PartageDePiece partage) {
        return pieces.piece(contexte, partage.usager(), partage.piece()).filter(decrite -> !decrite.retiree())
                .filter(decrite -> auPortail.regles().pieceVisible(decrite.cleDeCategorie()));
    }

    private VuePartagesDuMandat vue(ContexteAutorisation contexte, Mandat mandat) {
        Map<UUID, PieceDecrite> duDossier = pieces.deLUsager(contexte, mandat.usager()).stream()
                .collect(Collectors.toMap(PieceDecrite::piece, Function.identity()));
        List<PartageDePiece> siens = partages.desMandats(contexte, List.of(mandat.identifiant()));
        List<UUID> ouvertes = siens.stream().filter(PartageDePiece::estActif).map(PartageDePiece::piece).toList();
        ReglesDuTypeDePartenaire regles = acces.reglesDuMandat(contexte, mandat);
        return new VuePartagesDuMandat(mandat.identifiant().toString(),
                siens.stream().map(partage -> vue(contexte, partage, duDossier.get(partage.piece()))).toList(),
                duDossier.values().stream().filter(piece -> !ouvertes.contains(piece.piece()))
                        .filter(piece -> regles.pieceVisible(piece.cleDeCategorie()))
                        .map(piece -> new VuePieceDisponible(piece.piece().toString(), piece.titre(), piece.categorie(),
                                piece.nomDuFichier())).toList());
    }

    private VuePartage vue(ContexteAutorisation contexte, PartageDePiece partage, PieceDecrite decrite) {
        return new VuePartage(partage.identifiant().toString(), partage.mandat().toString(), partage.piece().toString(),
                decrite == null ? "Pièce retirée du dossier" : decrite.titre(),
                decrite == null ? null : decrite.categorie(), decrite == null ? null : decrite.nomDuFichier(),
                partage.par(), partage.le().atZone(acces.horloge(contexte).getZone()).toLocalDateTime().toString(),
                partage.estActif());
    }
}
