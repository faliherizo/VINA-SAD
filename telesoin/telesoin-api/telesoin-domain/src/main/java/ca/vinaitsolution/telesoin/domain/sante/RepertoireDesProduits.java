package ca.vinaitsolution.telesoin.domain.sante;

import java.util.List;
import java.util.Optional;

/**
 * Port de consultation du répertoire des médicaments.
 *
 * <p>Aucun {@code ContexteAutorisation} en paramètre, et c'est la seule exception du dossier de
 * santé : le répertoire est un référentiel public, identique pour tous les locataires (AD-35). Il ne
 * contient aucun renseignement de santé — seulement des noms de produits.
 */
public interface RepertoireDesProduits {

    /** Recherche par dénomination ou nom générique, pour l'autocomplétion. */
    List<ProduitDuRepertoire> rechercher(String terme, int limite);

    Optional<ProduitDuRepertoire> parCode(String code);
}
