import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import configurationVersionnee from './donnees/configuration-versionnee.json' with { type: 'json' };
import modules from './donnees/modules.json' with { type: 'json' };

/**
 * FONC-T05 — configuration publiée versionnée et immuable.
 *
 * <p>Ce qui est éprouvé ici est ce que voit la personne : chaque changement d'un rôle ou des réglages
 * d'un module paraît à l'historique comme une version numérotée et signée, et rien à l'écran ne
 * permet de la modifier. Que la base refuse de réécrire une version publiée est prouvé sur
 * PostgreSQL (ConfigurationVersionneeSurPostgresTest).
 */
test.describe('Configuration versionnée et immuable (FONC-T05)', () => {
  const { role, reglages, signataires } = configurationVersionnee;

  test('FONC-T05 — un rôle recomposé et attribué se relit version par version, avec ses attributions', async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/roles');

    await page.getByRole('button', { name: 'Créer un rôle' }).click();
    const creation = page.getByRole('dialog', { name: 'Créer un rôle' });
    await creation.getByLabel('Libellé').fill(role.libelle);
    await creation.getByLabel('Code').fill(role.code);
    await creation.getByRole('checkbox', { name: role.permission }).check();
    await creation.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(creation).toBeHidden();

    await page.getByRole('button', { name: `Modifier — ${role.libelle}` }).click();
    const modification = page.getByRole('dialog', { name: 'Modifier un rôle' });
    await modification.getByLabel('Libellé').fill(role.libelleModifie);
    await modification.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(modification).toBeHidden();

    await page.getByRole('button', { name: `Attribuer — ${role.libelleModifie}` }).click();
    const attribution = page.getByRole('dialog', { name: 'Attribuer un rôle' });
    await attribution.getByLabel('Identifiant du compte').fill(role.compte);
    await attribution.getByRole('button', { name: 'Attribuer' }).click();
    await expect(attribution).toBeHidden();

    await page.getByRole('button', { name: `Historique — ${role.libelleModifie}` }).click();
    const historique = page.getByRole('dialog', { name: 'Historique du rôle' });
    await expect(historique.getByText(`Version 2 — ${role.libelleModifie}`)).toBeVisible();
    await expect(historique.getByText(`Version 1 — ${role.libelle},`)).toBeVisible();
    await expect(historique.getByText(`signée par ${signataires.administration}`).first()).toBeVisible();
    await expect(historique.getByText(`Attribué à ${role.compte}`)).toBeVisible();
    await expect(historique.getByRole('button')).toHaveCount(1);
    await verifierLAccessibilite(page, 'FONC-T05 — historique d’un rôle');
    await page.keyboard.press('Escape');
    await expect(historique).toBeHidden();

    await page.getByRole('button', { name: 'Historique — Intervenant' }).click();
    const depart = page.getByRole('dialog', { name: 'Historique du rôle' });
    await expect(depart.getByText(`signée par ${signataires.plateforme}`)).toBeVisible();
    await expect(depart.getByText('Aucune attribution inscrite.')).toBeVisible();
    await verifierLAccessibilite(page, 'FONC-T05 — historique d’un rôle de départ');
  });

  test('FONC-T05 — des réglages changés publient une version signée; relus, ils l’affichent', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');

    await page.getByRole('button', { name: `Modules — ${reglages.etablissement}` }).click();
    await page.getByRole('button', { name: `Régler — ${reglages.module}` }).click();
    let dialogue = page.getByRole('dialog', { name: 'Régler un module' });
    await expect(dialogue.getByText('Historique des réglages')).toHaveCount(0);
    await dialogue.getByLabel(reglages.reglage).fill(reglages.valeur);
    await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(dialogue).toBeHidden();

    await page.getByRole('button', { name: `Régler — ${reglages.module}` }).click();
    dialogue = page.getByRole('dialog', { name: 'Régler un module' });
    await dialogue.getByText('Historique des réglages (1)').click();
    await expect(dialogue.getByText('Version 1')).toBeVisible();
    await expect(dialogue.getByText(`signée par ${signataires.exploitation}`)).toBeVisible();
    await expect(dialogue.getByText(`${reglages.reglage} = ${reglages.valeur}`)).toBeVisible();
    expect(modules.configuration['ia-assistance'].valeurs.seuilDeConfiance).not.toBe(reglages.valeur);
    await verifierLAccessibilite(page, 'FONC-T05 — historique des réglages d’un module');
  });
});
