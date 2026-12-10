import { Locator, Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/signature-sur-place-vinasign.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { VISITE, activerLesMecanismesAPreuve, offrirLaSignatureSurPlace } from '../librairie/services-rendus-simules';

/**
 * Critère 7.6 (US-606, ADR-0209) : l'usager, ou son représentant légal, signe la confirmation sur l'appareil de
 * l'intervenante, dans la session de VinaSign intégrée. L'API est simulée; l'interface du signataire aussi, sur
 * l'origine configurée. Cas : scenarios/signature-sur-place-vinasign.cas.md; données :
 * donnees/signature-sur-place-vinasign.json.
 */

const LARGEURS = [
  { nom: 'Samsung S21', largeur: 360, hauteur: 800 },
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const TITRE_DE_L_IFRAME = 'Signature sur place dans VinaSign';
const SUR_PLACE = 'Signer sur place dans une session VinaSign';

interface Echanges { ouvertures: Record<string, unknown>[]; annulations: string[]; confirmations: Record<string, unknown>[] }

function ecranDuSignataire(origineParente: string): string {
  return `<!doctype html><html lang="fr"><head><meta charset="utf-8"><title>VinaSign</title></head><body>
    <main><h1>Signer sur place</h1>
    <button id="signer" type="button" style="min-height:44px">Signer</button>
    <button id="refuser" type="button" style="min-height:44px">Refuser</button></main>
    <script>
      const parent_ = window.parent;
      parent_.postMessage({ source: 'vinasign', avis: 'ready' }, ${JSON.stringify(origineParente)});
      document.getElementById('signer').onclick = () =>
        parent_.postMessage({ source: 'vinasign', avis: 'signed' }, ${JSON.stringify(origineParente)});
      document.getElementById('refuser').onclick = () =>
        parent_.postMessage({ source: 'vinasign', avis: 'declined' }, ${JSON.stringify(origineParente)});
    </script></body></html>`;
}

/** L'écran du signataire sur l'origine de VinaSign, et les points d'entrée de la signature sur place (ADR-0209). */
async function simulerVinaSign(page: Page, echanges: Echanges): Promise<void> {
  const origineParente = new URL(test.info().project.use.baseURL ?? 'http://localhost:4200').origin;
  await page.route(`${DONNEES.origine}/**`, (route) => route.fulfill({ contentType: 'text/html',
    body: ecranDuSignataire(origineParente) }));
  await page.route('**/api/services-rendus/occurrences/*/signature-sur-place', async (route) => {
    echanges.ouvertures.push(route.request().postDataJSON());
    await route.fulfill({ status: 201, json: { enveloppe: DONNEES.enveloppe, adresse: DONNEES.adresse,
      origine: DONNEES.origine, expireLe: DONNEES.expireLe } });
  });
  await page.route('**/api/services-rendus/occurrences/*/signature-sur-place/*/annulation', async (route) => {
    echanges.annulations.push(decodeURIComponent(new URL(route.request().url()).pathname.split('/').at(-2)!));
    await route.fulfill({ status: 204, body: '' });
  });
  page.on('request', (requete) => {
    if (requete.method() === 'POST' && requete.url().endsWith(`/api/services-rendus/occurrences/${VISITE}`)) {
      echanges.confirmations.push(requete.postDataJSON());
    }
  });
}

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 44): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function ouvrirLaVisite(page: Page, echanges: Echanges, offerte = true): Promise<void> {
  await seConnecter(page, 'intervenant');
  activerLesMecanismesAPreuve(page);
  if (offerte) {
    offrirLaSignatureSurPlace(page);
  }
  await simulerLApi(page);
  await simulerVinaSign(page, echanges);
  await page.goto(`/agenda/occurrences/${VISITE}/service-rendu`);
  await expect(page.getByRole('heading', { name: 'Service rendu', level: 1 })).toBeVisible();
  await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
  await page.getByLabel('Mécanisme de confirmation').selectOption({ label: 'Signature de l’usager' });
}

async function ouvrirLaFenetre(page: Page): Promise<Locator> {
  await page.getByRole('radio', { name: SUR_PLACE }).check();
  await page.getByLabel('Nom de qui signe').fill(DONNEES.signataire);
  await page.getByRole('button', { name: 'Confirmer le service' }).click();
  const fenetre = page.getByRole('dialog', { name: 'Signature sur place avec VinaSign' });
  await expect(fenetre).toBeVisible();
  return fenetre;
}

function nouveauxEchanges(): Echanges {
  return { ouvertures: [], annulations: [], confirmations: [] };
}

test.describe('Signature de l’usager sur place avec VinaSign (critère 7.6, ADR-0209)', () => {
  test('CE-E1 à CE-E4 : l’usagère signe la confirmation sur l’appareil de l’intervenante', async ({ page }) => {
    test.slow();
    const echanges = nouveauxEchanges();
    await ouvrirLaVisite(page, echanges);
    await expect(page.getByRole('radio', { name: SUR_PLACE })).toBeVisible();

    await page.getByRole('radio', { name: SUR_PLACE }).check();
    await page.getByRole('radio', { name: 'Son représentant' }).check();
    await expect(page.getByText(`Le représentant légal signe au nom de l’usager, ${DONNEES.usager}.`)).toBeVisible();
    await expect(page.getByText(/jamais son texte/)).toBeVisible();
    await expect(page.getByRole('img', { name: /Zone de signature/ })).toHaveCount(0);
    await verifierLEtat(page, 'Signature sur place — représentant légal');
    await page.getByRole('radio', { name: 'L’usager', exact: true }).check();

    const fenetre = await ouvrirLaFenetre(page);
    expect(echanges.ouvertures).toHaveLength(1);
    expect(echanges.ouvertures[0]['preuve']).toEqual({ signature: { signataire: DONNEES.signataire,
      qualite: 'USAGER', trace: null, enveloppe: null } });
    await expect(fenetre).toContainText(`Remettez l’appareil à ${DONNEES.signataire}`);
    const iframe = fenetre.locator('iframe');
    await expect(iframe).toHaveAttribute('title', TITRE_DE_L_IFRAME);
    await expect(iframe).toHaveAttribute('src', DONNEES.adresse);
    await verifierLEtat(page, 'Signature sur place — fenêtre de VinaSign ouverte');

    await page.frameLocator(`iframe[title="${TITRE_DE_L_IFRAME}"]`).getByRole('button', { name: 'Signer' }).click();
    await expect(fenetre).toBeHidden();
    const versions = page.getByRole('list', { name: 'Versions du service rendu' });
    await expect(versions).toContainText(`Signée par ${DONNEES.signataire} (l’usager), sur place dans VinaSign.`);
    await expect(versions).toContainText(`Signé sur place dans une session VinaSign (enveloppe ${DONNEES.enveloppe}).`);
    expect(echanges.confirmations).toHaveLength(1);
    expect((echanges.confirmations[0]['preuve'] as Record<string, Record<string, unknown>>)['signature']['enveloppe'])
      .toBe(DONNEES.enveloppe);
    expect(echanges.annulations).toEqual([]);
    await verifierLEtat(page, 'Signature sur place — confirmation signée');
  });

  test('CE-E5 : la personne refuse; à la fermeture, l’enveloppe est abandonnée et rien n’est confirmé', async ({ page }) => {
    test.slow();
    const echanges = nouveauxEchanges();
    await ouvrirLaVisite(page, echanges);
    const fenetre = await ouvrirLaFenetre(page);
    await page.frameLocator(`iframe[title="${TITRE_DE_L_IFRAME}"]`).getByRole('button', { name: 'Refuser' }).click();
    await expect(fenetre.getByRole('alert')).toContainText('La personne a refusé de signer : rien n’est confirmé.');
    await verifierLEtat(page, 'Signature sur place — refus dans VinaSign');
    await fenetre.getByRole('button', { name: 'Fermer' }).click();
    await expect(fenetre).toBeHidden();
    await expect.poll(() => echanges.annulations).toEqual([DONNEES.enveloppe]);
    await expect(page.getByText('Signature sur place abandonnée : rien n’est confirmé.')).toBeAttached();
    expect(echanges.confirmations).toEqual([]);
    await expect(page.getByRole('button', { name: 'Confirmer le service' })).toBeVisible();
    await verifierLEtat(page, 'Signature sur place — abandonnée');
  });

  test('CE-E6 : un avis « signé » venu d’une autre origine est ignoré', async ({ page }) => {
    test.slow();
    const echanges = nouveauxEchanges();
    await ouvrirLaVisite(page, echanges);
    const fenetre = await ouvrirLaFenetre(page);
    await page.evaluate(() => window.postMessage({ source: 'vinasign', avis: 'signed' }, '*'));
    await page.waitForTimeout(300);
    await expect(fenetre).toBeVisible();
    expect(echanges.confirmations).toEqual([]);
  });

  test('CE-E7 : non retenue par l’établissement, la façon « sur place » n’est pas proposée', async ({ page }) => {
    const echanges = nouveauxEchanges();
    await ouvrirLaVisite(page, echanges, false);
    await expect(page.getByRole('radio', { name: 'Tracer sa signature' })).toBeVisible();
    await expect(page.getByRole('radio', { name: SUR_PLACE })).toHaveCount(0);
  });
});
