import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { Page, expect, test } from '@playwright/test';

import donnees from '../donnees/gabarits-de-plan.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Critère 4.2 du Devis, point ambigu 4.2 (ADR-0142) : l'organisme adopte un gabarit normé sans développement — il
 * importe le gabarit de départ du PTI livré dans le dépôt, le relit en aperçu, l'active pour le PTI —, et le PTI
 * s'ouvre, se refuse, se lit et se révise selon ses rubriques. Cas : `gabarits-de-plan.cas.md`.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

/** Le gabarit de départ tel que le dépôt le livre (telesoin/gabarits-de-plan), lu depuis la racine de l'interface. */
const FICHIER = resolve(process.cwd(), donnees.fichier);

async function ouvrir(page: Page, compte: NomDeCompte, adresse = '/plans-d-intervention'): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(adresse);
}

async function verifierLEtat(page: Page, ecran: string, cibleMinimale = 44): Promise<void> {
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, cibleMinimale);
  }
}

/** Le gabarit de départ importé et activé pour le PTI, comme le pilotage l'aurait fait à l'écran. */
async function adopterLePti(page: Page): Promise<void> {
  const fichier = JSON.parse(readFileSync(FICHIER, 'utf-8')) as { code: string };
  await page.evaluate(async ({ corps, type, code }) => {
    await fetch('/api/plans-d-intervention/gabarits', { method: 'POST', headers: { 'Content-Type': 'application/json' },
      body: JSON.stringify(corps) });
    await fetch(`/api/plans-d-intervention/gabarits/activations/${type}`, { method: 'PUT',
      headers: { 'Content-Type': 'application/json' }, body: JSON.stringify({ code, version: 1 }) });
  }, { corps: fichier, type: donnees.typeIdentifiant, code: fichier.code });
}

