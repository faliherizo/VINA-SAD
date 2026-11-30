package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeFonctionnalite;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.OffreDesFonctionnalites;
import java.util.SortedSet;
import java.util.TreeSet;
import java.util.function.Predicate;

/**
 * US-567, ADR-0167 — une fonctionnalité est offerte si son module l'est, et si l'exploitation ne l'a pas retirée à
 * l'établissement dans les réglages du module.
 *
 * <p>Même règle pour l'API, qui refuse (404), et pour l'interface, qui retire ce que l'API refuserait : elle lit
 * {@link #offertes} au même endroit que les modules offerts.
 */
public class GardeDesFonctionnalites implements OffreDesFonctionnalites {

    private final GardeDesModules modules;
    private final CatalogueDesModules catalogue;
    private final DepotConfigurationsDesModules reglages;

    public GardeDesFonctionnalites(GardeDesModules modules, CatalogueDesModules catalogue,
                                   DepotConfigurationsDesModules reglages) {
        this.modules = modules;
        this.catalogue = catalogue;
        this.reglages = reglages;
    }

    @Override
    public boolean estOfferte(ContexteAutorisation contexte, CleDeFonctionnalite fonctionnalite) {
        return modules.estActif(contexte, fonctionnalite.module())
                && !estRetiree(contexte.etablissement(), declarant(fonctionnalite), fonctionnalite);
    }

    /** Les fonctionnalités offertes à l'établissement, parmi celles que déclarent ses modules actifs. */
    public SortedSet<CleDeFonctionnalite> offertes(ContexteAutorisation contexte) {
        Predicate<CleDeModule> actif = modules.modulesOfferts(contexte);
        TreeSet<CleDeFonctionnalite> offertes = new TreeSet<>();
        for (DescripteurDeModule module : catalogue.modules()) {
            if (module.fonctionnalites().isEmpty() || !actif.test(module.cle())) {
                continue;
            }
            module.fonctionnalites().stream()
                    .filter(fonctionnalite -> !estRetiree(contexte.etablissement(), module, fonctionnalite))
                    .forEach(offertes::add);
        }
        return offertes;
    }

    private boolean estRetiree(IdentifiantEtablissement etablissement, DescripteurDeModule module,
                               CleDeFonctionnalite fonctionnalite) {
        return !module.configuration().appliquer(module.cle(), reglages.saisieDe(etablissement, module.cle()))
                .booleen(fonctionnalite.reglage());
    }

    /*
     * Une fonctionnalité que le code exige sans que son module la déclare est une erreur de programmation, non un
     * refus : FonctionnalitesDeclareesArchitectureTest la détecte avant le déploiement.
     */
    private DescripteurDeModule declarant(CleDeFonctionnalite fonctionnalite) {
        DescripteurDeModule module = catalogue.descripteur(fonctionnalite.module());
        if (!module.fonctionnalites().contains(fonctionnalite)) {
            throw new IllegalStateException("Fonctionnalité non déclarée par son module : " + fonctionnalite);
        }
        return module;
    }
}
