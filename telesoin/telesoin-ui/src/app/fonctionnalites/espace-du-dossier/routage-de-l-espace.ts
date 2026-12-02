import { ResolveFn, Route } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { EcransOuverts, entreesDuChemin } from '../../noyau/ecrans-ouverts';

/**
 * L'usager de l'espace, pour l'écran d'un onglet (US-569).
 *
 * <p>Le routeur ne lie aux entrées d'un composant que les paramètres de sa propre route : l'onglet ne verrait pas
 * le `:identifiant` de l'espace. Ce résolveur le lui transmet sous le même nom, si bien que les écrans hébergés
 * gardent leur entrée `identifiant` sans rien savoir de l'espace qui les accueille.
 */
export const identifiantDeLEspace: ResolveFn<string> = (route) => route.parent?.paramMap.get('identifiant') ?? '';

/** Un écran transversal que le menu offrirait à la personne : la réponse du serveur, ou les rôles du plan à défaut. */
export function ecranOffert(ecrans: EcransOuverts, contexte: ContexteUtilisateur, chemin: string): boolean {
  return entreesDuChemin(chemin).some((entree) => ecrans.estVisible(entree, (roles) => contexte.possedeUnDes(...roles)));
}

/**
 * Un onglet de l'espace de l'usager : il reçoit l'usager de l'espace sous son entrée `identifiant`, et se relit
 * quand l'espace passe à un autre usager — sans quoi l'onglet, réutilisé par le routeur, garderait le précédent.
 */
export function ongletDeLEspace(route: Route): Route {
  return {
    ...route,
    resolve: { identifiant: identifiantDeLEspace, ...route.resolve },
    runGuardsAndResolvers: 'always',
  };
}
