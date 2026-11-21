package ca.vinaitsolution.telesoin.bdd;

import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.plateforme.ActivationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import ca.vinaitsolution.telesoin.domain.tenant.Etablissement;
import java.time.Instant;
import java.time.LocalDate;
import java.util.Map;
import java.util.TreeMap;
import java.util.UUID;

/**
 * Un établissement neuf par scénario, tous modules actifs — comme
 * {@code SurPostgresReel.nouvelEtablissement()} : chaque scénario s'isole ainsi des autres essais qui
 * partagent la base.
 *
 * <p>Construite par les classes d'étapes à partir des dépôts que cucumber-spring leur injecte : elle
 * n'est pas un composant, et n'entre donc dans aucun contexte Spring.
 */
public class EtablissementsDEssai {

    private final CatalogueDesModules catalogue;
    private final DepotModulesDuTenant modulesDuTenant;
    private final DepotEtablissements etablissements;

    public EtablissementsDEssai(CatalogueDesModules catalogue, DepotModulesDuTenant modulesDuTenant,
                                DepotEtablissements etablissements) {
        this.catalogue = catalogue;
        this.modulesDuTenant = modulesDuTenant;
        this.etablissements = etablissements;
    }

    public IdentifiantEtablissement nouveau() {
        return nouveauSans(null);
    }

    /** Un établissement neuf où tous les modules sont actifs, sauf celui-ci (et ceux qui le requièrent). */
    public IdentifiantEtablissement nouveauSans(String moduleEteint) {
        IdentifiantEtablissement code =
                new IdentifiantEtablissement("B-" + UUID.randomUUID().toString().substring(0, 8));
        etablissements.enregistrer(Etablissement.inscrire(code, "Établissement de scénario " + code,
                "essai.bdd", Instant.now()));
        Map<CleDeModule, ActivationDeModule> tous = new TreeMap<>();
        catalogue.modules().stream().filter(module -> !module.socle())
                .filter(module -> !module.cle().equals(moduleEteint == null ? null : new CleDeModule(moduleEteint)))
                .forEach(module ->
                tous.put(module.cle(), new ActivationDeModule(module.cle(), LocalDate.of(2000, 1, 1), null)));
        modulesDuTenant.enregistrer(new ModulesDuTenant(code, tous));
        return code;
    }
}
