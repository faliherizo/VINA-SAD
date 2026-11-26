import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { BrowserContext, Page, Request, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Carte des routes sur le fond de carte hébergé avec la plateforme (critère 6.3, ADR-0097, US-448), tracés par les
 * rues tels que gardés avec le plan (ADR-0104, US-456). L'archive PMTiles
 * est celle que produit bac-a-sable/tuiles/generer-les-tuiles.sh (voies de Rimouski, © contributeurs OpenStreetMap,
 * ODbL), servie ici en requêtes de plage HTTP comme nginx la sert. La page tourne sous la politique de contenu de
 * production, et toute requête vers une autre origine que celle de l'application est refusée et fait échouer l'essai.
 * Les noms des voies s'écrivent avec les glyphes déposés à côté de l'archive (ADR-0124, US-495), servis eux aussi par
 * l'origine de l'application.
 */
const RACINE = process.cwd();
const ARCHIVE = readFileSync(resolve(RACINE, 'e2e/donnees/cartographie/rimouski.pmtiles'));
/** La seule plage que les noms de Rimouski exigent : U+0000 à U+00FF (latin et accents du français). */
const GLYPHES = readFileSync(resolve(RACINE, 'e2e/donnees/cartographie/glyphes/Noto Sans Regular/0-255.pbf'));
const POLITIQUE = /Content-Security-Policy "([^"]+)"/.exec(readFileSync(resolve(RACINE, 'politique-contenu.conf'), 'utf8'))![1];

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
];

interface Reseau {
  readonly externes: string[];
  readonly plages: number[];
  readonly violations: string[];
  readonly glyphes?: string[];
}

/** Sert l'archive comme nginx : 206 et Content-Range pour une plage, l'archive entière sinon. */
async function servirLeFondDeCarte(page: Page, reseau: Reseau): Promise<void> {
  await page.route('**/tuiles/rimouski.pmtiles', async (route) => {
    const plage = /bytes=(\d+)-(\d*)/.exec(route.request().headers()['range'] ?? '');
    if (!plage) {
      await route.fulfill({ status: 200, body: ARCHIVE, contentType: 'application/octet-stream' });
      return;
    }
    const debut = Number(plage[1]);
    const fin = Math.min(plage[2] ? Number(plage[2]) : ARCHIVE.length - 1, ARCHIVE.length - 1);
    reseau.plages.push(fin - debut + 1);
    await route.fulfill({
      status: 206, body: ARCHIVE.subarray(debut, fin + 1), contentType: 'application/octet-stream',
      headers: { 'Content-Range': `bytes ${debut}-${fin}/${ARCHIVE.length}`, 'Accept-Ranges': 'bytes', ETag: '"essai"' },
    });
  });
  await page.route('**/tuiles/glyphes/**', async (route) => {
    const demande = decodeURIComponent(new URL(route.request().url()).pathname);
    reseau.glyphes?.push(demande);
    if (demande.endsWith('/tuiles/glyphes/Noto Sans Regular/0-255.pbf')) {
      await route.fulfill({ status: 200, body: GLYPHES, contentType: 'application/x-protobuf' });
      return;
    }
    await route.fulfill({ status: 404, body: '' });
  });
  await page.route('**/assets/configuration.json', (route) => route.fulfill({
    json: { racineApi: '', environnement: 'developpement', version: '0.1.0', fondDeCarte: '/tuiles/rimouski.pmtiles' },
  }));
}

/** Toute requête hors de l'origine de l'application est refusée et retenue; chaque document porte la politique de production. */
async function cloisonner(contexte: BrowserContext, origine: string, reseau: Reseau): Promise<void> {
  await contexte.route((url) => url.origin !== origine && !['data:', 'blob:'].includes(url.protocol), async (route) => {
    reseau.externes.push(route.request().url());
    await route.abort('blockedbyclient');
  });
  await contexte.route((url) => url.origin === origine, async (route, requete: Request) => {
    if (requete.resourceType() !== 'document') {
      await route.fallback();
      return;
    }
    const reponse = await route.fetch();
    await route.fulfill({ response: reponse, headers: { ...reponse.headers(), 'content-security-policy': POLITIQUE } });
  });
}

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

