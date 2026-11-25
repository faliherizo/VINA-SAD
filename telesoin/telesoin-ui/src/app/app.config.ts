import { registerLocaleData } from '@angular/common';
import localeFrCa from '@angular/common/locales/fr-CA';
import { provideHttpClient, withInterceptors } from '@angular/common/http';
import { ApplicationConfig, LOCALE_ID, provideZonelessChangeDetection } from '@angular/core';
import { provideRouter, TitleStrategy, withComponentInputBinding, withInMemoryScrolling } from '@angular/router';

import { intercepteurContexte, intercepteurErreurs, intercepteurSession } from './noyau/intercepteurs';
import { routes } from './app.routes';
import { RenduCartographique } from './fonctionnalites/planification/cartographie/rendu-cartographique';
import { RenduMapLibre } from './fonctionnalites/planification/cartographie/rendu-maplibre';
import { TitresDesPages } from './noyau/titres-des-pages';

// Dates, nombres et pluriels en français canadien. Le socle `angular-tra` procède de même
// (`registerLocaleData(localeFr)` dans son module racine) ; sans cet enregistrement, toute
// mise en forme de date échoue à l'exécution.
registerLocaleData(localeFrCa);

/**
 * Assemblage de l'application.
 *
 * Détection de changements sans zone : l'état est porté par des signaux, la vue se met à jour
 * lorsqu'un signal change plutôt qu'à chaque événement du navigateur. Le socle existant s'appuie
 * encore sur Zone.js et une détection systématique.
 */
export const configurationApplication: ApplicationConfig = {
  providers: [
    { provide: LOCALE_ID, useValue: 'fr-CA' },
    provideZonelessChangeDetection(),
    // Rendu cartographique de l'écran des routes (ADR-0097) : MapLibre GL JS, chargé à la demande.
    { provide: RenduCartographique, useClass: RenduMapLibre },
    { provide: TitleStrategy, useExisting: TitresDesPages },
    provideRouter(
      routes,
      withComponentInputBinding(),
      /*
       * « anchorScrolling » manquait, et les ancres de la vitrine ne conduisaient nulle part.
       *
       * Ouvrir « /#demonstration » directement était le pire cas : le navigateur cherche la cible
       * avant qu'Angular n'ait rendu la page, ne la trouve pas, puis « scrollPositionRestoration »
       * remonte en haut. Le lien paraissait donc ne rien faire — ou pire, ramener au sommet.
       * Activée, la navigation par fragment est rejouée après le rendu, quand la cible existe.
       */
      withInMemoryScrolling({
        scrollPositionRestoration: 'top',
        anchorScrolling: 'enabled',
      }),
    ),
    // L'intercepteur de session est le plus proche du réseau : une action rejouée après
    // réauthentification aboutit avant que celui des erreurs ne la voie (ADR-0025).
    provideHttpClient(withInterceptors([intercepteurContexte, intercepteurErreurs, intercepteurSession])),
  ],
};
