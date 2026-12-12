import { defineConfig, devices } from '@playwright/test';

/**
 * Appel et messagerie entre l'usager (application mobile) et l'infirmière (application web), US-633.
 *
 * <p>Configuration distincte : ces scénarios ont besoin des <strong>deux</strong> applications à la fois — l'interface
 * web servie par Angular, et l'export web d'Expo de l'application mobile —, ce qu'aucune autre configuration ne
 * démarre. Les ports sont réglables, pour que deux copies de travail ne se servent pas l'une l'autre.
 *
 * <p>Caméra et micro simulés par Chromium : sans eux, un navigateur sans périphérique ne publie aucune piste, et
 * l'absence de média ne prouverait rien sur l'appel.
 */
const PORT_WEB = Number(process.env['E2E_PORT'] ?? 4310);
const PORT_MOBILE = Number(process.env['E2E_PORT_MOBILE'] ?? 4320);
process.env['E2E_URL_WEB'] = `http://localhost:${PORT_WEB}`;
process.env['E2E_URL_MOBILE'] = `http://localhost:${PORT_MOBILE}`;

export default defineConfig({
  testDir: './e2e/appel-et-messagerie',
  outputDir: './e2e/resultats-appel-et-messagerie',
  fullyParallel: false,
  workers: 1,
  timeout: 180_000,
  expect: { timeout: 15_000 },
  forbidOnly: !!process.env['CI'],
  retries: 0,
  reporter: 'list',
  use: {
    ...devices['Desktop Chrome'],
    channel: 'chrome',
    locale: 'fr-CA',
    timezoneId: 'America/Toronto',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
    permissions: ['camera', 'microphone'],
    launchOptions: {
      args: [
        '--use-fake-device-for-media-stream',
        '--use-fake-ui-for-media-stream',
        '--autoplay-policy=no-user-gesture-required',
      ],
    },
  },
  webServer: [
    {
      command: `npm start -- --port ${PORT_WEB}`,
      url: `http://localhost:${PORT_WEB}`,
      reuseExistingServer: !process.env['CI'],
      timeout: Number(process.env['E2E_DELAI_SERVEUR'] ?? 240_000),
    },
    {
      // Python plutôt qu'un serveur statique en npm, comme playwright.mobile.config.ts.
      command: 'npm --prefix ../telesoin-mobile run export:web && '
        + `python3 -m http.server ${PORT_MOBILE} --directory ../telesoin-mobile/dist-web`,
      url: `http://localhost:${PORT_MOBILE}`,
      reuseExistingServer: !process.env['CI'],
      timeout: 300_000,
    },
  ],
});