test.describe('Carte des routes sur le fond de carte hébergé (6.3, ADR-0097)', () => {
  test('la politique de contenu n’ouvre aucune origine tierce aux tuiles, aux images ni aux fils d’exécution', () => {
    const directives = Object.fromEntries(POLITIQUE.split(';').map((d) => d.trim().split(/\s+/)).map(([nom, ...valeurs]) => [nom, valeurs]));
    expect(directives['default-src']).toEqual(['\'self\'']);
    expect(directives['connect-src']).toEqual(['\'self\'']);
    expect(directives['img-src']).toEqual(['\'self\'', 'data:']);
    expect(directives['worker-src'], 'le fil d’exécution de MapLibre est servi par l’application').toBeUndefined();
    expect(POLITIQUE).not.toMatch(/openstreetmap|mapbox|maptiler|arcgis|google|https?:/i);
    const entree = readFileSync(resolve(RACINE, 'point-entree.sh'), 'utf8');
    expect(entree, 'seule l’origine configurée du fond de carte s’ajoute à connect-src')
      .toContain('connect-src \'self\' ${MEDIA_ORIGINE}${TUILES_ORIGINE:+ ${TUILES_ORIGINE}};');
  });

  test('le répartiteur voit les routes sur le fond de carte : tracés, séquence, légende, attribution', async ({ page, context, baseURL }) => {
    test.slow();
    const reseau: Reseau = { externes: [], plages: [], violations: [], glyphes: [] };
    page.on('console', (message) => {
      if (/Content Security Policy|Refused to/i.test(message.text())) reseau.violations.push(message.text());
    });
    await cloisonner(context, new URL(baseURL!).origin, reseau);
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await servirLeFondDeCarte(page, reseau);
    await page.goto('/routes');
    await page.getByRole('button', { name: 'Optimiser les routes' }).click();
    await expect(page.getByText(/Version 1 — Optimisation/)).toBeVisible();

    const carte = page.locator('figure[data-etat]');
    await expect(carte, 'la carte se charge sous la politique de production').toHaveAttribute('data-etat', 'prete');
    await expect(page.getByRole('img', { name: /Schéma des routes/ }), 'la carte remplace le schéma').toHaveCount(0);
    await expect(page.getByRole('region', { name: /Carte des routes : flèches pour déplacer/ })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Zoom avant' })).toBeVisible();
    const legende = page.getByRole('list', { name: 'Légende de la carte des routes' });
    await expect(legende).toContainText(/Route de inf\.tremblay — 2 visite\(s\), 6,4 km, 18 min de trajet/);
    await expect(legende, 'le trait suit le tracé gardé avec le plan (ADR-0104)').toContainText('tracé par les rues');
    await expect(carte.locator('figcaption')).toContainText('© les contributeurs d\'OpenStreetMap');
    await expect(carte.getByRole('link', { name: 'OpenStreetMap' })).toHaveAttribute('href', 'https://www.openstreetmap.org/copyright');
    await expect(page.getByRole('table', { name: /Séquence de la route de inf\.tremblay/ }), 'le tableau reste l’alternative textuelle')
      .toContainText('12, rue des Érables');
    await expect.poll(() => reseau.plages.length, 'les tuiles sont lues par plages dans l’archive').toBeGreaterThan(1);
    expect(Math.max(...reseau.plages), 'aucune lecture de l’archive entière').toBeLessThan(ARCHIVE.length);
    await expect.poll(() => reseau.glyphes, 'les noms des voies sont mis en page avec les glyphes hébergés (ADR-0124)')
      .toContain('/tuiles/glyphes/Noto Sans Regular/0-255.pbf');
    expect(reseau.glyphes!.every((glyphe) => glyphe.startsWith('/tuiles/glyphes/Noto Sans Regular/')),
      'une seule police, à côté de l’archive').toBe(true);

    await page.getByRole('region', { name: /Carte des routes/ }).focus();
    await page.keyboard.press('ArrowRight');
    await page.keyboard.press('Tab');
    await expect(page.getByRole('region', { name: /Carte des routes/ }), 'le focus quitte la carte : il n’y est pas piégé')
      .not.toBeFocused();
    await verifierLEtat(page, 'Routes — carte sur fond de carte');

    await page.getByRole('button', { name: 'Descendre la visite 1 de inf.tremblay' }).click();
    await expect(page.getByText(/Version 2 — Modification à la main/)).toBeVisible();
    await expect(carte).toHaveAttribute('data-etat', 'prete');
    await expect(legende, 'la route modifiée est retracée dans son nouvel ordre').toContainText('tracé par les rues');
    await verifierLEtat(page, 'Routes — carte après modification');

    expect(reseau.externes, 'aucune requête vers un service tiers').toEqual([]);
    expect(reseau.violations, 'aucune violation de la politique de contenu').toEqual([]);
  });

  test('sans archive lisible, l’écran le dit et garde ses tableaux', async ({ page, context, baseURL }) => {
    const reseau: Reseau = { externes: [], plages: [], violations: [] };
    await cloisonner(context, new URL(baseURL!).origin, reseau);
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.route('**/assets/configuration.json', (route) => route.fulfill({
      json: { racineApi: '', environnement: 'developpement', version: '0.1.0', fondDeCarte: '/tuiles/absente.pmtiles' },
    }));
    await page.route('**/tuiles/absente.pmtiles', (route) => route.fulfill({ status: 404, body: '' }));
    await page.goto('/routes');
    await page.getByRole('button', { name: 'Optimiser les routes' }).click();

    await expect(page.locator('figure[data-etat]')).toHaveAttribute('data-etat', 'indisponible');
    await expect(page.getByRole('status').filter({ hasText: 'Le fond de carte n\'a pas pu être affiché' })).toBeVisible();
    await expect(page.getByRole('table', { name: /Séquence de la route de inf\.tremblay/ })).toContainText('12, rue des Érables');
    await verifierLEtat(page, 'Routes — fond de carte indisponible');
    expect(reseau.externes).toEqual([]);
  });
});
