package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port des liaisons institutionnelles préparées par l'administration (ADR-0261).
 *
 * <p>Sans contexte d'autorisation, comme {@link DepotLiaisonsInstitutionnelles} : la liaison préparée se lit et se clôt
 * pendant la connexion, avant qu'un contexte existe. Chaque méthode reste bornée à l'établissement nommé.
 */
public interface DepotLiaisonsPreparees {

    /** Les liaisons ouvertes (non closes, échues comprises) de l'établissement, des plus anciennes aux plus récentes. */
    List<LiaisonPreparee> ouvertes(IdentifiantEtablissement etablissement);

    /** Inscrit une liaison neuve, ou la clôture d'une existante; la base refuse deux liaisons ouvertes par compte. */
    void enregistrer(LiaisonPreparee liaison);
}
