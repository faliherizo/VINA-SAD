import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import { ouvrirLeModeDEmploiDeLEcran, ouvrirLePanneauDuCompte } from '../librairie/coquille';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';
import { modeDEmploiLivre } from '../librairie/mode-d-emploi-livre';
import donnees from './donnees/documentation.json' with { type: 'json' };

/**
 * FONC-S10 (Contrat 10.15, 0.01.08) — documentation d'utilisateur.
 *
 * <p>Depuis chaque écran, le lien « Mode d'emploi » du panneau du compte (US-568) ouvre la section de cet écran, le focus posé
 * sur son titre. Le texte affiché est celui du mode d'emploi livré (les fichiers du serveur, lus
 * par la doublure), non une fixture. Que chaque écran du plan ait sa section est prouvé à la
 * construction (ModeDEmploiCouvreLaNavigationTest) ; que le serveur n'en serve que pour les
 * modules actifs et les écrans ouverts, sur PostgreSQL (ModeDEmploiSurPostgresTest).
 */
const LIVRE = modeDEmploiLivre();
const LIVRE_ANGLAIS = modeDEmploiLivre('en');

function titreDe(chemin: string, livre = LIVRE): string {
  const section = livre.find((candidate) => candidate.surface === 'WEB' && candidate.ecran === chemin);
  if (!section) {
    throw new Error(`Aucune section livrée pour ${chemin}`);
  }
  return section.titre;
}

test.describe('FONC-S10 — aide contextuelle par écran', () => {
  for (const { compte, chemin } of donnees.aideContextuelle) {
    test(`depuis ${chemin}, « Mode d'emploi » ouvre la section de l'écran`, async ({ page }) => {
      await seConnecter(page, compte as NomDeCompte);
      await simulerLApi(page);
      await page.goto(chemin);

      await ouvrirLeModeDEmploiDeLEcran(page);

      await expect(page).toHaveURL(new RegExp(`/aide\\?ecran=${encodeURIComponent(chemin)}$`));
      const titre = page.getByRole('heading', { level: 2, name: `Sur l'écran « ${titreDe(chemin)} »` });
      await expect(titre).toBeVisible();
      await expect(titre).toBeFocused();
      await verifierLAccessibilite(page, `FONC-S10 — aide de ${chemin}`);
    });
  }

  /*
   * Critère 1.2 (ADR-0122) : les mêmes ancres en anglais — le bouton de l'écran ouvre sa section traduite, le
   * focus sur son titre, et le lien de retour y ramène. Que chaque écran ait sa section dans chaque langue est
   * prouvé à la construction (ModeDEmploiCouvreLaNavigationTest, ModeDEmploiTraduitTest).
   */
  for (const { compte, chemin } of donnees.aideContextuelle) {
    test(`en anglais, depuis ${chemin}, « User guide for this screen » ouvre la section traduite`, async ({ page }) => {
      await seConnecter(page, compte as NomDeCompte);
      await simulerLApi(page);
      await page.goto(chemin);
      await page.getByRole('button', { name: 'English', exact: true }).click();
      await expect(page.locator('html')).toHaveAttribute('lang', 'en');

      await ouvrirLeModeDEmploiDeLEcran(page, 'User guide for this screen');

      await expect(page).toHaveURL(new RegExp(`/aide\\?ecran=${encodeURIComponent(chemin)}$`));
      const titre = page.getByRole('heading', { level: 2, name: `In the “${titreDe(chemin, LIVRE_ANGLAIS)}” screen` });
      await expect(titre).toBeVisible();
      await expect(titre).toBeFocused();
      await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
      await page.getByRole('link', { name: `Return to the “${titreDe(chemin, LIVRE_ANGLAIS)}” screen` }).click();
      await expect(page).toHaveURL(new RegExp(`${chemin}$`));
      await page.goto(`/aide?ecran=${encodeURIComponent(chemin)}`);
      await expect(page.getByRole('heading', { level: 2, name: `In the “${titreDe(chemin, LIVRE_ANGLAIS)}” screen` })).toBeVisible();
      await verifierLAccessibilite(page, `ADR-0122 — aide de ${chemin} en anglais`);
    });
  }

  test('le lien de retour ramène à l’écran d’où l’on vient', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/aide?ecran=%2Fcohorte');

    await page.getByRole('link', { name: `Revenir à l'écran « ${titreDe('/cohorte')} »` }).click();

    await expect(page).toHaveURL(/\/cohorte$/);
  });

  test('sur l’écran d’aide lui-même, le bouton ouvre le mode d’emploi complet', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/aide');

    const panneau = await ouvrirLePanneauDuCompte(page);
    await expect(panneau.getByRole('link', { name: "Mode d'emploi", exact: true })).toHaveAttribute('href', '/aide');
    await expect(page.locator('#aide-ecran-courant')).toHaveCount(0);
  });
});

test.describe('FONC-S10 — guide servi par écran et par module', () => {
  test('la section de l’écran est dépliée parmi les écrans; les onglets mobiles n’y figurent pas', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/aide?ecran=%2Ftableau-bord');

    const ecrans = page.getByRole('region', { name: 'Les écrans' });
    const ouverte = ecrans.locator('details[open]');
    await expect(ouverte).toHaveCount(1);
    await expect(ouverte.locator('summary')).toContainText(titreDe('/tableau-bord'));
    const ongletMobile = LIVRE.find((section) => section.surface === 'MOBILE' && section.ecran === donnees.ongletMobile);
    await expect(ecrans.getByText(ongletMobile?.titre ?? '', { exact: true })).toHaveCount(0);
    await verifierLAccessibilite(page, 'FONC-S10 — liste des écrans, section dépliée');
  });

  test('un écran fermé par son module n’a pas de section', async ({ page }) => {
    const { compte, chemin, resteOuvert } = donnees.ecranFerme;
    await seConnecter(page, compte as NomDeCompte);
    await simulerLApi(page, { ecransFermes: [chemin] });
    await page.goto('/aide');

    const ecrans = page.getByRole('region', { name: 'Les écrans' });
    await expect(ecrans.getByText(titreDe(resteOuvert), { exact: true })).toBeVisible();
    await expect(ecrans.getByText(titreDe(chemin), { exact: true })).toHaveCount(0);
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`l’aide d’un écran tient sans débordement ni recouvrement — ${nom} (${largeur} px)`, async ({ page }) => {
      await seConnecter(page, 'intervenant');
      await simulerLApi(page);
      await page.setViewportSize({ width: largeur, height: hauteur });
      await page.goto('/aide?ecran=%2Ftableau-bord');
      await expect(page.locator('#aide-ecran-courant')).toBeVisible();

      const ecran = `aide contextuelle à ${largeur} px`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierAucunTexteRecouvert(page, ecran);
      await verifierLesCibles(page, ecran);
    });
  }
});
