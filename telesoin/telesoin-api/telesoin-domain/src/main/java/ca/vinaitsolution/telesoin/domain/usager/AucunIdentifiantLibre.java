package ca.vinaitsolution.telesoin.domain.usager;

import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Aucun identifiant de connexion libre n'a pu être tiré (US-643) : à 50 bits, trois tirages tous déjà pris trahissent
 * un aléa défaillant, non la malchance. L'activation s'arrête plutôt que d'ouvrir un compte sous un identifiant prévisible.
 */
public class AucunIdentifiantLibre extends RegleMetierViolee {

    public AucunIdentifiantLibre() {
        super("refus.domaine.usager.aucun-identifiant-libre",
                "Aucun identifiant de connexion libre n'a pu être attribué. Réessayez dans un instant.");
    }
}
