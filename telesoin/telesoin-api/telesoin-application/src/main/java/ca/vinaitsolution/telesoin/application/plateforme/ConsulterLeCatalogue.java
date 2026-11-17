package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import java.util.Optional;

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
    private final CatalogueDesModules catalogue;

    public ConsulterLeCatalogue(DepotCatalogueDesModules depot, TraductionDesLibelles traduction,
                                CatalogueDesModules catalogue) {
        this.depot = depot;
        this.traduction = traduction;
        this.catalogue = catalogue;
    }

    /**
     * @param permissions  permissions offertes (DYN-SA-04) — vides pour un module retiré, dont le
     *                     code n'existe plus pour les déclarer
     * @param referentiels types de référentiels fournis
     * @param reglages     champs de configuration par établissement (DYN-SA-05)
     */
    public record VueModule(String cle, String libelle, String version, List<String> dependances,
                            boolean socle, Instant declareA, Instant retireA, List<String> permissions,
                            List<String> referentiels, List<VueChamp> reglages) {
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
        Optional<DescripteurDeModule> declare = catalogue.modules().stream()
                .filter(descripteur -> descripteur.cle().equals(module.cle()))
                .findFirst();
        return new VueModule(module.cle().valeur(),
                traduction.traduire(module.cleLibelle()).orElse(module.cle().valeur()),
                module.version(), module.dependances().stream().map(CleDeModule::valeur).toList(),
                module.socle(), module.declareA(), module.retireA(),
                declare.map(d -> List.copyOf(d.permissions())).orElse(List.of()),
                declare.map(d -> List.copyOf(d.referentiels())).orElse(List.of()),
                declare.map(d -> VueChamp.de(d.configuration())).orElse(List.of()));
    }
}
