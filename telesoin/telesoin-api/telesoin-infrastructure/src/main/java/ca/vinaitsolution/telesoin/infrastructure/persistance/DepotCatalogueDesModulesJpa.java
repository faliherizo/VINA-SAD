package ca.vinaitsolution.telesoin.infrastructure.persistance;

import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotCatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleAuCatalogue;
import java.util.List;
import java.util.TreeSet;
import java.util.stream.Collectors;
import org.springframework.stereotype.Repository;
import org.springframework.transaction.annotation.Transactional;

/** Adaptateur JPA du catalogue des modules. */
@Repository
public class DepotCatalogueDesModulesJpa implements DepotCatalogueDesModules {

    private final Repositories.ModuleCatalogueRepository lignes;

    public DepotCatalogueDesModulesJpa(Repositories.ModuleCatalogueRepository lignes) {
        this.lignes = lignes;
    }

    @Override
    @Transactional(readOnly = true)
    public List<ModuleAuCatalogue> tous() {
        return lignes.findAllByOrderByCleAsc().stream()
                .map(DepotCatalogueDesModulesJpa::versDomaine)
                .toList();
    }

    @Override
    @Transactional
    public void enregistrer(List<ModuleAuCatalogue> modules) {
        for (ModuleAuCatalogue module : modules) {
            ModuleCatalogueJpa ligne = lignes.findById(module.cle().valeur())
                    .orElseGet(() -> new ModuleCatalogueJpa(module.cle().valeur(), module.declareA()));
            ligne.decrire(module.version(), module.cleLibelle(), module.socle(),
                    module.dependances().stream().map(CleDeModule::valeur)
                            .collect(Collectors.toCollection(TreeSet::new)),
                    module.retireA());
            lignes.save(ligne);
        }
    }

    private static ModuleAuCatalogue versDomaine(ModuleCatalogueJpa ligne) {
        return new ModuleAuCatalogue(new CleDeModule(ligne.cle()), ligne.version(),
                ligne.cleLibelle(),
                ligne.dependances().stream().map(CleDeModule::new)
                        .collect(Collectors.toCollection(TreeSet::new)),
                ligne.socle(), ligne.declareA(), ligne.retireA());
    }
}
