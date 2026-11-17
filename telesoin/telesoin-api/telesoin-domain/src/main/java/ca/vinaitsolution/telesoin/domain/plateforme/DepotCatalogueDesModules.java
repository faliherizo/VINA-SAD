package ca.vinaitsolution.telesoin.domain.plateforme;

import java.util.List;

/** Catalogue persisté. Aucune suppression : le port ne l'offre pas (RG-103-4). */
public interface DepotCatalogueDesModules {

    List<ModuleAuCatalogue> tous();

    /** Écrit chaque ligne : création si la clé est nouvelle, remplacement sinon. */
    void enregistrer(List<ModuleAuCatalogue> lignes);
}
