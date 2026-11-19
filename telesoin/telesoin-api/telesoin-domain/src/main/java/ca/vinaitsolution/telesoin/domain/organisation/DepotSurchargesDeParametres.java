package ca.vinaitsolution.telesoin.domain.organisation;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import java.util.List;

/**
 * Port de l'historique des surcharges locales de paramètres (ADR-0024) : on y ajoute, on n'y modifie
 * ni n'y retire rien — comme l'historique de l'établissement (DYN-05).
 */
public interface DepotSurchargesDeParametres {

    /** Toutes les surcharges du module dans l'établissement, tous lieux confondus. */
    List<SurchargeDeParametre> historique(IdentifiantEtablissement etablissement, CleDeModule module);

    void ajouter(IdentifiantEtablissement etablissement, SurchargeDeParametre surcharge);
}
