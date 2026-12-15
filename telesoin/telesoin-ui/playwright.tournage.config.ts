import { defineConfig, devices } from '@playwright/test';

/**
 * Tournage du film par profil (US-628, `e2e/demonstration/README.md`), sur la pile locale de tournage
 * (`deploiement/pile-de-tournage.sh`) ou toute autre adresse donnée par `OVH_BASE`. Configuration à part : le film
 * n'a besoin d'aucun serveur de développement, et ses résultats ne doivent vider ceux d'aucune autre suite.
 */
process.env['OVH_BASE'] ??= 'http://localhost:14400';
// Le même suffixe pour tout le tournage, même quand un exécutant est relancé.
process.env['OVH_EXECUTION'] ??= Date.now().toString(36);

export default defineConfig({
  testDir: './e2e/demonstration/us-628',
  outputDir: `./e2e/resultats/demonstration/.playwright-${process.env['FILM_SORTIE'] ?? 'film'}`,
  // L'ordre des fichiers est celui des actes : ce qu'un profil prépare, le suivant le montre.
  fullyParallel: false,
  workers: 1,
  retries: 0,
  expect: { timeout: 15_000 },
  reporter: 'list',
  use: {
    ...devices['Desktop Chrome'],
    channel: 'chrome',
    launchOptions: {
      args: ['--use-fake-device-for-media-stream', '--use-fake-ui-for-media-stream', '--autoplay-policy=no-user-gesture-required'],
    },
  },
});
