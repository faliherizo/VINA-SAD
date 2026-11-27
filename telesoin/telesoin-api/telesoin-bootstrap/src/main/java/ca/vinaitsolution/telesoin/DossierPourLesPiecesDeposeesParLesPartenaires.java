package ca.vinaitsolution.telesoin;

import ca.vinaitsolution.telesoin.application.referentiel.ConsulterLesReferentiels;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partenaire.CategoriesDesPieces;
import ca.vinaitsolution.telesoin.domain.partenaire.DossierPourLesPiecesDeposees;
import ca.vinaitsolution.telesoin.domain.partenaire.PieceDeposeeParLePartenaire;
import ca.vinaitsolution.telesoin.domain.piecejointe.CategorieDePieceJointe;
import ca.vinaitsolution.telesoin.domain.piecejointe.FormatDeFichier;
import ca.vinaitsolution.telesoin.domain.piecejointe.PieceJointe;
import java.util.List;
import java.util.Optional;

/**
 * Adaptateur du port {@link DossierPourLesPiecesDeposees} (critère 8.4, ADR-0089), tenu à la racine de composition :
 * le module « partenaires » ne lit ni n'écrit les agrégats des pièces jointes. La quarantaine range le contenu reçu,
 * chiffré par la clé de l'établissement, dans l'entrepôt des documents de l'usager — il part donc avec lui à sa
 * destruction — sans aucune pièce du dossier qui le désigne. Le versement crée une pièce jointe par les règles du
 * dossier (ADR-0061) : catégorie active qui accepte le format, taille permise, contenu chiffré sous un nouvel
 * identifiant. Les mêmes catégories servent aux règles par type de prestataire (ADR-0141).
 */
public class DossierPourLesPiecesDeposeesParLesPartenaires implements DossierPourLesPiecesDeposees, CategoriesDesPieces {

    private final PiecesDuDossierPourLesPartenaires.Stockage stockage;
    private final ConsulterLesReferentiels referentiels;

    public DossierPourLesPiecesDeposeesParLesPartenaires(PiecesDuDossierPourLesPartenaires.Stockage stockage,
                                                         ConsulterLesReferentiels referentiels) {
        this.stockage = stockage;
        this.referentiels = referentiels;
    }

    @Override
    public void mettreEnQuarantaine(ContexteAutorisation contexte, PieceDeposeeParLePartenaire depot, byte[] contenu) {
        stockage.entrepot().deposer(contexte.etablissement(), depot.usager(), depot.identifiant(),
                stockage.chiffrement().chiffrer(contexte.etablissement(), contenu));
    }

    @Override
    public byte[] contenuEnQuarantaine(ContexteAutorisation contexte, PieceDeposeeParLePartenaire depot) {
        return stockage.chiffrement().dechiffrer(contexte.etablissement(),
                stockage.entrepot().lire(contexte.etablissement(), depot.usager(), depot.identifiant()));
    }

    @Override
    public List<Categorie> categories(ContexteAutorisation contexte) {
        return referentiels.referentiel(contexte.etablissement(), CategorieDePieceJointe.REFERENTIEL)
                .proposees(Optional.empty()).stream()
                .map(valeur -> new Categorie(valeur.id().valeur().toString(), valeur.libelles().francais())).toList();
    }

    @Override
    public void verser(ContexteAutorisation contexte, PieceDeposeeParLePartenaire accepte, byte[] contenu) {
        PieceDeposeeParLePartenaire.Decision decision = accepte.decision().orElseThrow();
        PieceDeposeeParLePartenaire.Fichier fichier = accepte.fichier();
        CategorieDePieceJointe categorie = CategorieDePieceJointe.depuis(referentiels.exigerActive(
                contexte.etablissement(), CategorieDePieceJointe.REFERENTIEL, decision.categorie()));
        // Les deux listes de formats portent les mêmes noms : un format déposable est un format du dossier.
        PieceJointe.Fichier versee = new PieceJointe.Fichier(fichier.nom(),
                FormatDeFichier.valueOf(fichier.format().name()), fichier.taille(), fichier.empreinte());
        PieceJointe piece = PieceJointe.deposer(decision.piece(), contexte.etablissement(), accepte.usager(),
                categorie, fichier.titre(), versee, new PieceJointe.Depot(accepte.depot().par(), accepte.depot().le(),
                        accepte.analyse()));
        stockage.entrepot().deposer(contexte.etablissement(), accepte.usager(), piece.identifiant(),
                stockage.chiffrement().chiffrer(contexte.etablissement(), contenu));
        stockage.depot().deposer(piece);
    }
}
