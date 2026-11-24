package ca.vinaitsolution.telesoin.domain.libelle;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import java.util.List;

/**
 * Port de l'historique des surcharges de libellés d'un établissement (critère 1.2, ADR-0087) : on y
 * ajoute, on n'y modifie ni n'y retire rien.
 */
public interface DepotSurchargesDeLibelles {

    /** Toutes les surcharges de l'établissement, de la plus ancienne à la plus récente. */
    List<SurchargeDeLibelle> historique(IdentifiantEtablissement etablissement);

    void ajouter(IdentifiantEtablissement etablissement, SurchargeDeLibelle surcharge);
}
