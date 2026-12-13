package ca.vinaitsolution.telesoin.domain.identite;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import java.util.List;
import java.util.UUID;

/**
 * Port des correspondances entre groupes du fournisseur et rôles (ADR-0249).
 *
 * <p>Sans contexte d'autorisation : elles se lisent aussi pendant la connexion, avant qu'un contexte existe. Chaque
 * méthode reste bornée à l'établissement nommé.
 */
public interface DepotCorrespondancesDeGroupes {

    /** Les correspondances non retirées de l'établissement, des plus anciennes aux plus récentes. */
    List<CorrespondanceDeGroupe> enVigueur(IdentifiantEtablissement etablissement);

    void declarer(CorrespondanceDeGroupe correspondance);

    /** Retire une correspondance : elle reste au registre, datée et signée (FONC-T02). */
    void retirer(IdentifiantEtablissement etablissement, UUID identifiant, SignatureDeVersion retrait);
}
