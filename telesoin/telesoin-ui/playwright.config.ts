import { existsSync } from 'node:fs';

import { defineConfig, devices } from '@playwright/test';

/** Edge Chromium est-il installé sur ce poste (macOS, Linux, Windows)? « E2E_EDGE=1 » l'affirme sans le chercher. */
const EDGE_PRESENT = process.env['E2E_EDGE'] === '1' || [
  '/Applications/Microsoft Edge.app',
  '/opt/microsoft/msedge/msedge',
  'C:\\Program Files (x86)\\Microsoft\\Edge\\Application\\msedge.exe',
  'C:\\Program Files\\Microsoft\\Edge\\Application\\msedge.exe',
].some((chemin) => existsSync(chemin));

/**
 * Scénarios de bout en bout.
 *
 * <p>Deux partis pris :
 *
 * <ul>
 *   <li>les réponses de l'API viennent de <strong>fixtures JSON</strong> (`e2e/donnees`) plutôt que
 *       d'un serveur. Les scénarios sont ainsi hermétiques et reproductibles : ils échouent quand
 *       l'interface régresse, jamais parce qu'une base a changé. La cohérence entre ces fixtures et
 *       les vraies réponses est garantie ailleurs — par les tests d'intégration du serveur ;</li>
 *   <li>le navigateur est le <strong>Chrome déjà installé</strong> (`channel: 'chrome'`) : aucun
 *       téléchargement de navigateur, l'exécution reste possible sur un poste hors ligne.</li>
 * </ul>
 */
/**
 * Port du serveur de la suite : 4310 par défaut. Il se change par `E2E_PORT` pour que plusieurs copies de
 * travail exécutent leurs essais en même temps sans se partager — ni se voler — un serveur : avec
 * `reuseExistingServer: false`, deux suites sur le même port s'excluent l'une l'autre.
 */
const PORT = Number(process.env['E2E_PORT'] ?? 4310);

// Campagne OVH (ADR-0201) : un seul identifiant d'exécution, fixé ici dans le processus principal, pour que les
// exécutants relancés après un échec gardent le même suffixe et les mêmes sessions.
if (process.env['E2E_OVH'] === '1' && !process.env['OVH_EXECUTION']) {
  process.env['OVH_EXECUTION'] = Date.now().toString(36);
}

