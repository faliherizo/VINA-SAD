package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.PlanDeNavigation;
import ca.vinaitsolution.telesoin.domain.plateforme.Surface;
import java.time.LocalDate;
import java.util.List;

/**
 * US-105 (DYN-09, FONC-T06) — les écrans qu'une personne peut ouvrir, calculés par le serveur.
 *
 * <p>Le menu suit la même règle que la garde des modules : un module socle est toujours offert, un
 * autre seulement s'il est actif ce jour-là pour l'établissement (RG-104-3, RG-104-8). Calculé ici, le menu ne peut pas
 * proposer un écran dont l'API refuserait toutes les actions.
 *
 * <p>Ouvert à toute personne authentifiée : chacun a le droit de savoir ce qu'il peut ouvrir. Dans
 * le paquet {@code plateforme}, il échappe à la garde des modules — il en est le reflet.
 */
public class CalculerLaNavigation {

    private final PlanDeNavigation plan;
    private final CatalogueDesModules catalogue;
    private final DepotModulesDuTenant depot;
    private final CalendrierDesEtablissements calendrier;

    public CalculerLaNavigation(PlanDeNavigation plan, CatalogueDesModules catalogue,
                                DepotModulesDuTenant depot, CalendrierDesEtablissements calendrier) {
        this.plan = plan;
        this.catalogue = catalogue;
        this.depot = depot;
        this.calendrier = calendrier;
    }

    /** Un écran ouvert : son chemin, et le module qui le fournit. */
    public record VueEcran(String chemin, String module) {
    }

    public List<VueEcran> executer(ContexteAutorisation contexte, Surface surface) {
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        ModulesDuTenant modules = depot.de(contexte.etablissement());
        return plan.ouverts(surface, contexte,
                        cle -> modules.estActif(cle, aujourdHui, catalogue))
                .stream()
                .map(ecran -> new VueEcran(ecran.chemin(), ecran.module().valeur()))
                .toList();
    }
}
