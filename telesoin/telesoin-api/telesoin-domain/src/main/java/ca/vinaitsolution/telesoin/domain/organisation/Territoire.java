package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Territoire de desserte d'un établissement (section 8 de l'avis).
 *
 * <p>Le territoire <strong>n'est pas une barrière de cloisonnement</strong> : c'est l'établissement
 * qui l'est, et lui seul (décision AD-05). Ajouter une seconde barrière au territoire ferait
 * disparaître des usagers de la vue d'un intervenant qui a pourtant le droit de les voir — un
 * remplaçant, une garde de fin de semaine, un transfert entre CLSC — et la parade serait aussitôt
 * de donner à tout le monde tous les territoires, ce qui viderait le mécanisme de son sens.
 *
 * <p>Le territoire est donc un <strong>axe de filtrage et d'agrégation</strong> : il structure les
 * rapports et les listes, il ne refuse rien.
 */
public record Territoire(String code, IdentifiantEtablissement etablissement, String libelle) {

    public Territoire {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("Le code du territoire est obligatoire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("Un territoire appartient toujours à un établissement.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("Le libellé du territoire est obligatoire.");
        }
        code = code.trim().toUpperCase();
        libelle = libelle.trim();
    }
}
