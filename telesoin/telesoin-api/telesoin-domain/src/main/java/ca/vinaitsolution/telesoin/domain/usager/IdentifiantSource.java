package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;
import ca.vinaitsolution.telesoin.domain.referentiel.IdentifiantValeur;
import java.util.function.Function;

/**
 * Un identifiant que l'usager porte dans un autre système (critères 3.2 et 3.3 du Devis) : son
 * numéro I-CLSC, son identifiant à l'index patient maître, un ancien numéro de dossier.
 *
 * <p>Le système est une valeur de référentiel : l'établissement déclare les siens, et un nouveau
 * système ne demande aucune livraison. Aucun connecteur ne les alimente encore (lot J) : ils se
 * saisissent, et la recherche les retrouve. Une même valeur ne désigne qu'un usager par système
 * dans l'établissement — c'est ce qui en fait un identifiant.
 *
 * @param systeme système qui a attribué l'identifiant (référentiel {@code systeme-source})
 * @param valeur  l'identifiant tel que ce système l'écrit, sans ses blancs de bord
 */
public record IdentifiantSource(IdentifiantValeur systeme, String valeur) {

    public IdentifiantSource {
        if (systeme == null) {
            throw new RegleMetierViolee("refus.domaine.usager.identifiant-source-nomme-systeme-attribue",
                    "Un identifiant source nomme le système qui l'a attribué.");
        }
        valeur = SaisieDeFiche.exige(valeur, 64, "La valeur de l'identifiant source");
    }

    /** L'identifiant en une ligne, telle que l'historique la conserve. */
    public String enClair(Function<IdentifiantValeur, String> libelle) {
        return libelle.apply(systeme) + " : " + valeur;
    }
}
