package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.application.journal.EtablissementVise;
import ca.vinaitsolution.telesoin.application.journal.Journalise;
import ca.vinaitsolution.telesoin.domain.journal.ActeJournalise;
import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.partage.IdentifiantEtablissement;
import ca.vinaitsolution.telesoin.domain.partage.ParametreDeRefus;
import ca.vinaitsolution.telesoin.domain.partage.RessourceIntrouvable;
import ca.vinaitsolution.telesoin.domain.partage.Role;
import ca.vinaitsolution.telesoin.domain.plateforme.ActivationDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.DescripteurDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.tenant.DepotEtablissements;
import java.time.LocalDate;
import java.util.List;

/**
 * US-104 — l'exploitant choisit les modules offerts à chaque établissement.
 *
 * <p>Seule l'exploitation de la plateforme les active : c'est l'objet du contrat de l'établissement,
 * pas une préférence de son administration.
 *
 * <p>Les dates d'activation et de désactivation sont des jours civils de l'établissement visé
 * (DYN-05) : « à partir d'aujourd'hui » veut dire son aujourd'hui, qui n'est pas forcément celui de
 * l'exploitant qui saisit.
 */
public class GererLesModulesDuTenant {

    private final DepotEtablissements etablissements;
    private final DepotModulesDuTenant depot;
    private final CatalogueDesModules catalogue;
    private final CalendrierDesEtablissements calendrier;

    public GererLesModulesDuTenant(DepotEtablissements etablissements, DepotModulesDuTenant depot,
                                   CatalogueDesModules catalogue, CalendrierDesEtablissements calendrier) {
        this.etablissements = etablissements;
        this.depot = depot;
        this.catalogue = catalogue;
        this.calendrier = calendrier;
    }

    /**
     * @param actif  actif aujourd'hui
     * @param du     début de la période d'activation connue, s'il y en a une
     * @param au     fin de cette période, si elle est fermée
     */
    public record VueModuleDuTenant(String cle, boolean socle, boolean actif, LocalDate du,
                                    LocalDate au, List<String> dependances) {
    }

    public List<VueModuleDuTenant> lister(ContexteAutorisation contexte, String code) {
        exigerExploitation(contexte);
        ModulesDuTenant modules = charger(code);
        LocalDate aujourdHui = calendrier.aujourdHui(modules.etablissement());
        return catalogue.modules().stream()
                .map(module -> versVue(module, modules, aujourdHui))
                .toList();
    }

    @Journalise(ActeJournalise.ADMINISTRER_LES_MODULES)
    public void activer(ContexteAutorisation contexte, @EtablissementVise String code, String cle,
                        LocalDate du) {
        exigerExploitation(contexte);
        ModulesDuTenant modules = charger(code);
        depot.enregistrer(modules.activer(new CleDeModule(cle), dateOuAujourdhui(modules, du), catalogue));
    }

    @Journalise(ActeJournalise.ADMINISTRER_LES_MODULES)
    public void desactiver(ContexteAutorisation contexte, @EtablissementVise String code, String cle,
                           LocalDate aPartirDu) {
        exigerExploitation(contexte);
        ModulesDuTenant modules = charger(code);
        depot.enregistrer(modules.desactiver(new CleDeModule(cle), dateOuAujourdhui(modules, aPartirDu), catalogue));
    }

    /*
     * Le super-administrateur n'a pas de permission d'établissement : sa vérification reste par rôle
     * codé, une seule fois pour les trois fonctions (cliquet de PermissionsDesModelesTest).
     */
    private static void exigerExploitation(ContexteAutorisation contexte) {
        contexte.exigerUnDes(Role.ROLE_TS_SUPER_ADMIN);
    }

    private LocalDate dateOuAujourdhui(ModulesDuTenant modules, LocalDate date) {
        return date == null ? calendrier.aujourdHui(modules.etablissement()) : date;
    }

    private ModulesDuTenant charger(String code) {
        IdentifiantEtablissement etablissement = new IdentifiantEtablissement(code);
        if (etablissements.parIdentifiant(etablissement).isEmpty()) {
            throw new RessourceIntrouvable("refus.application.plateforme.aucun-etablissement-inscrit-sous-code",
                    "Aucun établissement inscrit sous le code « {{code}} ».",
                    ParametreDeRefus.texte("code", String.valueOf(code)));
        }
        return depot.de(etablissement);
    }

    private VueModuleDuTenant versVue(DescripteurDeModule module, ModulesDuTenant modules,
                                      LocalDate aujourdHui) {
        var activation = modules.activationDe(module.cle());
        return new VueModuleDuTenant(module.cle().valeur(), module.socle(),
                modules.estActif(module.cle(), aujourdHui, catalogue),
                activation.map(ActivationDeModule::du).orElse(null),
                activation.flatMap(ActivationDeModule::fin).orElse(null),
                module.dependances().stream().map(CleDeModule::valeur).toList());
    }
}
