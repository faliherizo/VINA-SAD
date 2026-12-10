import { expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { ecransDeLaRubrique, rail } from '../librairie/coquille';
import { verifierAucunRecouvrementGeneral } from '../librairie/mise-en-page';
import navigation from './donnees/navigation.json' with { type: 'json' };
import referentiels from './donnees/referentiels.json' with { type: 'json' };
import { declarerLesTests } from './verifier-exigences';

/** Règles transversales (FONC-T01 à T07). */
test.describe('Exigences transversales', () => {
  declarerLesTests('FONC-T');

  test('FONC-T06 — la fonction d\'un module inactif est annoncée comme non offerte, non comme une panne', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.route('**/api/questionnaires**', (route) =>
      route.fulfill({
        status: 404,
        contentType: 'application/problem+json',
        json: {
          title: 'Fonction non offerte à cet établissement',
          status: 404,
          code: 'erreur.module-indisponible',
          module: 'questionnaires',
          detail: 'Cette fonction relève du module « questionnaires », qui n\'est pas offert à votre établissement.',
        },
      }),
    );
    await page.goto('/questionnaires');

    await expect(page.getByText('Fonction non offerte à votre établissement').first()).toBeVisible();
    await expect(page.getByText(/module « questionnaires »/).first()).toBeVisible();
  });

  for (const scenario of navigation.scenarios) {
    test(`FONC-T06 / DYN-09 — ${scenario.titre} : ses écrans quittent le menu`, async ({ page }) => {
      await seConnecter(page, scenario.compte as NomDeCompte);
      await simulerLApi(page, { ecransFermes: scenario.ecransFermes });
      await page.goto('/accueil');

      // Le menu, depuis la refonte (US-568) : les rubriques du rail, chacune présentant ses écrans sur sa page.
      for (const { rubrique, offerts, retires } of scenario.menu) {
        const ecrans = await ecransDeLaRubrique(page, rubrique);
        for (const offert of offerts) {
          await expect(ecrans.getByRole('link', { name: new RegExp(`^${offert}`) }).first()).toBeVisible();
        }
        for (const retire of retires) {
          await expect(ecrans.getByRole('link', { name: new RegExp(`^${retire}`) })).toHaveCount(0);
          await expect(rail(page).getByRole('link', { name: new RegExp(`^${retire}`) })).toHaveCount(0);
        }
      }
      for (const disparue of scenario.rubriquesDisparues) {
        await expect(rail(page).getByRole('link', { name: disparue, exact: true })).toHaveCount(0);
      }
      await verifierLAccessibilite(page, `FONC-T06 — menu sans ${scenario.ecransFermes.join(', ')}`);
    });

    test(`FONC-T06 — ${scenario.titre} : l'adresse directe est refusée, avec la raison`, async ({ page }) => {
      await seConnecter(page, scenario.compte as NomDeCompte);
      await simulerLApi(page, { ecransFermes: scenario.ecransFermes });
      await page.goto(scenario.adresseFermee);

      await expect(page).toHaveURL(/\/accueil$/);
      await expect(page.getByText('Fonction non offerte à votre établissement').first()).toBeVisible();
    });
  }

  /*
   * FONC-T06 — une sous-partie d'écran qui relève d'un module éteint est absente, non affichée
   * puis refusée : aucun appel ne part vers son API, aucun avis d'erreur ne paraît, et l'écran qui
   * l'héberge reste conforme. Le reste de l'écran demeure — c'est ce qui distingue une sous-partie
   * retirée d'un écran en panne.
   */
  for (const scenario of navigation.sousParties) {
    test(`FONC-T06 — ${scenario.titre}`, async ({ page }) => {
      const adresses: string[] = [];
      page.on('request', (requete) => adresses.push(new URL(requete.url()).pathname));
      await seConnecter(page, scenario.compte as NomDeCompte);
      await simulerLApi(page, {
        modulesInactifs: scenario.modulesInactifs,
        ecransFermes: scenario.ecransFermes ?? [],
      });
      await page.goto(scenario.adresse);

      for (const presente of scenario.presentes) {
        await expect(
          page.getByRole(presente.role as 'region', { name: presente.nom, exact: true }).first(),
        ).toBeVisible();
      }
      await page.waitForLoadState('networkidle');

      for (const absente of scenario.absentes) {
        // Le lien de l'en-tête porte le compte de non-lus dans son nom : il se reconnaît à son début.
        const exact = absente.role !== 'link';
        await expect(page.getByRole(absente.role as 'region', { name: absente.nom, exact })).toHaveCount(0);
      }
      for (const texte of scenario.textesAbsents ?? []) {
        await expect(page.getByText(texte)).toHaveCount(0);
      }
      for (const interdit of scenario.appelsInterdits) {
        expect(adresses.filter((adresse) => adresse.includes(interdit)), `appels vers ${interdit}`).toEqual([]);
      }
      await expect(page.locator('.messages .message[data-ton="erreur"]')).toHaveCount(0);
      await verifierAucunRecouvrementGeneral(page, `FONC-T06 — ${scenario.titre}`);
      await verifierLAccessibilite(page, `FONC-T06 — ${scenario.titre}`);
    });
  }

  test('FONC-T04 — une valeur se désactive, reste lisible, et ne peut être supprimée', async ({ page }) => {
    const { aDesactiver } = referentiels.scenario;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/referentiels');

    const ligne = page.getByRole('row', { name: new RegExp(aDesactiver) });
    await expect(ligne.getByRole('button', { name: /Supprimer/ })).toHaveCount(0);
    await ligne.getByRole('button', { name: /^Désactiver/ }).click();

    await expect(page.getByText(`« ${aDesactiver} » n'est plus proposée`).first()).toBeVisible();
    await expect(ligne.getByText('Désactivée')).toBeVisible();
    await verifierLAccessibilite(page, 'FONC-T04 — valeur désactivée');

    // Accumulées, les désactivées se masquent sur demande; elles restent lisibles par défaut.
    const masque = page.getByRole('checkbox', { name: /^Masquer les valeurs désactivées \(\d+\)$/ });
    await masque.check();
    await expect(ligne).toHaveCount(0);
    await verifierAucunRecouvrementGeneral(page, 'FONC-T04 — désactivées masquées');
    await verifierLAccessibilite(page, 'FONC-T04 — désactivées masquées');
    await masque.uncheck();
    await ligne.getByRole('button', { name: /^Réactiver/ }).click();
    await expect(ligne.getByText('Active', { exact: true })).toBeVisible();
  });

  test('FONC-T03 — la liste « Nature » d’une note est celle du référentiel de l’établissement', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/usagers/44444444-4444-4444-8444-444444444444/notes-et-formulaires');

    const nature = page.getByRole('region', { name: 'Interventions réalisées' }).getByRole('combobox', { name: /^Nature/ });
    const attendus = referentiels.valeurs['type-d-intervention'].filter((v) => v.active).map((v) => v.libelleFrancais);
    await expect(nature.locator('option')).toHaveText(attendus);
  });
});
