package ca.vinaitsolution.telesoin.application.exercice;

import ca.vinaitsolution.telesoin.domain.exercice.NatureDeConsignation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Le catalogue d'une catégorie d'information clinique (Devis 4.1; ADR-0039, ADR-0056) : ce qu'une règle de
 * consignation de cette nature peut désigner.
 *
 * <p>Chaque module apporte le catalogue de ce qu'il consigne — types de note et de plan, formulaires,
 * paramètres mesurés —, que l'administration de la consignation reçoit tous sans en requérir aucun : une
 * catégorie nouvelle s'ajoute par un catalogue de plus, sans modifier l'administration. Une référence que
 * son catalogue ne connaît pas est refusée à l'enregistrement de la règle, en clair (422) : une faute de
 * frappe ferait sinon une règle qui ne s'applique à rien, sans erreur nulle part.
 */
public interface CatalogueDeConsignation {

    /** La nature dont ce catalogue vérifie les références. */
    NatureDeConsignation nature();

    /** Ce que l'établissement offre aujourd'hui pour cette nature, pour que l'écran le propose. */
    List<ReferenceConsignable> references(IdentifiantEtablissement etablissement);

    /**
     * La référence saisie, sous sa forme enregistrée, si le catalogue la connaît.
     *
     * @throws ca.vinaitsolution.telesoin.domain.partage.RegleMetierViolee si elle est mal formée ou inconnue
     */
    String exigerConnue(IdentifiantEtablissement etablissement, String saisie);

    /**
     * Une référence offerte : ce qu'une règle enregistre, et ce que l'écran en affiche.
     *
     * @param actif faux pour une valeur désactivée, qui se relit sans plus se proposer
     */
    record ReferenceConsignable(NatureDeConsignation nature, String reference, String libelle, boolean actif) {
    }
}
