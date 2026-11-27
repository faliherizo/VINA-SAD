package ca.vinaitsolution.telesoin.domain.partenaire;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import java.util.List;

/**
 * Port de lecture des catégories de pièces jointes de l'établissement (critère 8.3, ADR-0141) : les règles d'un type
 * de prestataire nomment celles qu'il voit et celles où ses dépôts se versent. Le référentiel appartient au dossier;
 * le module des partenaires n'en lit que les catégories actives, par ce port.
 */
@FunctionalInterface
public interface CategoriesDesPieces {

    /** Les catégories actives de pièces jointes, dans leur ordre. */
    List<DossierPourLesPiecesDeposees.Categorie> categories(ContexteAutorisation contexte);
}
