import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import permissions from './donnees/permissions.json' with { type: 'json' };

/**
 * DYN-04, FONC-T01, DYN-09 (élément 4) — l'autorisation décide par permission.
 *
 * <p>Ce qui est éprouvé ici est ce que voit la personne : le menu et les gardes suivent la
 * navigation que sert le serveur, de sorte qu'un rôle personnalisé voit et ouvre l'écran de sa
 * permission sans rôle codé; et l'administration restreint un rôle à l'équipe. La décision
 * elle-même — permission, portée, équivalence des rôles de départ — est prouvée sur PostgreSQL
 * (PermissionsDynamiquesSurPostgresTest) et par les tests d'architecture.
 */
test.describe('Autorisation par permission (DYN-04, FONC-T01, DYN-09)', () => {
  const { navigation, portee } = permissions;

  test('DYN-09 — un rôle personnalisé voit au menu l’écran de sa permission, et l’ouvre', async ({ page }) => {
    await seConnecter(page, navigation.compte as NomDeCompte);
    await simulerLApi(page, { ecransParPermission: [navigation.ecranParPermission] });
    await page.goto('/accueil');

    await page.getByRole('button', { name: navigation.groupe, exact: true }).click();
    await expect(page.getByRole('link', { name: new RegExp(`^${navigation.entree}`) })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-09 — menu d’un rôle personnalisé');
    await page.getByRole('link', { name: new RegExp(`^${navigation.entree}`) }).click();

    await expect(page).toHaveURL(new RegExp(`${navigation.ecranParPermission}$`));
    await expect(page.getByRole('heading', { level: 1, name: navigation.titre })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-09 — écran ouvert par permission');
  });

  test('DYN-09 — sans la permission, l’écran quitte le menu et son adresse est refusée, avec la raison', async ({ page }) => {
    await seConnecter(page, navigation.compte as NomDeCompte);
    await simulerLApi(page);
    await page.goto('/accueil');

    await expect(page.getByRole('button', { name: navigation.groupe, exact: true })).toHaveCount(0);
    await page.getByRole('button', { name: navigation.groupeDeSesRoles, exact: true }).click();
    await expect(page.getByRole('link', { name: new RegExp(`^${navigation.entreeDeSesRoles}`) })).toBeVisible();
    await page.keyboard.press('Escape');

    await page.goto(navigation.ecranFerme);
    await expect(page).toHaveURL(/\/accueil$/);
    await expect(page.getByText('Écran non accessible').first()).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-09 — adresse refusée faute de permission');
  });

  test('FONC-T01 — l’administration restreint un rôle personnalisé aux usagers de ses équipes', async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/roles');

    await expect(page.getByText('Portée : tout l’établissement.').first()).toBeVisible();
    await page.getByRole('button', { name: 'Créer un rôle' }).click();
    const creation = page.getByRole('dialog', { name: 'Créer un rôle' });
    await creation.getByLabel('Libellé').fill(portee.libelle);
    await creation.getByLabel('Code').fill(portee.code);
    await creation.getByRole('checkbox', { name: portee.permission }).check();
    await creation.getByRole('button', { name: 'Enregistrer' }).click();

    const choix = page.getByLabel(`Portée — ${portee.libelle}`);
    await expect(choix).toHaveValue('ETABLISSEMENT');
    await choix.selectOption(portee.porteeChoisie);
    await expect(page.getByText(new RegExp(`s’exerce désormais sur : ${portee.libellePortee}`)).first()).toBeVisible();
    await expect(page.getByLabel(`Portée — ${portee.libelle}`)).toHaveValue(portee.porteeChoisie);
    await verifierLAccessibilite(page, 'FONC-T01 — portée d’un rôle');
  });
});
