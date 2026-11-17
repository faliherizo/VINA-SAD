package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotCatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleAuCatalogue;
import java.time.Instant;
import java.util.List;

/** US-103 — l'exploitant consulte ce que la version déployée sait offrir, en lecture seule. */
public class ConsulterLeCatalogue {

    private final DepotCatalogueDesModules depot;
    private final TraductionDesLibelles traduction;

    public ConsulterLeCatalogue(DepotCatalogueDesModules depot, TraductionDesLibelles traduction) {
        this.depot = depot;
        this.traduction = traduction;
    }

    public record VueModule(String cle, String libelle, String version, List<String> dependances,
                            boolean socle, Instant declareA, Instant retireA) {
    }

    public List<VueModule> executer(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        return depot.tous().stream().map(this::versVue).toList();
    }

    /**
     * Un module retiré peut avoir perdu sa traduction avec son code : sa clé s'affiche alors, plutôt
     * que de rendre tout le catalogue illisible. Un module déclaré, lui, est traduit — le démarrage
     * le vérifie.
     */
    private VueModule versVue(ModuleAuCatalogue module) {
        return new VueModule(module.cle().valeur(),
                traduction.traduire(module.cleLibelle()).orElse(module.cle().valeur()),
                module.version(), module.dependances().stream().map(CleDeModule::valeur).toList(),
                module.socle(), module.declareA(), module.retireA());
    }
}
