package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotCatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleAuCatalogue;
import java.time.Clock;
import java.util.List;

/**
 * Au démarrage, aligne le catalogue persisté sur les modules déclarés par le code (US-103).
 *
 * <p>Aucun contexte d'autorisation : c'est le déploiement qui agit, non une personne. Idempotent —
 * deux démarrages successifs de la même version écrivent les mêmes lignes.
 */
public class SynchroniserLeCatalogue {

    private final CatalogueDesModules catalogue;
    private final DepotCatalogueDesModules depot;
    private final TraductionDesLibelles traduction;
    private final Clock horloge;

    public SynchroniserLeCatalogue(CatalogueDesModules catalogue, DepotCatalogueDesModules depot,
                                   TraductionDesLibelles traduction, Clock horloge) {
        this.catalogue = catalogue;
        this.depot = depot;
        this.traduction = traduction;
        this.horloge = horloge;
    }

    /**
     * @return les modules retirés du code, pour que l'exploitation en soit avertie (RG-103-5)
     * @throws LibelleManquant si un module déclaré n'a pas de libellé : rien n'est alors écrit
     */
    public List<ModuleAuCatalogue> executer() {
        catalogue.modules().forEach(module -> {
            if (traduction.traduire(module.cleLibelle()).isEmpty()) {
                throw new LibelleManquant(module.cle().valeur(), module.cleLibelle());
            }
        });
        List<ModuleAuCatalogue> lignes = catalogue.rapprocher(depot.tous(), horloge.instant());
        depot.enregistrer(lignes);
        return lignes.stream().filter(ModuleAuCatalogue::estRetire).toList();
    }
}
