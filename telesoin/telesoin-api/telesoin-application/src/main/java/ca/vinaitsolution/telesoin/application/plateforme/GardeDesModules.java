package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import ca.vinaitsolution.telesoin.domain.plateforme.ModuleInactif;
import ca.vinaitsolution.telesoin.domain.plateforme.ModulesDuTenant;
import java.time.LocalDate;
import java.util.Optional;
import java.util.function.Predicate;
import java.util.regex.Matcher;
import java.util.regex.Pattern;

/**
 * Garde unique des modules (ADR-0005 §6.3) : un cas d'utilisation n'agit que si le module qui le
 * possède est actif pour l'établissement du contexte, ce jour-là.
 *
 * <p>Le module est déduit du <strong>paquet</strong> du cas d'utilisation, à partir des contextes
 * que chaque module déclare : aucun cas d'utilisation n'a à se souvenir de son module, et un
 * nouveau cas d'utilisation est gardé dès qu'il est écrit. Les modules socles passent toujours.
 *
 * <p>« Ce jour-là » est le jour civil de l'établissement (DYN-05) : un module activé le 1er mars
 * s'ouvre à minuit à l'heure de l'établissement, non à minuit à l'heure du serveur.
 */
public class GardeDesModules {

    private static final Pattern CONTEXTE =
            Pattern.compile("^ca\\.vinaitsolution\\.telesoin\\.application\\.(\\w+)(?:\\..*)?$");

    private final CatalogueDesModules catalogue;
    private final DepotModulesDuTenant depot;
    private final CalendrierDesEtablissements calendrier;

    public GardeDesModules(CatalogueDesModules catalogue, DepotModulesDuTenant depot,
                           CalendrierDesEtablissements calendrier) {
        this.catalogue = catalogue;
        this.depot = depot;
        this.calendrier = calendrier;
    }

    /** @throws ModuleInactif si le module du cas d'utilisation n'est pas offert à l'établissement */
    public void exigerActif(ContexteAutorisation contexte, Class<?> casDUtilisation) {
        Optional<CleDeModule> module = moduleDe(casDUtilisation);
        if (module.isEmpty() || catalogue.estSocle(module.get())) {
            return;
        }
        if (!estActif(contexte, module.get())) {
            throw new ModuleInactif(module.get());
        }
    }

    /**
     * Garde explicite, quand le module ne se déduit pas du paquet : un référentiel appartient au
     * module qui le déclare, non au module socle qui l'administre.
     */
    public void exigerActif(ContexteAutorisation contexte, CleDeModule module) {
        if (!estActif(contexte, module)) {
            throw new ModuleInactif(module);
        }
    }

    public boolean estActif(ContexteAutorisation contexte, CleDeModule module) {
        return depot.de(contexte.etablissement()).estActif(module, calendrier.aujourdHui(contexte.etablissement()),
                catalogue);
    }

    /**
     * Les modules offerts à l'établissement ce jour-là, lus une seule fois.
     *
     * <p>Pour filtrer de nombreux éléments d'un coup — les sections du mode d'emploi — sans relire
     * l'état de l'établissement à chacun.
     */
    public Predicate<CleDeModule> modulesOfferts(ContexteAutorisation contexte) {
        ModulesDuTenant modules = depot.de(contexte.etablissement());
        LocalDate aujourdHui = calendrier.aujourdHui(contexte.etablissement());
        return cle -> modules.estActif(cle, aujourdHui, catalogue);
    }

    /**
     * Module propriétaire du paquet; vide hors de la couche application. Un contexte que nul ne
     * revendique n'existe pas : le test d'architecture des modules l'interdit.
     */
    Optional<CleDeModule> moduleDe(Class<?> casDUtilisation) {
        Matcher correspondance = CONTEXTE.matcher(casDUtilisation.getPackageName());
        if (!correspondance.matches()) {
            return Optional.empty();
        }
        return catalogue.proprietaireDe(correspondance.group(1));
    }
}