export default defineConfig({
  testDir: './e2e/scenarios',
  outputDir: './e2e/resultats',
  fullyParallel: true,
  /* 60 s plutôt que les 30 s par défaut : l'analyse d'accessibilité parcourt tout l'arbre du
     document, et sur une page riche exécutée en parallèle avec cinq autres, elle dépasse
     régulièrement la demi-minute. Un test qui échoue une fois sur trois pour cause de délai
     n'apprend rien et finit par être ignoré. */
  timeout: 60_000,
  /*
   * Délai d'assertion porté à quinze secondes.
   *
   * Les cinq secondes par défaut suffisent une fois l'application chargée, mais pas au tout
   * premier écran d'une exécution : le serveur de développement compile alors à la demande, et
   * l'assertion tombe avant que la page ait rendu quoi que ce soit. Le symptôme est un échec
   * intermittent, sur un scénario qui change d'une exécution à l'autre — c'est-à-dire une porte
   * qui ne tient pas, ce qui vaut moins que pas de porte du tout.
   */
  expect: { timeout: 15_000 },
  /*
   * Parallélisme borné.
   *
   * Playwright emploie par défaut la moitié des cœurs — six ici — et chaque exécutant porte un
   * navigateur complet. La suite a dépassé deux cent cinquante scénarios, dont plusieurs analysent
   * tout l'arbre du document : à six navigateurs simultanés, une page finissait par être tuée par
   * manque de mémoire (« Page crashed »), et un contrôle d'accessibilité dépassait son délai. Ces
   * échecs ne disaient rien de l'application, et c'est le pire genre d'échec : on apprend à les
   * ignorer, puis on ignore les vrais.
   *
   * Trois plutôt que six : la suite dure une minute de plus et ne tombe plus. L'écran de l'usager
   * est le plus coûteux — il tient une voie temps réel ouverte pendant qu'axe parcourt tout l'arbre
   * du document —, et c'est lui qui tombait le premier.
   */
  workers: process.env['CI'] ? 2 : 3,
  forbidOnly: !!process.env['CI'],
  retries: process.env['CI'] ? 1 : 0,
  reporter: process.env['CI'] ? [['list'], ['html', { open: 'never' }]] : 'list',

  use: {
    baseURL: `http://localhost:${PORT}`,
    locale: 'fr-CA',
    timezoneId: 'America/Toronto',
    trace: 'retain-on-failure',
    screenshot: 'only-on-failure',
  },

  projects: [
    {
      /*
       * Vérification du média sur la pile en conteneurs, hors de la suite ordinaire.
       *
       * Elle exige les quatre services en marche et n'utilise aucune fixture : c'est tout son
       * intérêt. « Appel en cours » s'affiche dès que la signalisation aboutit, c'est-à-dire avant
       * qu'un seul paquet ait circulé — un appel dont la négociation ICE échoue passe la suite
       * simulée sans rien transmettre. Seuls deux navigateurs dans la même salle l'établissent.
       *
       * Lancement : npm run e2e:pile-reelle (après « docker compose up -d »).
       */
      name: 'pile-reelle',
      testDir: './e2e/pile-reelle',
      use: { ...devices['Desktop Chrome'], channel: 'chrome' },
      /*
       * Un seul exécutant, contrairement au reste de la suite.
       *
       * Ces scénarios s'authentifient réellement, et partagent les mêmes comptes de démonstration.
       * Le domaine verrouille un compte après cinq échecs consécutifs, pour quinze minutes : à
       * trois exécutants, un seul échec transitoire suffit à faire tomber les tentatives des
       * autres, et la cascade fait échouer des scénarios qui passent tous isolément. Une porte
       * qui échoue par intermittence ne prouve rien et finit par être ignorée.
       */
      fullyParallel: false,
      workers: 1,
    },
    {
      /*
       * Démonstration filmée, sur la pile en conteneurs.
       *
       * Hors de la suite ordinaire : elle enregistre une vidéo, ce qui coûte du temps et n'apporte
       * rien à la vérification. Son intérêt est ailleurs — la démonstration montrée à l'évaluateur
       * est un scénario *exécuté*, non une maquette, et il échoue si l'application régresse.
       *
       * Lancement : npm run demonstration (après « docker compose up -d »).
       */
      name: 'demonstration',
      testDir: './e2e/demonstration',
      // Le film par profil a sa propre configuration : playwright.tournage.config.ts (US-628).
      testIgnore: ['**/us-628/**'],
      // Un seul exécutant, dans l'ordre des fichiers : le film s'assemble segment par segment, et
      // deux segments enregistrés en parallèle se disputeraient le jeu de démonstration.
      fullyParallel: false,
      workers: 1,
      use: {
        ...devices['Desktop Chrome'],
        channel: 'chrome',
        viewport: { width: 1280, height: 800 },
        video: { mode: 'on', size: { width: 1280, height: 800 } },
        // Caméra et micro simulés : sans eux, un navigateur sans périphérique ne publie aucune
        // piste, et l'appel de la démonstration ne transmettrait rien.
        permissions: ['camera', 'microphone'],
        // Vitesse réelle, sans ralenti (ADR-0147) : le film montre le produit tel qu'il répond. Les pauses de
        // lecture sont celles que le scénario attend lui-même (« etape »), non un ralenti de chaque geste.
        launchOptions: {
          args: [
            '--use-fake-device-for-media-stream',
            '--use-fake-ui-for-media-stream',
            '--autoplay-policy=no-user-gesture-required',
          ],
        },
      },
    },
    {
      /*
       * Exigences fonctionnelles, une à une (matrice 09_tracabilite_exigences_fonctionnelles.md),
       * pilotées par e2e/exigences/donnees/*.json. Lancement : npm run e2e:exigences.
       */
      name: 'exigences',
      testDir: './e2e/exigences',
      use: { ...devices['Desktop Chrome'], channel: 'chrome' },
    },
    {
      /*
       * Vidéos de démonstration des exigences fonctionnelles (ADR-0147, US-546).
       *
       * Les mêmes cas que la campagne « exigences » (sections 1 à 12, données JSON de e2e/exigences/donnees),
       * rejoués tels quels et filmés : une vidéo par cas, à vitesse réelle — aucun « slowMo », aucune pause
       * ajoutée, aucun texte incrusté dans la page. Seuls les cas EF-x.y-n sont retenus; la vérification de
       * cohérence avec la matrice ne filme rien. Le rapporteur note, pour chaque cas, son résultat et sa vidéo;
       * outils/assembler-videos-des-exigences.mjs en fait ensuite les fichiers servis par la vitrine.
       *
       * Lancement : npm run videos:exigences, puis npm run videos:assembler.
       */
      name: 'videos-des-exigences',
      testDir: './e2e/exigences/fonctionnelles',
      testMatch: /sections-.*\.spec\.ts/,
      grep: /EF-\d+\.\d+-\d+/,
      outputDir: './e2e/resultats/videos-des-exigences/brut',
      use: {
        ...devices['Desktop Chrome'],
        channel: 'chrome',
        viewport: { width: 1280, height: 800 },
        video: { mode: 'on', size: { width: 1280, height: 800 } },
        trace: 'off',
      },
    },
    {
      name: 'chrome',
      use: { ...devices['Desktop Chrome'], channel: 'chrome' },
    },
    {
      /*
       * Campagne des exigences fonctionnelles sur le vrai déploiement OVH (ADR-0201; e2e/ovh/campagne-ovh.md).
       *
       * Rien n'y est simulé : vraie authentification, vraie API, vraie base. Chaque cas est filmé à vitesse réelle;
       * outils/assembler-videos-ovh.mjs y ajoute la narration française. Un seul exécutant, dans l'ordre des fichiers :
       * les comptes de la démonstration sont partagés, et le film suit l'ordre des sections.
       *
       * Lancement : npm run e2e:ovh (E2E_OVH=1 : la suite ne démarre pas de serveur local).
       */
      name: 'ovh',
      testDir: './e2e/ovh',
      // Les sondes (relevés d'écrans, d'accès, de cumuls) ne font pas partie du film : npm run e2e:ovh:sondes.
      testIgnore: process.env['OVH_SONDES'] === '1' ? [] : ['**/sondes/**'],
      fullyParallel: false,
      workers: 1,
      // Une reprise : la démonstration est jointe par Internet, et un aléa du réseau ne doit pas retirer un cas du film.
      // Le rapporteur garde la dernière tentative et note la reprise; une reprise réussie reste signalée.
      retries: 1,
      timeout: 180_000,
      expect: { timeout: 20_000 },
      outputDir: './e2e/resultats/ovh/brut',
      use: {
        ...devices['Desktop Chrome'],
        channel: 'chrome',
        baseURL: (process.env['OVH_BASE'] ?? 'https://telesoin.vinaitsolution.com').replace(/\/+$/, ''),
        viewport: { width: 1280, height: 800 },
        video: { mode: 'on', size: { width: 1280, height: 800 } },
        trace: 'retain-on-failure',
        actionTimeout: 20_000,
        navigationTimeout: 45_000,
      },
    },
    /*
     * Edge Chromium (critère 23.4) : les contrôles de mise en page et d'accessibilité, rejoués dans le navigateur de
     * l'organisme. Le projet n'existe que là où Edge est installé — ailleurs, la suite le dirait « réussi » sans
     * l'avoir lancé.
     */
    ...(EDGE_PRESENT ? [{
      name: 'msedge',
      use: { ...devices['Desktop Edge'], channel: 'msedge' },
      testMatch: /(mise-en-page|navigation-par-ancre)\.spec\.ts/,
    }] : []),
    {
      // L'espace de l'usager se consulte surtout sur un téléphone : il est éprouvé à cette taille.
      name: 'mobile',
      use: { ...devices['Pixel 7'], channel: 'chrome' },
      testMatch: /espace-usager\.spec\.ts/,
    },
  ],

  /*
   * Port dédié, et jamais de réutilisation d'un serveur déjà là.
   *
   * Le port 4200 est celui du conteneur de démonstration : en le réutilisant, la suite a validé à
   * deux reprises une image compilée plusieurs jours plus tôt — verte sur du code qui n'était plus
   * celui du dépôt. Un test qui passe sur le mauvais artefact est pire qu'un test absent, parce
   * qu'on lui fait confiance. Le serveur est donc démarré ici, sur un port qui n'appartient qu'à
   * la suite.
   */
  // La campagne OVH vise le déploiement réel : aucun serveur local à démarrer.
  webServer: process.env['E2E_OVH'] === '1' ? undefined : {
    command: `npm start -- --port ${PORT}`,
    url: `http://localhost:${PORT}`,
    reuseExistingServer: false,
    // Trois minutes suffisent d'ordinaire; « E2E_DELAI_SERVEUR » les allonge quand le poste est chargé (plusieurs
    // copies de travail compilent en même temps) — la première compilation peut alors en prendre le double.
    timeout: Number(process.env['E2E_DELAI_SERVEUR'] ?? 180_000),
  },
});