test.describe('Gabarits de plan (critère 4.2, ADR-0142)', () => {
  test('le pilotage importe le gabarit de départ du PTI après l’aperçu, puis l’active pour le PTI', async ({ page }) => {
    // Depuis US-579, les gabarits de plan sont rangés au paramétrage de l'administration.
    await ouvrir(page, 'pilote', '/parametrage/types-de-plan');
    const gabarits = page.getByRole('region', { name: 'Gabarits de plan' });
    await expect(gabarits).toContainText('Aucun gabarit importé : chaque type de plan est en forme libre.');
    await verifierLEtat(page, 'Gabarits — rien de semé');

    await gabarits.getByLabel('Fichier de gabarit (JSON)').setInputFiles(FICHIER);
    const apercu = gabarits.getByRole('region', { name: /Aperçu : Plan thérapeutique infirmier \(PTI\)/ });
    await expect(apercu).toContainText('Première version de ce gabarit dans l’établissement.');
    await expect(apercu).toContainText('Constats de l\'évaluation (obligatoire)');
    await expect(apercu).toContainText('Problème ou besoin prioritaire — texte, obligatoire');
    await expect(apercu).toContainText('closes par « Résolu / satisfait »');
    await expect(apercu).toContainText('À confirmer par l’organisme');
    await verifierLEtat(page, 'Gabarits — aperçu');

    await apercu.getByRole('button', { name: 'Importer cette version' }).click();
    await expect(gabarits.getByRole('list', { name: 'Versions importées' }))
      .toContainText('Plan thérapeutique infirmier (PTI) — structure OIIQ — version 1');
    await gabarits.locator('#activation-type').selectOption({ label: donnees.type });
    await gabarits.locator('#activation-gabarit').selectOption({ index: 1 });
    await gabarits.getByRole('button', { name: 'Enregistrer', exact: true }).click();
    await expect(gabarits.getByRole('list', { name: 'Gabarit de chaque type de plan' }))
      .toContainText('Suit « Plan thérapeutique infirmier (PTI) — structure OIIQ », version 1.');
    await verifierLEtat(page, 'Gabarits — activé', 24);
  });

  test('un PTI s’ouvre selon ses rubriques, se refuse sans constat, se lit et se révise sans rien effacer',
    async ({ page }) => {
      // Six états, chacun aux quatre largeurs : plus long qu'un essai ordinaire.
      test.slow();
      await ouvrir(page, 'intervenant');
      await adopterLePti(page);
      await page.getByRole('button', { name: `Voir les plans de ${donnees.usager}` }).click();
      await page.getByRole('button', { name: 'Ouvrir un plan' }).click();
      await page.getByLabel('Type de plan').selectOption({ label: donnees.type });
      await expect(page.locator('#plan-gabarit-aide'))
        .toContainText('Suit le gabarit « Plan thérapeutique infirmier (PTI) — structure OIIQ », version 1');
      await expect(page.getByRole('group', { name: 'Constats de l\'évaluation (obligatoire)' })).toBeVisible();
      await expect(page.getByRole('button', { name: 'Ajouter un élément' })).toHaveCount(0);
      await page.getByLabel('Titre du plan').fill(donnees.titre);
      await verifierLEtat(page, 'Plan normé — ouverture');

      await page.getByRole('button', { name: 'Ajouter une inscription : Suivi clinique — directives infirmières' }).click();
      await page.locator('#registre-directives-0-initiales').fill(donnees.initiales);
      await page.locator('#registre-directives-0-constat').fill('1');
      await page.locator('#registre-directives-0-directive').fill(donnees.directive);
      await page.getByRole('button', { name: 'Enregistrer', exact: true }).click();
      await expect(page.getByText(/« Constats de l'évaluation » est obligatoire/).first()).toBeVisible();
      await verifierLEtat(page, 'Plan normé — refus', 24);

      await page.getByRole('button', { name: 'Ajouter une inscription : Constats de l\'évaluation' }).click();
      await page.locator('#registre-constats-0-initiales').fill(donnees.initiales);
      await page.locator('#registre-constats-0-probleme-ou-besoin').fill(donnees.constat);
      await page.getByRole('button', { name: 'Enregistrer', exact: true }).click();
      await expect(page.getByRole('heading', { name: donnees.titre })).toBeVisible();
      const constats = page.getByRole('region', { name: 'Constats de l\'évaluation' });
      await expect(constats).toContainText('N° 1');
      await expect(constats).toContainText(donnees.constat);
      await expect(constats).toContainText('Ouverte');
      await verifierLEtat(page, 'Plan normé — lu', 24);

      await page.getByRole('button', { name: 'Réviser le plan' }).click();
      await page.getByLabel('Motif de la révision').fill(donnees.motif);
      await page.locator('#registre-constats-0-close-le').fill('2026-11-27');
      await page.locator('#registre-constats-0-close-par').fill(donnees.initiales);
      await page.locator('#registre-directives-0-close-le').fill('2026-11-27');
      await page.locator('#registre-directives-0-close-par').fill(donnees.initiales);
      await page.getByRole('button', { name: 'Ajouter une inscription : Constats de l\'évaluation' }).click();
      await page.locator('#registre-constats-1-initiales').fill(donnees.initiales);
      await page.locator('#registre-constats-1-probleme-ou-besoin').fill(donnees.secondConstat);
      await verifierLEtat(page, 'Plan normé — révision', 24);

      await page.getByRole('button', { name: 'Enregistrer', exact: true }).click();
      await expect(page.getByText('Version 2 enregistrée.').first()).toBeVisible();
      // Les avis de l'enregistrement et du refus précédent se ferment : ils ne doivent rien masquer de la comparaison.
      const avis = page.getByRole('region', { name: 'Messages' }).getByRole('button', { name: 'Fermer le message' });
      while (await avis.count() > 0) {
        // Un avis peut se fermer de lui-même entre le compte et le clic.
        await avis.first().click({ timeout: 2_000 }).catch(() => undefined);
      }
      await page.getByLabel('Version la plus ancienne').selectOption({ label: 'Version 1' });
      await page.getByLabel('Version la plus récente').selectOption({ label: 'Version 2' });
      await page.getByRole('button', { name: 'Comparer', exact: true }).click();
      const inscriptions = page.getByRole('list', { name: 'Inscriptions ajoutées ou closes' });
      await expect(inscriptions).toContainText('Close : Constats de l\'évaluation, n° 1');
      await expect(inscriptions).toContainText('Close : Suivi clinique — directives infirmières, n° 1');
      await expect(inscriptions).toContainText('Inscrite : Constats de l\'évaluation, n° 2');
      await verifierLEtat(page, 'Plan normé — comparaison', 24);
    });
});
