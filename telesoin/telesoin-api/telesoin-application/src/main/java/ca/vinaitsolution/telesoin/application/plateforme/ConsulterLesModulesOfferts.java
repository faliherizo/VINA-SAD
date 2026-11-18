package ca.vinaitsolution.telesoin.application.plateforme;

import ca.vinaitsolution.telesoin.domain.partage.ContexteAutorisation;
import ca.vinaitsolution.telesoin.domain.plateforme.CatalogueDesModules;
import ca.vinaitsolution.telesoin.domain.plateforme.CleDeModule;
import ca.vinaitsolution.telesoin.domain.plateforme.DepotModulesDuTenant;
import java.time.Clock;
import java.time.LocalDate;
import java.util.List;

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
 */
public class ConsulterLesModulesOfferts {

    private final CatalogueDesModules catalogue;
    private final DepotModulesDuTenant depot;
    private final Clock horloge;

    public ConsulterLesModulesOfferts(CatalogueDesModules catalogue, DepotModulesDuTenant depot, Clock horloge) {
        this.catalogue = catalogue;
        this.depot = depot;
        this.horloge = horloge;
    }

    /** Les clés des modules offerts, dans l'ordre alphabétique — une réponse stable se compare mieux. */
    public List<String> executer(ContexteAutorisation contexte) {
        return depot.de(contexte.etablissement())
                .actifsLe(LocalDate.now(horloge), catalogue)
                .stream()
                .map(CleDeModule::valeur)
                .toList();
    }
}
