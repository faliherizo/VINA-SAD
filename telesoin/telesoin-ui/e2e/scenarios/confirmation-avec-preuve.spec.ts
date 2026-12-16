import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { VISITE, activerLesMecanismesAPreuve } from '../librairie/services-rendus-simules';

/**
 * ADR-0103 — critère 7.6 du Devis (US-455) : l'établissement a activé les trois mécanismes candidats de la question
 * 7.6. L'intervenante fait signer l'usagère sur son appareil (tracé, ou nom tapé pour qui ne peut tracer), ou
 * confirme sur place, sa position relevée après l'avis; le pilotage consigne un appel de confirmation. Chaque preuve
 * se lit ensuite à la version confirmée.
 *
 * <p>Chaque état (mécanisme choisi, signature tracée, refus affiché, position relevée, appel saisi, preuve affichée)
 * est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni recouvrement, et des
 * cibles d'au moins 44 px — l'écran de signature est tendu à l'usager —, aux quatre largeurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const OCCURRENCE = `/agenda/occurrences/${VISITE}/service-rendu`;

async function ouvrir(page: Page, compte: NomDeCompte): Promise<void> {
  await seConnecter(page, compte);
  activerLesMecanismesAPreuve(page);
  await simulerLApi(page);
  await page.goto(OCCURRENCE);
  await expect(page.getByRole('heading', { name: 'Service rendu', level: 1 })).toBeVisible();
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
    await verifierLesCibles(page, `${ecran} — ${nom}`, 44);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

/** Un tracé de signature dans la zone, au doigt ou à la souris. */
async function tracer(page: Page): Promise<void> {
  const zone = page.getByRole('img', { name: /Zone de signature/ });
  await zone.scrollIntoViewIfNeeded();
  const cadre = (await zone.boundingBox())!;
  await page.mouse.move(cadre.x + 20, cadre.y + cadre.height / 2);
  await page.mouse.down();
  for (let pas = 1; pas <= 8; pas++) {
    await page.mouse.move(cadre.x + 20 + pas * (cadre.width / 10), cadre.y + cadre.height / 2 + (pas % 2 ? -20 : 20));
  }
  await page.mouse.up();
}

