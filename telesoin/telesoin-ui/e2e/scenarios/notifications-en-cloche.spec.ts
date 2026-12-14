import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/notifications-en-cloche.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { CourtierSimule, simulerLeTempsReel } from '../librairie/temps-reel-simule';

/**
 * Notifications en cloche (ADR-0268; critères 6.5 et 6.7, ADR-0095) : cas de `notifications-en-cloche.cas.md`.
 *
 * <p>Les notifications ne s'étalent plus en haut de page : une cloche de la barre, à droite, porte leur nombre, et
 * ouvre un panneau déroulant ancré sous elle. Chaque état est contrôlé à chaque largeur de référence (320 à 1680 px,
 * S21 compris) : axe-core, débordement, recouvrements, cibles de 44 px. Ouvert, le panneau recouvre la page à
 * dessein — c'est un menu —; il est donc vérifié en propre : dans la fenêtre, sous la cloche, sans la masquer.
 */
const { file: FILE, anomalie: ANOMALIE, serie: SERIE, libelles: LIBELLES } = DONNEES;

function cloche(page: Page): Locator {
  return page.locator('#bouton-notifications');
}

function panneau(page: Page): Locator {
  return page.getByRole('region', { name: 'Notifications', exact: true });
}

/** Le panneau tient dans la fenêtre, s'ouvre sous la cloche et ne la recouvre pas. */
async function verifierLePanneauOuvert(page: Page, ecran: string): Promise<void> {
  const { width: largeur, height: hauteur } = page.viewportSize()!;
  const boiteDuPanneau = (await panneau(page).boundingBox())!;
  const boiteDeLaCloche = (await cloche(page).boundingBox())!;
  expect(boiteDuPanneau.x, `${ecran} : bord gauche du panneau`).toBeGreaterThanOrEqual(0);
  expect(boiteDuPanneau.x + boiteDuPanneau.width, `${ecran} : bord droit du panneau`).toBeLessThanOrEqual(largeur + 0.5);
  expect(boiteDuPanneau.y + boiteDuPanneau.height, `${ecran} : bas du panneau`).toBeLessThanOrEqual(hauteur + 0.5);
  expect(boiteDuPanneau.y, `${ecran} : le panneau s'ouvre sous la cloche`)
    .toBeGreaterThanOrEqual(boiteDeLaCloche.y + boiteDeLaCloche.height - 0.5);
  // Rien ne recouvre la cloche : l'élément au centre de sa boîte est elle-même ou l'un de ses enfants.
  const auCentre = await cloche(page).evaluate((bouton) => {
    const boite = bouton.getBoundingClientRect();
    const touche = document.elementFromPoint(boite.left + boite.width / 2, boite.top + boite.height / 2);
    return touche !== null && bouton.contains(touche);
  });
  expect(auCentre, `${ecran} : la cloche reste visible et atteignable`).toBe(true);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  const ouvert = (await cloche(page).getAttribute('aria-expanded')) === 'true';
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 44);
    if (ouvert) {
      await verifierLePanneauOuvert(page, `${ecran} — ${nom}`);
    }
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** Rapport de contraste WCAG entre la couleur d'avant-plan et le fond de la pastille, puis la pastille et la barre. */
async function contrastesDeLaPastille(page: Page): Promise<{ chiffre: number; limite: number }> {
  await page.evaluate(() => Promise.all(document.getAnimations().map((animation) => animation.finished)));
  return page.evaluate(() => {
    const rgb = (couleur: string) => (couleur.match(/[\d.]+/g) ?? []).slice(0, 3).map(Number);
    const luminance = (couleur: string) => {
      const [r, v, b] = rgb(couleur).map((canal) => {
        const c = canal / 255;
        return c <= 0.03928 ? c / 12.92 : ((c + 0.055) / 1.055) ** 2.4;
      });
      return 0.2126 * r! + 0.7152 * v! + 0.0722 * b!;
    };
    const rapport = (a: string, b: string) => {
      const [clair, sombre] = [luminance(a), luminance(b)].sort((x, y) => y - x);
      return (clair! + 0.05) / (sombre! + 0.05);
    };
    const pastille = getComputedStyle(document.querySelector('.cloche__pastille')!);
    const barre = getComputedStyle(document.querySelector('header.entete')!);
    return { chiffre: rapport(pastille.color, pastille.backgroundColor), limite: rapport(pastille.backgroundColor, barre.backgroundColor) };
  });
}

async function arriver(page: Page): Promise<CourtierSimule> {
  const courtier = await simulerLeTempsReel(page);
  await seConnecter(page, 'pilote');
  await simulerLApi(page);
  await page.goto('/routes');
  await expect(page.getByRole('heading', { name: 'Routes de l\'équipe', level: 1 })).toBeVisible();
  await courtier.attendreLAbonnement(FILE);
  return courtier;
}

