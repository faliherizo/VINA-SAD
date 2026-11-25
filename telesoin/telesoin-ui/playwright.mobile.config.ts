import { defineConfig, devices } from '@playwright/test';

/**
 * Mise en page de l'application mobile, éprouvée par son rendu web.
 *
 * <p>Configuration distincte de celle de l'interface web, et non un projet de plus dans celle-ci :
 * ces essais ont besoin d'un serveur qui leur est propre — l'export web d'Expo — et l'ajouter à la
 * configuration principale l'aurait fait démarrer à chaque exécution de la suite ordinaire, qui n'en
 * a aucun usage.
 *
 * <p>L'export est produit par le serveur lui-même : sans quoi ces essais passeraient sur une
 * version périmée de l'application, ce qui est pire que de ne pas les avoir.
 */
/** Port réglable : deux copies de travail sur une même machine ne doivent pas se servir l'export l'une de l'autre. */
const PORT = process.env.E2E_PORT ?? '4320';

export default defineConfig({
  testDir: './e2e/mobile-natif',
  outputDir: './e2e/resultats-mobile',
  forbidOnly: !!process.env.CI,
  retries: process.env.CI ? 1 : 0,
  reporter: process.env.CI ? 'line' : [['list']],
  use: {
    ...devices['Desktop Chrome'],
    channel: 'chrome',
    baseURL: `http://localhost:${PORT}`,
    trace: 'retain-on-failure',
  },
  webServer: {
    // Python plutôt qu'un serveur statique en npm : il est déjà là, et une dépendance de plus pour
    // servir un répertoire serait une dépendance de trop.
    command:
      'npm --prefix ../telesoin-mobile run export:web && ' +
      `python3 -m http.server ${PORT} --directory ../telesoin-mobile/dist-web`,
    url: `http://localhost:${PORT}`,
    reuseExistingServer: !process.env.CI,
    // L'export d'Expo compile l'application : la première exécution est longue.
    timeout: 240_000,
  },
});
