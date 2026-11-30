package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.CalendrierDesEtablissements;
import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import java.util.List;
import java.util.SortedSet;
import java.util.TreeSet;

/**
 * FONC-T06 — les modules offerts, ce jour-là, à l'établissement de la personne connectée.
 *
 * <p>La navigation dit quels <em>écrans</em> s'ouvrent; elle ne dit rien d'un module qui n'a pas
 * d'écran à lui — l'assistance IA vit dans la messagerie, le contenu éducatif dans le dossier. Sans
 * cette lecture, l'interface affichait ces sous-parties et ne découvrait le refus qu'à la première
 * requête. La règle est celle de la garde des modules (socle toujours offert, autorisation d'IA
 * comprise) : l'interface ne masque que ce que l'API refuserait.
 *
 * <p>Ouvert à toute personne authentifiée, et limité à son propre établissement : ce que son
 * établissement offre, chacun le constate déjà en l'utilisant. Les dates d'effet, les modules d'un
 * autre établissement et l'état de l'autorisation d'IA ne sortent pas d'ici.
 *
 * <p>« Ce jour-là » est celui de l'établissement (DYN-05), comme pour la garde : une sous-partie
 * disparaît de l'écran au moment même où son API se ferme.
 */
public class ConsulterLesModulesOfferts {

    private final CatalogueDesModules catalogue;
    private final DepotModulesDuTenant depot;
    private final CalendrierDesEtablissements calendrier;
    private final GardeDesFonctionnalites fonctionnalites;

    public ConsulterLesModulesOfferts(CatalogueDesModules catalogue, DepotModulesDuTenant depot,
                                      CalendrierDesEtablissements calendrier, GardeDesFonctionnalites fonctionnalites) {
        this.catalogue = catalogue;
        this.depot = depot;
        this.calendrier = calendrier;
        this.fonctionnalites = fonctionnalites;
    }

    /**
     * Les clés des modules offerts, puis celles des fonctionnalités offertes (« communication.messagerieUsager »,
     * US-567), dans l'ordre alphabétique — une réponse stable se compare mieux. Une seule liste : l'interface retire
     * une sous-partie selon la clé qu'elle porte, sans distinguer un module d'une fonctionnalité.
     */
    public List<String> executer(ContexteAutorisation contexte) {
        SortedSet<String> offerts = new TreeSet<>();
        depot.de(contexte.etablissement())
                .actifsLe(calendrier.aujourdHui(contexte.etablissement()), catalogue)
                .forEach(module -> offerts.add(module.valeur()));
        fonctionnalites.offertes(contexte).forEach(fonctionnalite -> offerts.add(fonctionnalite.valeur()));
        return List.copyOf(offerts);
    }
}
