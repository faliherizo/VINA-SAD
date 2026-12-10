import { readFileSync } from 'node:fs';
import { join } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seDeconnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import donnees from '../donnees/vitrine-videos.json' with { type: 'json' };

/**
 * Démonstration filmée des exigences fonctionnelles, sur la vitrine (ADR-0147, US-547).
 *
 * <p>Cas décrits dans `vitrine-demonstration.cas.md`. Le manifeste vient de `e2e/donnees/vitrine-videos.json`; une
 * seule vidéo de deux secondes tient lieu de tous les fichiers. Chaque état — liste, vidéo ouverte, aucune vidéo — passe
 * par axe-core en thème clair et sombre, et par les contrôles de mise en page aux quatre largeurs de référence, avec
 * des cibles de 44 px : la vitrine s'adresse au grand public.
 */

const EXEMPLE = join(__dirname, '../donnees/videos');
const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

/** Sert le manifeste d'essai, ou aucun; chaque vidéo demandée reçoit l'exemple, et chaque demande est notée. */
async function servirLesVideos(page: Page, avecManifeste: boolean): Promise<string[]> {
  const demandees: string[] = [];
  await page.route('**/assets/videos-des-exigences/**', async (route) => {
    const chemin = new URL(route.request().url()).pathname;
    if (chemin.endsWith('/manifeste.json')) {
      await (avecManifeste ? route.fulfill({ json: donnees.manifeste }) : route.fulfill({ status: 404, body: '' }));
      return;
    }
    demandees.push(chemin);
    if (chemin.endsWith('.jpg')) {
      await route.fulfill({ contentType: 'image/jpeg', body: readFileSync(join(EXEMPLE, 'exemple.jpg')) });
    } else if (chemin.endsWith('.mp4')) {
      await route.fulfill({ contentType: 'video/mp4', body: readFileSync(join(EXEMPLE, 'exemple.mp4')) });
    } else {
      await route.fulfill({ status: 404, body: '' });
    }
  });
  return demandees;
}

async function ouvrirLaVitrine(page: Page, avecManifeste = true): Promise<string[]> {
  await seDeconnecter(page);
  await simulerLApi(page);
  const demandees = await servirLesVideos(page, avecManifeste);
  await page.goto('/#demonstration');
  await expect(page.getByRole('heading', { name: 'La démonstration' })).toBeVisible();
  return demandees;
}

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  for (const schema of ['light', 'dark'] as const) {
    await page.emulateMedia({ colorScheme: schema });
    await verifierLAccessibilite(page, `Vitrine — ${etat} — ${schema}`);
  }
  await page.emulateMedia({ colorScheme: 'light' });
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    const ecran = `Vitrine — ${etat} — ${nom}`;
    await verifierAucunDebordement(page, ecran);
    await verifierAucunRecouvrementGeneral(page, ecran);
    await verifierAucunTexteRecouvert(page, ecran);
    await verifierLesCibles(page, ecran, 44);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

const demonstration = (page: Page) => page.locator('#demonstration');
const critere = (page: Page, id: string) => demonstration(page).getByRole('button', { name: new RegExp(`^${id.replace('.', '\\.')} `) });

