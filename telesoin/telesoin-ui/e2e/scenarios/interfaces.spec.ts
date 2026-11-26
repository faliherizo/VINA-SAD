import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import faitsIclsc from '../donnees/faits-iclsc.json' with { type: 'json' };
import annule from '../donnees/changement-annule.json' with { type: 'json' };
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { simulerLesInterfaces } from '../librairie/interfaces-simulees';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Interfaces HL7 v2 et changements de situation (lot J1, critères 19.12 et 5.4, ADR-0063). Le pilote lit le tableau
 * de suivi et ses alertes, diagnostique un message en erreur, en lit le contenu, le reprend; puis il décide les
 * changements de situation reçus : suspendre une hospitalisation, écarter un retour à domicile. Chaque état est
 * contrôlé : axe-core sans violation, aucun débordement ni recouvrement, aux quatre largeurs.
 */
const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
];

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

test.describe('Interfaces HL7 v2 et changements de situation (lot J1)', () => {
  test('lire le suivi et ses alertes, diagnostiquer, lire puis reprendre un message en erreur', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/interfaces');
    await expect(page.getByRole('heading', { name: 'Suivi des interfaces', level: 1 })).toBeVisible();
    await expect(page.getByText(/Erreurs — flux adt-chu/)).toBeVisible();
    await expect(page.getByText(/Silence — flux adt-hebergement/)).toBeVisible();
    await expect(page.getByRole('table')).toContainText('DCI_CHU');
    await expect(page.getByRole('row', { name: /iclsc/ })).toContainText('Sortant');
    await verifierLEtat(page, 'Interfaces — tableau');

    await page.getByLabel('Statut').selectOption('EN_ERREUR');
    await page.getByRole('button', { name: 'Afficher les messages' }).click();
    const message = page.locator('.message').filter({ hasText: 'MSG-0002' });
    await expect(message).toContainText('accusé AE, erreur 204');
    await message.getByRole('button', { name: 'Diagnostic' }).click();
    await expect(message.getByRole('list', { name: /Traitements du message MSG-0002/ })).toContainText('segment PID');
    await message.getByRole('button', { name: 'Lire le contenu' }).click();
    await expect(message.locator('pre')).toContainText('PID|1||R-99');
    await verifierLEtat(page, 'Interfaces — diagnostic et contenu');

    await message.getByRole('button', { name: 'Reprendre' }).click();
    await expect(page.getByText(/MSG-0002 : Traité/)).toBeVisible();
    await expect(page.getByText(/Erreurs — flux adt-chu/)).toHaveCount(0);
    await verifierLEtat(page, 'Interfaces — après reprise');
  });

  test('suspendre une hospitalisation reçue, écarter un retour à domicile avec un motif', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/changements-de-situation');
    await expect(page.getByRole('heading', { name: 'Changements de situation', level: 1 })).toBeVisible();
    const hospitalisation = page.getByRole('region', { name: 'Hospitalisation — Tremblay, Louise' });
    const retour = page.getByRole('region', { name: 'Retour à domicile — Gagnon, Paul' });
    await expect(retour.getByRole('button', { name: 'Suspendre les services' })).toHaveCount(0);
    await verifierLEtat(page, 'Changements de situation — à décider');

    await hospitalisation.getByLabel('Motif de suspension').selectOption({ index: 1 });
    await hospitalisation.getByLabel('Précision').fill('Hospitalisée au CHU');
    await hospitalisation.getByRole('button', { name: 'Suspendre les services' }).click();
    await expect(hospitalisation).toHaveCount(0);

    await retour.getByLabel('Motif pour écarter').fill('Services déjà repris');
    await retour.getByRole('button', { name: 'Écarter l\'alerte' }).click();
    await expect(page.getByText('Aucun changement de situation à décider.')).toBeVisible();

    await page.getByLabel('Afficher aussi les changements déjà décidés').check();
    await expect(page.getByText(/Services suspendus par pilote\.clinique/)).toBeVisible();
    await expect(page.getByText(/Écarté par pilote\.clinique .* Services déjà repris/)).toBeVisible();
    await verifierLEtat(page, 'Changements de situation — décidés');
  });

  // Cas : telesoin-api/telesoin-application/src/bdd/cas-d-essai/US-465-annulation-d-un-changement-de-situation.md (CE-02, CE-03).
  test('annulation par la source : rien n\'est repris, le pilote en prend acte avec un motif (US-465)', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await simulerLesInterfaces(page, [annule]);
    await page.goto('/changements-de-situation');
    const annulee = page.getByRole('region', { name: 'Hospitalisation — Roy, Jeanne' });
    await expect(annulee.getByText(/Annulé par DCI_CHU/)).toBeVisible();
    await expect(annulee.getByText(/Services suspendus par pilote\.clinique/)).toBeVisible();
    await expect(annulee.getByRole('button', { name: 'Suspendre les services' })).toHaveCount(0);
    await expect(annulee.getByRole('button', { name: 'Prendre acte de l’annulation' })).toBeDisabled();
    await verifierLEtat(page, 'Changements de situation — annulation à prendre en acte');
    await annulee.getByLabel('Ce que vous concluez de l’annulation').fill('Services à reprendre');
    await annulee.getByRole('button', { name: 'Prendre acte de l’annulation' }).click();
    await expect(annulee).toHaveCount(0);
  });

  // Cas : telesoin-api/telesoin-application/src/bdd/cas-d-essai/US-467-recevoir-d-i-clsc.md (CE-05, CE-06).
  test('reçus d\'I-CLSC : écarter exige un motif, accepter porte l\'identifiant (US-467)', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    const faits = faitsIclsc.map((fait) => ({ ...fait }));
    await page.route('**/api/interfaces/iclsc/faits?**', (route) => {
      const aDecider = new URL(route.request().url()).searchParams.get('aDecider') !== 'false';
      return route.fulfill({ json: faits.filter((fait) => !aDecider || fait.aDecider) });
    });
    await page.route('**/api/interfaces/iclsc/faits/*/*', (route) => {
      const fait = faits.find((connu) => route.request().url().includes(connu.identifiant))!;
      const { motif } = route.request().postDataJSON() as { motif: string | null };
      Object.assign(fait, { aDecider: false, issue: route.request().url().endsWith('/ecart') ? 'ECARTE' : 'ACCEPTE',
        motif, decidePar: 'pilote.clinique', decideLe: '2026-11-25T08:00:00Z' });
      return route.fulfill({ json: fait });
    });
    await page.goto('/faits-iclsc');
    await expect(page.getByRole('heading', { name: 'Reçus d’I-CLSC', level: 1 })).toBeVisible();
    const demande = page.getByRole('region', { name: 'Demande — Tremblay, Louise' });
    const identifiant = page.getByRole('region', { name: 'Identifiant I-CLSC — Gagnon, Paul' });
    await expect(demande.getByRole('button', { name: 'Écarter' })).toBeDisabled();
    await verifierLEtat(page, 'Reçus d’I-CLSC — à décider');
    await demande.getByLabel('Motif').fill('Demande déjà saisie');
    await demande.getByRole('button', { name: 'Écarter' }).click();
    await expect(demande).toHaveCount(0);
    await identifiant.getByRole('button', { name: 'Porter l’identifiant à la fiche' }).click();
    await expect(page.getByText('Aucun fait reçu d’I-CLSC à décider.')).toBeVisible();
    await page.getByLabel('Afficher aussi les faits déjà décidés').check();
    await expect(page.getByText(/Écarté par pilote\.clinique .* Demande déjà saisie/)).toBeVisible();
    await verifierLEtat(page, 'Reçus d’I-CLSC — décidés');
  });
});
