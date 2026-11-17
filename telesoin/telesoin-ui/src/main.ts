import { bootstrapApplication } from '@angular/platform-browser';

import { App } from './app/app';
import { configurationApplication } from './app/app.config';
import { chargerConfiguration } from './app/noyau/configuration';

/**
 * Démarrage de l'application.
 *
 * La configuration est récupérée du serveur AVANT le démarrage, selon le principe déjà en place
 * dans le socle `angular-tra` : aucune URL, aucun paramètre d'environnement n'est compilé dans le
 * paquet, ce qui permet de promouvoir le même artefact de la recette vers la production.
 */
chargerConfiguration()
  .then(() => bootstrapApplication(App, configurationApplication))
  .catch((erreur: unknown) => console.error('Démarrage impossible', erreur));