test.describe('Vitrine — démonstration filmée des exigences', () => {
  test('E2E-VID-1 : le film complet, muet et décrit à côté, puis les critères repliés par section', async ({ page }) => {
    const demandees = await ouvrirLaVitrine(page);
    const section = demonstration(page);

    await expect(section).toContainText("Démonstration sur données d'essai");
    await expect(section).toContainText('3 cas filmés et réussis sur 5 cas applicables, pour 3 critères fonctionnels');
    await expect(section).toContainText("1 cas en échec à l'enregistrement");

    const film = section.locator('video');
    await expect(film).toHaveCount(1);
    await expect(film).toHaveAttribute('preload', 'none');
    await expect(film).toHaveAttribute('controls', '');
    await expect(film).not.toHaveAttribute('autoplay', /.*/);
    await expect(film.locator('track')).toHaveCount(0);
    const decrit = await film.getAttribute('aria-describedby');
    await expect(page.locator(`#${decrit}`)).toContainText('Ce que montre le film');

    await expect(section.getByRole('heading', { level: 4 })).toHaveText([/Section 1/, /Section 5/, /Section 7/]);
    for (const id of ['1.1', '5.4', '7.1']) {
      await expect(critere(page, id)).toHaveAttribute('aria-expanded', 'false');
    }
    expect(demandees.filter((chemin) => chemin.endsWith('.mp4')), 'aucune vidéo téléchargée avant d’être demandée').toEqual([]);

    await verifierLEtat(page, 'liste');
  });

  test('E2E-VID-2 et 3 : au clavier, un critère s’ouvre; sa vidéo se lit à vitesse réelle, ses cas décrits à côté', async ({ page }) => {
    await ouvrirLaVitrine(page);
    const bouton = critere(page, '1.1');
    await bouton.focus();
    await page.keyboard.press('Enter');
    await expect(bouton).toHaveAttribute('aria-expanded', 'true');

    const panneau = page.locator('#critere-1-1');
    const video = panneau.locator('video');
    await expect(video).toHaveAttribute('preload', 'none');
    const description = page.locator(`#${await video.getAttribute('aria-describedby')}`);
    await expect(description.locator('li')).toHaveText([/EF-1\.1-1/, /EF-1\.1-2/]);
    await expect(description.getByRole('link', { name: 'Vidéo du cas EF-1.1-1 seul (0:02)' })).toHaveAttribute('href', /cas\/EF-1\.1-1\.mp4$/);
    await expect(panneau).toContainText('Non applicable :');
    await expect(panneau).toContainText('Export PDF du guide non livré');

    await video.evaluate((element: HTMLVideoElement) => { element.muted = true; return element.play(); });
    await expect.poll(() => video.evaluate((element: HTMLVideoElement) => element.currentTime)).toBeGreaterThan(0);
    expect(await video.evaluate((element: HTMLVideoElement) => element.playbackRate)).toBe(1);
    await video.evaluate((element: HTMLVideoElement) => element.pause());

    await verifierLEtat(page, 'vidéo ouverte');
  });

  test('E2E-VID-6 : un critère narré de la campagne OVH : MP4 seul, narration écrite à côté', async ({ page }) => {
    await ouvrirLaVitrine(page);
    await critere(page, '7.1').click();
    const video = page.locator('#critere-7-1 video');
    await expect(video.locator('source')).toHaveCount(1);
    await expect(video.locator('source')).toHaveAttribute('type', 'video/mp4');
    const description = page.locator(`#${await video.getAttribute('aria-describedby')}`);
    await expect(description.locator('.cas__description')).toHaveText(
      "L'infirmière confirme le service « Réalisé » de la visite; la saisie part aussitôt au serveur.");

    await verifierLEtat(page, 'vidéo narrée ouverte');
  });

  test('E2E-VID-4 : un critère sans vidéo nomme ses cas exclus et leur raison', async ({ page }) => {
    await ouvrirLaVitrine(page);
    await critere(page, '5.4').click();
    const panneau = page.locator('#critere-5-4');
    await expect(panneau).toContainText('Aucune vidéo pour ce critère');
    await expect(panneau).toContainText("En échec à l'enregistrement : vidéo exclue.");
    await expect(panneau).toContainText('Pas encore filmé.');
    await expect(panneau).toContainText('QR-24');
    await expect(panneau.locator('video')).toHaveCount(0);
  });

  test('E2E-VID-5 : sans manifeste, la page dit qu’aucune vidéo n’est disponible', async ({ page }) => {
    await ouvrirLaVitrine(page, false);
    const section = demonstration(page);
    await expect(section.getByRole('status')).toContainText("Aucune vidéo n'est disponible sur cet environnement.");
    await expect(section.locator('video')).toHaveCount(0);
    await expect(section.locator('.critere')).toHaveCount(0);

    await verifierLEtat(page, 'aucune vidéo disponible');
  });
});