test.describe('Confirmation avec preuve (critère 7.6, ADR-0103)', () => {
  test('l’usagère signe la confirmation sur l’appareil de l’intervenante; la preuve scellée se lit à la version',
    async ({ page }) => {
      test.slow();
      await ouvrir(page, 'intervenant');
      const mecanisme = page.getByLabel('Mécanisme de confirmation');
      await expect(mecanisme.locator('option')).toHaveText(['Confirmation par l’intervenant',
        'Signature de l’usager', 'Confirmation géolocalisée sur place']);
      await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
      await mecanisme.selectOption({ label: 'Signature de l’usager' });
      await expect(page.getByLabel('Récapitulatif à signer')).toContainText('Usager : Boucher, Sophie');
      await expect(page.getByLabel('Récapitulatif à signer')).toContainText('Statut : Réalisé');
      await verifierLEtat(page, 'Signature de l’usager — récapitulatif et zone de tracé');

      await page.getByRole('button', { name: 'Confirmer le service' }).click();
      await expect(page.getByRole('alert').filter({ hasText: 'Écrivez le nom de qui signe.' })).toBeVisible();
      await page.getByLabel('Nom de qui signe').fill('Sophie Boucher');
      await page.getByRole('button', { name: 'Confirmer le service' }).click();
      await expect(page.getByRole('alert').filter({ hasText: 'Faites tracer la signature' })).toBeVisible();
      await verifierLEtat(page, 'Signature de l’usager — tracé exigé affiché');

      await tracer(page);
      await expect(page.getByText('Signature tracée.')).toBeVisible();
      await page.getByRole('button', { name: 'Confirmer le service' }).click();
      const versions = page.getByRole('list', { name: 'Versions du service rendu' });
      await expect(versions).toContainText('Signature de l’usager par inf.tremblay');
      await expect(versions).toContainText('Signée par Sophie Boucher (l’usager), tracé manuscrit.');
      await expect(versions).toContainText('Sceau : VinaSign, horodaté par une autorité tierce');
      await expect(versions.getByRole('img', { name: 'Tracé de la signature de Sophie Boucher' })).toBeVisible();
      await versions.getByText('Récapitulatif signé').click();
      await expect(versions).toContainText('Signataire : Sophie Boucher (l\'usager)');
      await verifierLEtat(page, 'Signature de l’usager — preuve à la version');
    });

  test('qui ne peut tracer tape son nom : le représentant signe sans pointage', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
    await page.getByLabel('Mécanisme de confirmation').selectOption({ label: 'Signature de l’usager' });
    await page.getByRole('radio', { name: 'Son représentant' }).check();
    await page.getByRole('radio', { name: 'Taper son nom (sans tracer)' }).check();
    await expect(page.getByRole('img', { name: /Zone de signature/ })).toHaveCount(0);
    await page.getByLabel('Nom de qui signe').fill('Marc Boucher');
    await verifierLEtat(page, 'Signature de l’usager — nom tapé');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    await expect(page.getByRole('list', { name: 'Versions du service rendu' }))
      .toContainText('Signée par Marc Boucher (son représentant), nom tapé.');
  });

  test('l’intervenante confirme sur place : avis, position relevée, constat sans coordonnées', async ({ page, context }) => {
    test.slow();
    await context.grantPermissions(['geolocation']);
    await context.setGeolocation({ latitude: 46.8139, longitude: -71.208, accuracy: 12 });
    await ouvrir(page, 'intervenant');
    await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
    await page.getByLabel('Mécanisme de confirmation').selectOption({ label: 'Confirmation géolocalisée sur place' });
    await expect(page.getByText(/vos\s+coordonnées ne le sont jamais/)).toBeVisible();
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    await expect(page.getByRole('alert').filter({ hasText: 'Relevez votre position' })).toBeVisible();
    await verifierLEtat(page, 'Géolocalisation — avis et refus affiché');

    await page.getByRole('button', { name: 'Relever ma position' }).click();
    await expect(page.getByText('Position relevée (incertitude 12 m)', { exact: false })).toBeVisible();
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    const versions = page.getByRole('list', { name: 'Versions du service rendu' });
    await expect(versions).toContainText('Dans la zone du lieu de la prestation — environ 100 m (tolérance 250 m).');
    await expect(versions).not.toContainText('46.81');
    await verifierLEtat(page, 'Géolocalisation — constat à la version');
  });

  test('le refus de partager sa position se consigne tel quel', async ({ page }) => {
    await ouvrir(page, 'intervenant');
    await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
    await page.getByLabel('Mécanisme de confirmation').selectOption({ label: 'Confirmation géolocalisée sur place' });
    await page.getByRole('button', { name: 'Confirmer sans partager ma position' }).click();
    await expect(page.getByRole('status').filter({ hasText: 'permission refusée' })).toBeVisible();
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    await expect(page.getByRole('list', { name: 'Versions du service rendu' }))
      .toContainText('Position non partagée : permission refusée à l’appareil (tolérance 250 m).');
  });

  test('le pilotage consigne l’appel de confirmation à l’usagère', async ({ page }) => {
    test.slow();
    await ouvrir(page, 'pilote');
    const mecanisme = page.getByLabel('Mécanisme de confirmation');
    await expect(mecanisme.locator('option')).toHaveText(['Saisie administrative a posteriori',
      'Appel de confirmation à l’usager']);
    await page.getByLabel('Statut de réalisation').selectOption({ label: 'Réalisé' });
    await mecanisme.selectOption({ label: 'Appel de confirmation à l’usager' });
    await page.getByLabel('Appel passé le').fill('2026-11-24T14:30');
    await page.getByRole('radio', { name: 'Oui' }).check();
    await page.getByLabel('Qui a répondu').fill('Sophie Boucher');
    await page.getByLabel('Ce qu’il ressort de l’appel').fill('Visite faite, pansement changé');
    await verifierLEtat(page, 'Appel de confirmation — saisi');
    await page.getByRole('button', { name: 'Confirmer le service' }).click();
    const versions = page.getByRole('list', { name: 'Versions du service rendu' });
    await expect(versions).toContainText('Appel de confirmation à l’usager par');
    await expect(versions).toContainText('Appel du 2026-11-24 14:30 — joint : Sophie Boucher.');
    await expect(versions).toContainText('Visite faite, pansement changé');
    await verifierLEtat(page, 'Appel de confirmation — preuve à la version');
  });
});
