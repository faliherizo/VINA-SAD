package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;
import java.util.UUID;

/**
 * Port vers le dossier pour les pièces déposées par les partenaires (critère 8.4, ADR-0089) : la quarantaine de leur
 * contenu, chiffré comme celui des pièces du dossier, et leur versement au dossier par le mécanisme des pièces
 * jointes (ADR-0061). Le module « partenaires » ne lit ni n'écrit lui-même les pièces du dossier.
 */
public interface DossierPourLesPiecesDeposees {

    /** Une catégorie de pièce jointe de l'établissement, que l'équipe choisit en versant la pièce. */
    record Categorie(String identifiant, String libelle) {
    }

    /** Range le contenu reçu en quarantaine, hors du dossier. */
    void mettreEnQuarantaine(ContexteAutorisation contexte, PieceDeposeeParLePartenaire depot, byte[] contenu);

    /** Le contenu en quarantaine, déchiffré; la vérification de son empreinte revient à l'appelant. */
    byte[] contenuEnQuarantaine(ContexteAutorisation contexte, PieceDeposeeParLePartenaire depot);

    /** Les catégories actives de pièces jointes. */
    List<Categorie> categories(ContexteAutorisation contexte);

    /** Verse la pièce au dossier de l'usager, sous cet identifiant et dans cette catégorie. */
    void verser(ContexteAutorisation contexte, PieceDeposeeParLePartenaire accepte, byte[] contenu);
}
