package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee;

/**
 * Territoire de desserte d'un établissement — un réseau local de services (RLS) au sens du Devis
 * (section 8 de l'avis, critères 1.3 et 12.1 du Devis).
 *
 * <p>Le territoire <strong>n'est pas une barrière de cloisonnement</strong> : c'est l'établissement
 * qui l'est, et lui seul (décision AD-05). Ajouter une seconde barrière au territoire ferait
 * disparaître des usagers de la vue d'un intervenant qui a pourtant le droit de les voir — un
 * remplaçant, une garde de fin de semaine, un transfert entre CLSC — et la parade serait aussitôt
 * de donner à tout le monde tous les territoires, ce qui viderait le mécanisme de son sens. Limiter
 * l'accès par territoire reste donc un réglage de l'établissement, éteint par défaut (QR-06, ADR-0197 :
 * {@link LimitationAuTerritoire}).
 *
 * <p>Le territoire est donc un <strong>axe de filtrage, d'agrégation et de paramétrage</strong> :
 * il structure les rapports et les listes, et un paramètre peut y valoir autrement qu'ailleurs dans
 * l'établissement (ADR-0024). Il se <strong>désactive</strong> sans jamais se supprimer : les
 * usagers, unités et paramètres qui le nomment restent lisibles.
 */
public record Territoire(String code, IdentifiantEtablissement etablissement, String libelle,
                         boolean actif) {

    public Territoire {
        if (code == null || code.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.code-territoire-obligatoire",
                    "Le code du territoire est obligatoire.");
        }
        if (etablissement == null) {
            throw new RegleMetierViolee("refus.domaine.organisation.territoire-appartient-toujours-etablissement",
                    "Un territoire appartient toujours à un établissement.");
        }
        if (libelle == null || libelle.isBlank()) {
            throw new RegleMetierViolee("refus.domaine.organisation.libelle-territoire-obligatoire",
                    "Le libellé du territoire est obligatoire.");
        }
        code = code.trim().toUpperCase();
        libelle = libelle.trim();
    }

    /** Un territoire déclaré est actif : on ne crée pas une structure pour la laisser dormante. */
    public Territoire(String code, IdentifiantEtablissement etablissement, String libelle) {
        this(code, etablissement, libelle, true);
    }

    public Territoire renomme(String nouveauLibelle) {
        return new Territoire(code, etablissement, nouveauLibelle, actif);
    }

    /**
     * Retire le territoire des choix offerts. Ce qui le nomme déjà — usagers, unités, paramètres —
     * le garde : réécrire leur rattachement en silence ferait mentir les rapports passés.
     */
    public Territoire desactive() {
        return new Territoire(code, etablissement, libelle, false);
    }

    public Territoire reactive() {
        return new Territoire(code, etablissement, libelle, true);
    }
}
