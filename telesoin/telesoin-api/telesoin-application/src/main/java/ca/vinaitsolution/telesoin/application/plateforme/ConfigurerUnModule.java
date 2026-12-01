package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.partage.SignatureDeVersion;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ConfigurationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotConfigurationsDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.VersionDeReglages;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.Clock;
import java.time.Instant;
import java.util.HashMap;
import java.util.List;
import java.util.Map;
import java.util.function.Function;

/**
 * DYN-SA-05 — l'exploitant règle un module pour un établissement, selon le schéma que le module
 * déclare.
 *
 * <p>La saisie est validée par le domaine avant d'être enregistrée : une valeur hors bornes, un
 * réglage inconnu du module sont refusés avec leur raison, jamais tronqués ni ignorés.
 *
 * <p>FONC-T05 : chaque enregistrement qui change une valeur publie une version signée des réglages;
 * l'historique accompagne la configuration, du plus récent au plus ancien.
 */
public class ConfigurerUnModule {

    private final DepotEtablissements etablissements;
    private final CatalogueDesModules catalogue;
    private final DepotConfigurationsDesModules depot;
    private final Clock horloge;
    private final TraductionDesLibelles traduction;

    public ConfigurerUnModule(DepotEtablissements etablissements, CatalogueDesModules catalogue,
                              DepotConfigurationsDesModules depot, Clock horloge, TraductionDesLibelles traduction) {
        this.etablissements = etablissements;
        this.catalogue = catalogue;
        this.depot = depot;
        this.horloge = horloge;
        this.traduction = traduction;
    }

    /** Une version publiée des réglages : ses valeurs, et qui l'a signée quand. */
    public record VueVersion(int numero, Map<String, String> valeurs, String signePar, Instant signeLe) {
    }

    /** Les champs du schéma, la valeur en vigueur de chacun — saisie ou par défaut —, et l'historique. */
    public record VueConfiguration(String module, List<VueChamp> champs, Map<String, String> valeurs,
                                   List<VueVersion> historique) {
    }

    public VueConfiguration consulter(ContexteAutorisation contexte, String code, String cle) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = etablissement(code);
        DescripteurDeModule module = module(cle);
        return vue(module, enVigueur(etablissement, module), historique(etablissement, module));
    }

    @Journalise(ActeJournalise.ADMINISTRER_LES_MODULES)
    public VueConfiguration configurer(ContexteAutorisation contexte, @EtablissementVise String code,
                                       String cle, Map<String, String> saisie) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
        IdentifiantEtablissement etablissement = etablissement(code);
        DescripteurDeModule module = module(cle);
        ConfigurationDeModule configuration = module.configuration().appliquer(module.cle(), saisie);
        depot.enregistrer(etablissement, configuration,
                new SignatureDeVersion(contexte.identifiantUtilisateur(), horloge.instant()));
        return vue(module, configuration, historique(etablissement, module));
    }

    /**
     * Configuration en vigueur, pour les cas d'utilisation qui la lisent : la saisie, revalidée par
     * le schéma courant et complétée de ses défauts.
     */
    public ConfigurationDeModule enVigueur(IdentifiantEtablissement etablissement, CleDeModule cle) {
        return enVigueur(etablissement, module(cle.valeur()));
    }

    private ConfigurationDeModule enVigueur(IdentifiantEtablissement etablissement,
                                            DescripteurDeModule module) {
        return module.configuration().appliquer(module.cle(), depot.saisieDe(etablissement, module.cle()));
    }

    private List<VueVersion> historique(IdentifiantEtablissement etablissement, DescripteurDeModule module) {
        return depot.versions(etablissement, module.cle()).stream().map(ConfigurerUnModule::vue).toList().reversed();
    }

    private static VueVersion vue(VersionDeReglages version) {
        return new VueVersion(version.numero(), version.valeurs(), version.signature().par(),
                version.signature().le());
    }

    private VueConfiguration vue(DescripteurDeModule module, ConfigurationDeModule configuration,
                                 List<VueVersion> historique) {
        return new VueConfiguration(module.cle().valeur(), VueChamp.de(module.configuration(), libelles(module)),
                configuration.valeurs(), historique);
    }

    /*
     * Une fonctionnalité (US-567) se présente à l'exploitation par son nom traduit — « Messagerie avec l'usager et
     * le proche » —, non par la clé de son réglage; les autres réglages gardent leur clé, comme avant.
     */
    private Function<String, String> libelles(DescripteurDeModule module) {
        Map<String, String> parReglage = new HashMap<>();
        module.fonctionnalites().forEach(fonctionnalite -> parReglage.put(fonctionnalite.reglage(),
                traduction.traduire("fonctionnalite." + fonctionnalite.valeur() + ".libelle")
                        .orElse(fonctionnalite.valeur())));
        return cle -> parReglage.getOrDefault(cle, cle);
    }

    private DescripteurDeModule module(String cle) {
        return catalogue.modules().stream()
                .filter(module -> module.cle().valeur().equals(cle))
                .findFirst()
                .orElseThrow(() -> new RessourceIntrouvable("refus.application.plateforme.aucun-module-version-deployee",
                        "Aucun module « {{cle}} » dans la version déployée.",
                        ParametreDeRefus.texte("cle", String.valueOf(cle))));
    }

    private IdentifiantEtablissement etablissement(String code) {
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.plateforme.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return etablissement;
    }
}