test.describe('Notifications en cloche (ADR-0268)', () => {
  test('NC-1 à NC-3 — la cloche vide, son panneau « Aucune notification », Échap rend le focus', async ({ page }) => {
    test.slow();
    await arriver(page);

    // NC-1
    await expect(page.locator('header ~ ts-notifications-poussees')).toHaveCount(0);
    await expect(cloche(page)).toHaveAccessibleName(LIBELLES.aucune);
    await expect(cloche(page)).toHaveAttribute('aria-expanded', 'false');
    await expect(cloche(page)).toHaveAttribute('aria-controls', 'panneau-des-notifications');
    await expect(page.locator('.cloche__pastille')).toHaveCount(0);
    await expect(panneau(page)).toBeHidden();
    await verifierLEtat(page, 'NC-1 — cloche fermée, aucune notification');

    // NC-2
    await cloche(page).click();
    await expect(cloche(page)).toHaveAttribute('aria-expanded', 'true');
    await expect(panneau(page)).toContainText(LIBELLES.vide);
    await expect(page.locator('#titre-des-notifications')).toBeFocused();
    await verifierLEtat(page, 'NC-2 — panneau ouvert, vide');

    // NC-3
    await page.keyboard.press('Escape');
    await expect(panneau(page)).toBeHidden();
    await expect(cloche(page)).toBeFocused();
  });

  test('NC-4 à NC-10 — une notification comptée, lue dans le panneau, ouverte puis masquée', async ({ page }) => {
    test.slow();
    const courtier = await arriver(page);

    // NC-4
    await courtier.publier(FILE, ANOMALIE);
    await expect(page.locator('.cloche__pastille')).toHaveText('1');
    await expect(cloche(page)).toHaveAccessibleName(LIBELLES.une);
    await expect(page.getByRole('status').filter({ hasText: 'Nouvelle notification' })).toHaveText(LIBELLES.annonce);
    await expect(panneau(page)).toBeHidden();
    await expect(page.getByText(ANOMALIE.titre, { exact: true })).toBeHidden();
    await verifierLEtat(page, 'NC-4 — cloche fermée, une notification');

    // NC-5
    await courtier.publier(FILE, ANOMALIE);
    await expect(page.locator('.cloche__pastille')).toHaveText('1');

    // NC-6
    await cloche(page).click();
    const premiere = panneau(page).getByRole('listitem');
    await expect(premiere).toHaveCount(1);
    await expect(premiere).toContainText(ANOMALIE.titre);
    await expect(premiere).toContainText(ANOMALIE.corps);
    await expect(premiere).toContainText(LIBELLES.heure);
    await verifierLEtat(page, 'NC-6 — panneau ouvert, une notification');
    const clair = await contrastesDeLaPastille(page);
    expect(clair.chiffre, 'chiffre de la pastille, thème clair').toBeGreaterThanOrEqual(4.5);
    expect(clair.limite, 'pastille sur la barre, thème clair').toBeGreaterThanOrEqual(3);
    await page.evaluate(() => { document.documentElement.dataset['theme'] = 'sombre'; });
    const sombre = await contrastesDeLaPastille(page);
    expect(sombre.chiffre, 'chiffre de la pastille, thème sombre').toBeGreaterThanOrEqual(4.5);
    expect(sombre.limite, 'pastille sur la barre, thème sombre').toBeGreaterThanOrEqual(3);
    await verifierLAccessibilite(page, 'NC-6 — panneau ouvert, thème sombre');
    await page.evaluate(() => { document.documentElement.dataset['theme'] = 'clair'; });

    // NC-7
    await page.locator('#titre-des-notifications').focus();
    await page.keyboard.press('Tab');
    await expect(premiere.getByRole('link', { name: `Ouvrir : ${ANOMALIE.titre}` })).toBeFocused();
    await page.keyboard.press('Tab');
    await expect(premiere.getByRole('button', { name: `Masquer : ${ANOMALIE.titre}` })).toBeFocused();
    await page.keyboard.press('Tab');
    await expect(panneau(page)).toBeHidden();
    await expect(cloche(page)).toHaveAttribute('aria-expanded', 'false');

    // NC-8
    await cloche(page).click();
    await expect(panneau(page)).toBeVisible();
    // Le titre occupe toute la largeur : on le clique à son début, hors du panneau ancré à droite.
    await page.getByRole('heading', { name: 'Routes de l\'équipe', level: 1 }).click({ position: { x: 4, y: 4 } });
    await expect(panneau(page)).toBeHidden();

    // NC-9 — depuis US-573, l'accueil du pilotage est la rubrique « Coordination » du rail.
    // La notification suit la personne d'un écran à l'autre, sans rechargement.
    await page.getByRole('navigation', { name: 'Navigation principale' })
      .getByRole('link', { name: 'Coordination', exact: true }).click();
    await expect(page).toHaveURL(/\/accueil$/);
    await expect(page.locator('.cloche__pastille')).toHaveText('1');
    await cloche(page).click();
    await panneau(page).getByRole('link', { name: `Ouvrir : ${ANOMALIE.titre}` }).click();
    await expect(page).toHaveURL(/\/routes$/);
    await expect(panneau(page)).toBeHidden();
    await expect(page.locator('.cloche__pastille')).toHaveText('1');

    // NC-10
    await cloche(page).click();
    await panneau(page).getByRole('button', { name: `Masquer : ${ANOMALIE.titre}` }).click();
    await expect(panneau(page)).toContainText(LIBELLES.vide);
    await expect(page.locator('.cloche__pastille')).toHaveCount(0);
    await expect(page.locator('#titre-des-notifications')).toBeFocused();
    await verifierLEtat(page, 'NC-10 — notification masquée');
  });

  test('NC-11 — au-delà de neuf, « 9+ », et le panneau défile en lui-même', async ({ page }) => {
    test.slow();
    const courtier = await arriver(page);
    for (let rang = 0; rang < SERIE.nombre; rang++) {
      await courtier.publier(FILE, {
        ...ANOMALIE,
        identifiant: `b2680000-0000-4000-8000-0000000001${String(rang).padStart(2, '0')}`,
        sujet: 'TOURNEE_MODIFIEE',
        titre: `${SERIE.titre} ${rang + 1}`,
        corps: SERIE.corps,
        lien: SERIE.lien,
        le: `2026-12-14T10:${String(rang).padStart(2, '0')}:00`,
      });
    }
    await expect(page.locator('.cloche__pastille')).toHaveText('9+');
    await expect(cloche(page)).toHaveAccessibleName(LIBELLES.douze);
    await verifierLEtat(page, 'NC-11 — cloche fermée, douze notifications');

    await cloche(page).click();
    await expect(panneau(page).getByRole('listitem')).toHaveCount(SERIE.nombre);
    await verifierLEtat(page, 'NC-11 — panneau ouvert, douze notifications');
    const defile = await panneau(page).evaluate((element) => element.scrollHeight > element.clientHeight);
    expect(defile, 'le panneau défile en lui-même').toBe(true);
  });

  test('NC-12 — un message éphémère paraît, panneau ouvert : le panneau s\'arrête au-dessus, sans se recouvrir', async ({ page }) => {
    test.slow();
    const courtier = await arriver(page);
    for (let rang = 0; rang < SERIE.nombre; rang++) {
      await courtier.publier(FILE, {
        ...ANOMALIE,
        identifiant: `b2680000-0000-4000-8000-0000000002${String(rang).padStart(2, '0')}`,
        titre: `${SERIE.titre} ${rang + 1}`,
        corps: SERIE.corps,
        lien: SERIE.lien,
      });
    }
    for (const { nom, largeur, hauteur } of [
      { nom: 'S21', largeur: 360, hauteur: 800 },
      { nom: 'portable', largeur: 1280, hauteur: 800 },
    ]) {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await cloche(page).click();
      await expect(panneau(page)).toBeVisible();
      await page.evaluate((texte) => {
        const racine = document.querySelector('ts-racine');
        // Le crochet de développement d'Angular : le message part comme d'un écran, par le service de la coquille.
        (window as unknown as { ng: { getComponent(e: Element | null): { notifications: { erreur(t: string): void } } } })
          .ng.getComponent(racine).notifications.erreur(texte);
      }, LIBELLES.message);
      const message = page.getByRole('region', { name: 'Messages' }).locator('.message');
      await expect(message).toHaveCount(1);
      // Survolé, le message ne part pas (WCAG 2.2.1) : le temps de mesurer.
      await message.hover();
      await expect.poll(async () => {
        const boiteDuPanneau = (await panneau(page).boundingBox())!;
        const boiteDuMessage = (await message.boundingBox())!;
        return boiteDuPanneau.y + boiteDuPanneau.height <= boiteDuMessage.y + 0.5;
      }, { message: `NC-12 — ${nom} : le bas du panneau reste au-dessus du message` }).toBe(true);
      await verifierLePanneauOuvert(page, `NC-12 — ${nom}`);
      await verifierAucunTexteRecouvert(page, `NC-12 — ${nom}`);
      await verifierLAccessibilite(page, `NC-12 — ${nom}`);
      await page.getByRole('button', { name: 'Fermer le message' }).click();
      await expect(message).toHaveCount(0);
      // Sans message, le panneau reprend toute la hauteur disponible.
      await expect.poll(() => page.evaluate(() =>
        getComputedStyle(document.documentElement).getPropertyValue('--ts-reserve-des-messages').trim())).toBe('0px');
      await page.keyboard.press('Escape');
    }
  });
});
