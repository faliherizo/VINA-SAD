package ca.vinaitsolution.telesoin.application.conservation;

import ca.vinaitsolution.telesoin.domain.conservation.CategorieDeConservation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Les catégories du calendrier de conservation d'un établissement, lues dans son référentiel
 * « categorie-de-conservation » (semé à la première lecture). Port étroit : la conservation n'a besoin
 * que de la liste, non de l'administration du référentiel.
 */
@FunctionalInterface
public interface CategoriesDeConservation {

    List<CategorieDeConservation> de(IdentifiantEtablissement etablissement);
}
