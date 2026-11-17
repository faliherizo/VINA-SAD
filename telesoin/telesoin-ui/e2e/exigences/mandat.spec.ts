import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import contrats from './donnees/contrats.json' with { type: 'json' };
import modeles from './donnees/modeles.json' with { type: 'json' };
import modules from './donnees/modules.json' with { type: 'json' };
import referentiels from './donnees/referentiels.json' with { type: 'json' };
import parametres from './donnees/parametres.json' with { type: 'json' };
import roles from './donnees/roles.json' with { type: 'json' };
import { declarerLesTests } from './verifier-exigences';

/**
 * Exigences MANDAT (DYN-01 à DYN-09) — plateforme dynamique.
 *
 * <p>Les interactions d'activation et de désactivation des modules (DYN-02) sont éprouvées en
 * détail dans `scenarios/tenants-et-roles.spec.ts` et `scenarios/catalogue-modules.spec.ts`.
 */
test.describe('Exigences MANDAT', () => {
  declarerLesTests('DYN-');

  test('DYN-02 — le catalogue montre permissions, référentiels et réglages de chaque module', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation/modules');

    const ia = modules.catalogue.find((module) => module.cle === 'ia-assistance')!;
    await expect(page.getByText(`Réglages : ${ia.reglages.map((r) => r.cle).join(' · ')}`)).toBeVisible();
    await expect(page.getByText('Référentiels : niveau-d-alerte · motif-de-fermeture-d-alerte')).toBeVisible();

    await page.locator('summary', { hasText: '3 permissions' }).click();
    await expect(page.getByText('plateforme.modules.gerer')).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-02 — catalogue, permissions dépliées');
  });

  test('DYN-02 — un réglage hors schéma est refusé avec sa raison; un réglage valide est retenu', async ({ page }) => {
    const scenario = modules.scenario;
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');

    await page.getByRole('button', { name: `Modules — ${scenario.etablissement}` }).click();
    await page.getByRole('button', { name: `Régler — ${scenario.module}` }).click();
    const dialogue = page.getByRole('dialog', { name: 'Régler un module' });
    const champ = dialogue.getByLabel(scenario.reglage);
    await expect(champ).toHaveValue('70');
    await expect(dialogue.getByText('Nombre entier de 50 à 99.')).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-02 — dialogue des réglages');

    // Hors bornes : le navigateur retient l'envoi, sans aller-retour. Le refus du serveur pour la
    // même règle est éprouvé sur PostgreSQL (ConfigurationDesModulesSurPostgresTest).
    let envois = 0;
    page.on('request', (requete) => {
      if (requete.method() === 'PUT' && requete.url().includes('/configuration')) envois++;
    });
    await champ.fill(scenario.valeurRefusee);
    await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
    expect(await champ.evaluate((element: HTMLInputElement) => element.checkValidity())).toBe(false);
    await expect(dialogue).toBeVisible();
    expect(envois).toBe(0);

    await champ.fill(scenario.valeurAcceptee);
    await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByText('Réglages enregistrés').first()).toBeVisible();
    await expect(dialogue).toBeHidden();

    await page.getByRole('button', { name: `Régler — ${scenario.module}` }).click();
    await expect(page.getByRole('dialog', { name: 'Régler un module' }).getByLabel(scenario.reglage))
      .toHaveValue(scenario.valeurAcceptee);
  });

  test('DYN-03 — l’administration ajoute et réordonne une valeur sans livraison; un code en double est refusé', async ({ page }) => {
    const { ajout, type } = referentiels.scenario;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/referentiels');

    await expect(page.getByRole('button', { name: new RegExp(type) })).toHaveAttribute('aria-current', 'true');
    await page.getByRole('button', { name: 'Ajouter une valeur' }).click();
    const dialogue = page.getByRole('dialog', { name: 'Ajouter une valeur' });
    await dialogue.getByLabel('Libellé français (obligatoire)').fill(ajout.libelleFrancais);
    await dialogue.getByLabel('Libellé anglais (facultatif)').fill(ajout.libelleAnglais);
    await dialogue.getByLabel('Code', { exact: true }).fill(ajout.code.toLowerCase());
    await expect(dialogue.getByLabel('Code', { exact: true })).toHaveValue(ajout.code);
    await verifierLAccessibilite(page, 'DYN-03 — ajout d’une valeur');
    await dialogue.getByRole('button', { name: 'Enregistrer' }).click();

    const ligne = page.getByRole('row', { name: new RegExp(ajout.libelleFrancais) });
    await expect(ligne).toBeVisible();
    await expect(page.getByRole('button', { name: new RegExp(`${type}.*4 actives sur 4`) })).toBeVisible();

    await ligne.getByRole('button', { name: /^Monter/ }).click();
    await expect(page.getByRole('row').nth(3)).toContainText(ajout.libelleFrancais);

    await page.getByRole('button', { name: 'Ajouter une valeur' }).click();
    await dialogue.getByLabel('Libellé français (obligatoire)').fill('Doublon');
    await dialogue.getByLabel('Code', { exact: true }).fill(ajout.code);
    await dialogue.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByText(/existe déjà/).first()).toBeVisible();
  });

  test('DYN-04 — l’administration compose un rôle de permissions et l’attribue; jamais à soi-même', async ({ page }) => {
    const { code, libelle, permission, compte, soiMeme } = roles.scenario;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/roles');

    await expect(page.getByRole('button', { name: /Modifier — Intervenant/ })).toHaveCount(0);
    await page.getByRole('button', { name: 'Créer un rôle' }).click();
    const creation = page.getByRole('dialog', { name: 'Créer un rôle' });
    await creation.getByLabel('Libellé').fill(libelle);
    await creation.getByLabel('Code').fill(code.toLowerCase());
    await expect(creation.getByLabel('Code')).toHaveValue(code);
    await creation.getByRole('checkbox', { name: permission }).check();
    await verifierLAccessibilite(page, 'DYN-04 — composition d’un rôle');
    await creation.getByRole('button', { name: 'Enregistrer' }).click();
    await expect(page.getByRole('heading', { name: new RegExp(libelle) })).toBeVisible();

    await page.getByRole('button', { name: `Attribuer — ${libelle}` }).click();
    const attribution = page.getByRole('dialog', { name: 'Attribuer un rôle' });
    await attribution.getByLabel('Identifiant du compte').fill(soiMeme);
    await attribution.getByRole('button', { name: 'Attribuer' }).click();
    await expect(page.getByText(/à soi-même/).first()).toBeVisible();

    await attribution.getByLabel('Identifiant du compte').fill(compte);
    await attribution.getByRole('button', { name: 'Attribuer' }).click();
    await expect(page.getByRole('button', { name: `Retirer ${libelle} à ${compte}` })).toBeVisible();
  });

  test('DYN-05 — l’administration fixe un paramètre, maintenant ou à une date future; l’historique le garde', async ({ page }) => {
    const { parametre, valeurRetenue, valeurFuture, dateFuture } = parametres.scenario;
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/parametres');

    const valeur = page.getByRole('spinbutton', { name: new RegExp(`^${parametre}`) });
    await expect(page.getByText('De 12 à 64. Par défaut : 12.')).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-05 — paramètres');

    await valeur.fill(valeurRetenue);
    await page.getByRole('button', { name: `Fixer ${parametre}` }).click();
    await expect(page.getByText('Paramètre fixé').first()).toBeVisible();
    await expect(page.getByRole('spinbutton', { name: `${parametre} — en vigueur : ${valeurRetenue}` })).toBeVisible();

    await valeur.fill(valeurFuture);
    await page.getByLabel('À partir du').first().fill(dateFuture);
    await page.getByRole('button', { name: `Fixer ${parametre}` }).click();
    await expect(page.getByText(new RegExp(`À venir.*${parametre} = ${valeurFuture}`))).toBeVisible();
    await expect(page.getByText('Historique (2)')).toBeVisible();
  });

  test('DYN-01 — contrat avec région au Canada et plafond; alerte au seuil; cycle de vie jusqu’à la clôture', async ({ page }) => {
    const s = contrats.scenario;
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');

    await page.getByRole('button', { name: `Contrat — ${s.etablissement}` }).click();
    const panneau = page.locator('#panneau-contrat');
    await panneau.getByLabel('Lot').fill(s.lot);
    await panneau.getByLabel('Début').fill(s.debut);
    await panneau.getByLabel('Fin de la durée initiale').fill(s.fin);
    await panneau.getByLabel('Plafond de licences (vide : aucun)').fill(s.plafond);
    await expect(panneau.getByLabel("Région d'hébergement")).toHaveValue(contrats.regionsAutorisees[0]!);
    await panneau.getByRole('button', { name: 'Enregistrer le contrat' }).click();
    await expect(panneau.getByText(s.alerte)).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-01 — contrat et licences');

    const ligne = page.getByRole('row', { name: new RegExp(s.etablissement) });
    await ligne.getByRole('button', { name: /^Engager la clôture/ }).click();
    const confirmation = page.getByRole('dialog', { name: 'Engager la clôture' });
    await expect(confirmation.getByText(/30 jours/)).toBeVisible();
    await confirmation.getByRole('button', { name: 'Engager la clôture' }).click();
    await expect(ligne.getByText('En clôture')).toBeVisible();
    await ligne.getByRole('button', { name: /^Clôturer/ }).click();
    await page.getByRole('dialog', { name: 'Clôturer' }).getByRole('button', { name: 'Clôturer' }).click();
    await expect(ligne.getByText('Clôturé')).toBeVisible();
    await expect(ligne.getByRole('button', { name: /^Réactiver|^Suspendre/ })).toHaveCount(0);
  });

  test('DYN-06 — capturer un modèle, l’appliquer, puis le réappliquer sans rien changer', async ({ page }) => {
    const s = modeles.scenario;
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation/modeles-de-parametrage');

    await page.getByLabel('Code', { exact: true }).fill(s.code);
    await page.getByLabel('Libellé').fill(s.libelle);
    await page.getByRole('button', { name: 'Capturer' }).click();
    await expect(page.getByRole('heading', { name: new RegExp(s.libelle) })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-06 — modèles');

    await page.getByRole('button', { name: `Appliquer ${s.libelle}` }).click();
    await expect(page.getByRole('status').filter({ hasText: s.premierResume })).toBeVisible();
    await expect(page.getByRole('cell', { name: /n'existe pas ou n'est pas attribuable/ })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-06 — rapport d’application');

    await page.getByRole('button', { name: `Appliquer ${s.libelle}` }).click();
    await expect(page.getByRole('status').filter({ hasText: s.secondResume })).toBeVisible();
  });
});
