import { Browser, BrowserContext, Page, TestInfo, expect, test } from '@playwright/test';

import DONNEES from './donnees/appel-video-ovh.json' with { type: 'json' };
import { seConnecter } from './librairie/ovh';
import { verifierLAccessibilite } from '../librairie/accessibilite';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Vidéoconférence sur un vrai serveur et son serveur média (`appel-video-ovh.cas.md`; US-633) : l'infirmière appelle
 * l'usagère depuis le dossier, l'usagère répond dans son espace web. Les essais locaux simulent l'API; ici tout est
 * réel — signalisation, jetons, serveur média, relais —, et la seule preuve qui compte est que chacune reçoive la
 * piste de l'autre : « Appel en cours » s'affiche dès la signalisation, avant le moindre paquet.
 */

// Caméra et micro simulés : sans eux, un navigateur sans périphérique ne publie rien, et l'absence de média ne
// prouverait rien sur le transport. La boîte d'autorisation est acceptée d'office.
test.use({
  launchOptions: {
    args: ['--use-fake-device-for-media-stream', '--use-fake-ui-for-media-stream',
      '--autoplay-policy=no-user-gesture-required'],
  },
  permissions: ['camera', 'microphone'],
});

const VIDEO = { width: 1280, height: 800 };
const EN_DIRECT = { timeout: 30_000 };

interface AppelLu {
  readonly identifiant: string;
  readonly avecVideo: boolean;
  readonly etat: string;
  readonly participants: readonly string[];
}

/** Chaque état, à chaque largeur : SGQRI 008 3.0 / WCAG 2.2 AA, aucun débordement ni recouvrement, cibles ≥ 24 px. */
async function controler(page: Page, etat: string): Promise<void> {
  for (const largeur of DONNEES.largeurs) {
    await page.setViewportSize({ width: largeur, height: 900 });
    const nom = `${etat} (${largeur} px)`;
    await verifierAucunDebordement(page, nom);
    await verifierAucunRecouvrementGeneral(page, nom);
    await verifierAucunTexteRecouvert(page, nom);
    await verifierLesCibles(page, nom);
    await verifierLAccessibilite(page, nom);
  }
  await page.setViewportSize(VIDEO);
}

/** L'espace web de l'usagère, dans un second contexte filmé lui aussi. */
async function ouvrirLUsagere(browser: Browser, info: TestInfo): Promise<{ contexte: BrowserContext; page: Page }> {
  const contexte = await browser.newContext({
    baseURL: info.project.use.baseURL, viewport: VIDEO, permissions: ['camera', 'microphone'],
    recordVideo: { dir: info.outputPath('usagere'), size: VIDEO },
  });
  const page = await contexte.newPage();
  await seConnecter(page, DONNEES.appelee as 'usagere');
  await page.goto(`/mon-espace/${DONNEES.usager}`, { waitUntil: 'domcontentloaded' });
  return { contexte, page };
}

/** L'infirmière ouvre l'appel depuis le dossier; rend l'identifiant que le serveur lui a donné. */
async function appeler(infirmiere: Page, video: boolean): Promise<string> {
  await infirmiere.goto(`/usagers/${DONNEES.usager}/notes-et-formulaires`, { waitUntil: 'domcontentloaded' });
  const nature = infirmiere.getByLabel("Nature de l'appel");
  await expect(nature).toBeVisible();
  await nature.selectOption({ label: DONNEES.nature });
  const ouverture = infirmiere.waitForResponse((r) => r.request().method() === 'POST'
    && /\/api\/appels$/.test(new URL(r.url()).pathname));
  await infirmiere.getByRole('button', { name: video ? 'Appel vidéo' : 'Appel audio' }).click();
  const reponse = await ouverture;
  expect(reponse.status(), 'ouverture de l’appel').toBeLessThan(300);
  const corps = await reponse.json() as { appel: { identifiant: string } };
  await expect(infirmiere.getByRole('region', { name: 'Appel en cours' })).toBeVisible(EN_DIRECT);
  return corps.appel.identifiant;
}

const sonnerie = (usagere: Page) => usagere.getByRole('alertdialog');

/** L'appel tel que le serveur le consigne, lu dans l'historique du dossier. */
async function appelAuServeur(page: Page, identifiant: string): Promise<AppelLu> {
  const reponse = await page.request.get(`/api/appels/usagers/${DONNEES.usager}?page=0&taille=20`);
  expect(reponse.status()).toBe(200);
  const { elements } = await reponse.json() as { elements: AppelLu[] };
  const appel = elements.find((a) => a.identifiant === identifiant);
  expect(appel, `appel ${identifiant} absent de l’historique`).toBeDefined();
  return appel as AppelLu;
}

test.describe.configure({ mode: 'serial' });

