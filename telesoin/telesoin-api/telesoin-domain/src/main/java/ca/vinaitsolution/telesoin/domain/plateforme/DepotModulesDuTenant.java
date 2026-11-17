package ca.vinaitsolution.telesoin.domain.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;

/** Modules offerts à chaque tenant. */
public interface DepotModulesDuTenant {

    /** État du tenant; un tenant sans aucune activation rend un état vide, jamais une absence. */
    ModulesDuTenant de(IdentifiantEtablissement etablissement);

    /** Remplace l'état du tenant par celui-ci. */
    void enregistrer(ModulesDuTenant modules);
}
