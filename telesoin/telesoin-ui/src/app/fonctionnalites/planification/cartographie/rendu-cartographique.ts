import { InjectionToken } from '@angular/core';

import { config } from '../../../noyau/configuration';
import { DonneesDeLaCarte } from './donnees-de-la-carte';

/** Une carte affichée : on la redessine quand le plan change, on la détruit quand l'écran se ferme. */
export interface CarteAffichee {
  dessiner(donnees: DonneesDeLaCarte): void;
  detruire(): void;
}

/**
 * Port du rendu cartographique (ADR-0097) : l'écran des routes ne connaît ni MapLibre ni le format des tuiles. Le rendu
 * retenu est une donnée d'assemblage (`app.config.ts`); les essais unitaires y substituent un double, sans WebGL.
 */
export abstract class RenduCartographique {
  /**
   * Affiche, dans le conteneur, le fond de carte lu dans l'archive et les routes par-dessus. Rejette si le navigateur
   * ne sait pas dessiner la carte (WebGL absent) ou si l'archive est illisible : l'écran garde alors ses tableaux.
   */
  abstract afficher(conteneur: HTMLElement, archive: string, donnees: DonneesDeLaCarte): Promise<CarteAffichee>;
}

/**
 * Adresse de l'archive du fond de carte, propre à chaque environnement (`fondDeCarte` dans `configuration.json`). Vide :
 * aucun fond de carte n'est servi, et l'écran revient au schéma des routes.
 */
export const ARCHIVE_DU_FOND_DE_CARTE = new InjectionToken<string>('archive du fond de carte', {
  providedIn: 'root',
  factory: () => config().fondDeCarte,
});