test.describe('Vidéoconférence sur un vrai serveur et son serveur média', () => {
  test.beforeEach(async ({ page }) => {
    await page.setViewportSize(VIDEO);
    await seConnecter(page, DONNEES.appelante as 'intervenante');
  });

  test('OVH-APPEL-1 — appel vidéo répondu : le média circule dans les deux sens, l’usagère raccroche',
    async ({ page: infirmiere, browser }, info) => {
      const { contexte, page: usagere } = await ouvrirLUsagere(browser, info);
      try {
        const appel = await appeler(infirmiere, true);
        await expect(sonnerie(usagere)).toContainText(DONNEES.libelles.sonnerieVideo, EN_DIRECT);
        await controler(usagere, 'usagère — la sonnerie');

        await sonnerie(usagere).getByRole('button', { name: 'Répondre', exact: true }).click();
        await expect(usagere.getByRole('region', { name: 'Appel en cours' })).toBeVisible(EN_DIRECT);
        await expect(infirmiere.locator('.appel__etat')).toHaveText(DONNEES.libelles.enCours, EN_DIRECT);
        for (const [nom, page] of [['infirmière', infirmiere], ['usagère', usagere]] as const) {
          await expect.poll(() => page.locator('.appel__scene video, .appel__scene audio').count(), {
            timeout: 45_000, message: `aucune piste distante reçue côté ${nom} : la signalisation a abouti, le média non`,
          }).toBeGreaterThan(0);
        }
        await controler(infirmiere, 'infirmière — appel en cours');
        await controler(usagere, 'usagère — appel en cours');

        await usagere.getByRole('button', { name: 'Raccrocher' }).click();
        await expect(infirmiere.getByText(DONNEES.libelles.termine)).toBeVisible(EN_DIRECT);
        await expect(infirmiere.getByRole('region', { name: 'Appel en cours' })).toHaveCount(0);
        await controler(infirmiere, 'infirmière — appel terminé');

        const consigne = await appelAuServeur(infirmiere, appel);
        expect(consigne.avecVideo).toBe(true);
        expect(consigne.etat).toBe(DONNEES.etats.termine);
        expect(consigne.participants.length, 'l’usagère est entrée dans la salle').toBeGreaterThan(0);
      } finally {
        await contexte.close();
      }
    });

  // Sur le web, « Pas maintenant » écarte la sonnerie sur cet écran seulement : aucun refus ne part au serveur
  // (le refus consigné, REFUSE, vient de l'application mobile). L'appel continue donc de sonner chez l'infirmière.
  test('OVH-APPEL-2 — appel audio écarté : la sonnerie ne revient pas, l’infirmière raccroche',
    async ({ page: infirmiere, browser }, info) => {
      const { contexte, page: usagere } = await ouvrirLUsagere(browser, info);
      try {
        const appel = await appeler(infirmiere, false);
        await expect(sonnerie(usagere)).toContainText(DONNEES.libelles.sonnerieAudio, EN_DIRECT);
        await expect(sonnerie(usagere), 'un appel audio s’annonce comme tel').not.toContainText('vidéo');
        await sonnerie(usagere).getByRole('button', { name: DONNEES.libelles.pasMaintenant, exact: true }).click();
        await expect(sonnerie(usagere)).toHaveCount(0, EN_DIRECT);
        await usagere.waitForTimeout(DONNEES.relectureMs);
        await expect(sonnerie(usagere), 'un appel écarté ne sonne plus au relevé suivant').toHaveCount(0);
        await controler(usagere, 'usagère — sonnerie écartée');

        await expect(infirmiere.getByRole('region', { name: 'Appel en cours' })).toBeVisible();
        await infirmiere.getByRole('button', { name: 'Raccrocher' }).click();
        await expect(infirmiere.getByRole('region', { name: 'Appel en cours' })).toHaveCount(0, EN_DIRECT);
        const consigne = await appelAuServeur(infirmiere, appel);
        expect(consigne.avecVideo).toBe(false);
        expect(consigne.etat).toBe(DONNEES.etats.annule);
      } finally {
        await contexte.close();
      }
    });

  test('OVH-APPEL-3 — l’infirmière raccroche pendant la sonnerie : l’espace de l’usagère cesse aussitôt de sonner',
    async ({ page: infirmiere, browser }, info) => {
      const { contexte, page: usagere } = await ouvrirLUsagere(browser, info);
      try {
        const appel = await appeler(infirmiere, true);
        await expect(sonnerie(usagere)).toBeVisible(EN_DIRECT);
        await infirmiere.getByRole('button', { name: 'Raccrocher' }).click();
        await expect(sonnerie(usagere)).toHaveCount(0, EN_DIRECT);
        await controler(usagere, 'usagère — après l’appel annulé');
        expect((await appelAuServeur(infirmiere, appel)).etat).toBe(DONNEES.etats.annule);
      } finally {
        await contexte.close();
      }
    });
});
