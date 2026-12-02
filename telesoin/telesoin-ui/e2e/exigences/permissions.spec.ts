import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, compte, seConnecter } from '../librairie/connexion';
import { ecransDeLaRubrique, rail } from '../librairie/coquille';
import permissions from './donnees/permissions.json' with { type: 'json' };

/**
 * DYN-04, FONC-T01, DYN-09 (élément 4) — l'autorisation décide par permission.
 *
 * <p>Ce qui est éprouvé ici est ce que voit la personne : le menu — les rubriques du rail et les écrans que leur page
 * présente (US-568) — et les gardes suivent la
 * navigation que sert le serveur, de sorte qu'un rôle personnalisé voit et ouvre l'écran de sa
 * permission sans rôle codé; et l'administration restreint un rôle à l'équipe. La décision
 * elle-même — permission, portée, équivalence des rôles de départ — est prouvée sur PostgreSQL
 * (PermissionsDynamiquesSurPostgresTest) et par les tests d'architecture; la portée d'équipe des
 * listes (file d'alertes, cohorte, tâches) et du dossier l'est aussi, parce que c'est une clause de
 * requête qu'une API simulée ne ferait que recopier.
 */
test.describe('Autorisation par permission (DYN-04, FONC-T01, DYN-09)', () => {
  const { navigation, portee } = permissions;

  test('DYN-09 — un rôle personnalisé voit au menu l’écran de sa permission, et l’ouvre', async ({ page }) => {
    await seConnecter(page, navigation.compte as NomDeCompte);
    await simulerLApi(page, { ecransParPermission: [navigation.ecranParPermission] });
    await page.goto('/accueil');

    const ecrans = await ecransDeLaRubrique(page, navigation.rubrique);
    const entree = ecrans.getByRole('link', { name: new RegExp(`^${navigation.entree}`) });
    await expect(entree).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-09 — menu d’un rôle personnalisé');
    await entree.click();

    await expect(page).toHaveURL(new RegExp(`${navigation.ecranParPermission}$`));
    await expect(page.getByRole('heading', { level: 1, name: navigation.titre })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-09 — écran ouvert par permission');
  });

  test('DYN-09 — sans la permission, l’écran quitte le menu et son adresse est refusée, avec la raison', async ({ page }) => {
    await seConnecter(page, navigation.compte as NomDeCompte);
    await simulerLApi(page);
    await page.goto('/accueil');

    // Ses rôles lui ouvrent la rubrique — le parc y est rangé —, mais l'écran de la permission n'y figure plus.
    const ecrans = await ecransDeLaRubrique(page, navigation.rubrique);
    await expect(ecrans.getByRole('link', { name: new RegExp(`^${navigation.entreeDeSesRoles}`) })).toBeVisible();
    await expect(ecrans.getByRole('link', { name: new RegExp(`^${navigation.entree}`) })).toHaveCount(0);

    await page.goto(navigation.ecranFerme);
    await expect(page).toHaveURL(/\/accueil$/);
    await expect(page.getByText('Écran non accessible').first()).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-09 — adresse refusée faute de permission');
  });

  /*
   * Un compte dont les rôles n'ouvrent pas ces écrans les reçoit de la navigation servie, comme un
   * rôle personnalisé qui en porte la permission. L'utilisation, les rapports et la console d'essai
   * (DYN-09) en sont : la console se prouve sur l'inscription, le magasinier l'ouvrant déjà par rôle.
   */
  for (const { compte, ecrans } of permissions.ecransRestants) {
    test(`DYN-09 — les écrans professionnels naguère réservés par rôle s’ouvrent aussi par permission (${compte})`, async ({ page }) => {
      await seConnecter(page, compte as NomDeCompte);
      await simulerLApi(page, { ecransParPermission: ecrans.map((ecran) => ecran.chemin) });
      await page.goto('/accueil');

      for (const ecran of ecrans) {
        const avant = new URL(page.url()).pathname;
        await rail(page).getByRole('link', { name: ecran.rubrique, exact: true }).click();
        await page.waitForURL((adresse) => adresse.pathname !== avant);
        await verifierLAccessibilite(page, `DYN-09 — menu ouvert par permission (${ecran.chemin})`);
        // Une rubrique d'un seul écran y mène tout droit; sinon sa page le présente parmi les autres.
        if (new URL(page.url()).pathname !== ecran.chemin) {
          const entree = page.getByRole('main').getByRole('link', { name: new RegExp(`^${ecran.entree}`) }).first();
          await expect(entree).toBeVisible();
          await entree.click();
        }

        await expect(page).toHaveURL(new RegExp(`${ecran.chemin}$`));
        await expect(page.getByRole('heading', { level: 1, name: ecran.titre })).toBeVisible();
        await verifierLAccessibilite(page, `DYN-09 — écran ouvert par permission (${ecran.chemin})`);
      }
    });
  }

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

  /*
   * La décision vit au serveur (PorteeDuDossier, PermissionsDynamiquesSurPostgresTest); ce qui
   * s'éprouve ici est ce qu'en voit la personne : le refus et sa raison, annoncés, et rien du dossier
   * qu'il protège.
   */
  test('FONC-T01 — le dossier de santé d’un usager hors de ses équipes est refusé, avec la raison', async ({ page }) => {
    const { dossierHorsEquipe } = permissions;
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.route('**/api/usagers/*/sante**', async (route) => {
      await route.fulfill({
        status: 403,
        contentType: 'application/problem+json',
        json: { title: 'Accès refusé', status: 403, detail: dossierHorsEquipe.raison },
      });
    });
    await page.goto(`/usagers/${dossierHorsEquipe.usager}/sante`);

    await expect(page.getByText('Accès refusé').first()).toBeVisible();
    await expect(page.getByText(dossierHorsEquipe.raison).first()).toBeVisible();
    await expect(page.getByText(dossierHorsEquipe.contenuProtege)).toHaveCount(0);
    await verifierLAccessibilite(page, 'FONC-T01 — dossier de santé hors de ses équipes');
  });

  /*
   * Le dossier de télésuivi ne prend plus un refus pour une absence : « Dossier introuvable » sur un
   * dossier qui existe ferait chercher une erreur de saisie là où il fallait s'adresser à son équipe.
   */
  test('FONC-T01 — le dossier de télésuivi d’un usager hors de ses équipes dit le refus, non l’absence', async ({ page }) => {
    const { dossierHorsEquipe } = permissions;
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.route('**/api/usagers/*/dossier', async (route) => {
      await route.fulfill({
        status: 403,
        contentType: 'application/problem+json',
        json: { title: 'Accès refusé', status: 403, detail: dossierHorsEquipe.raison },
      });
    });
    await page.goto(`/usagers/${dossierHorsEquipe.usager}/notes-et-formulaires`);

    await expect(page.getByRole('status').filter({ hasText: dossierHorsEquipe.raison }).first()).toBeVisible();
    await expect(page.getByText('Dossier introuvable')).toHaveCount(0);
    await verifierLAccessibilite(page, 'FONC-T01 — dossier de télésuivi hors de ses équipes');
  });

  /*
   * Les routes du dossier suivent la permission que décident ses adresses, non une liste de rôles
   * (DYN-09) : un compte du parc à qui un rôle personnalisé donne la consultation ouvre le dossier de
   * santé et la file d'interprétation; sans elle, l'adresse est refusée avant tout appel. Le dossier
   * est un onglet de l'espace de l'usager (US-569), qui s'ouvre à qui lit son identité : le rôle porte
   * donc aussi la consultation des usagers.
   */
  test('DYN-09 — un rôle personnalisé ouvre le dossier de santé et la file d’interprétation par permission', async ({ page }) => {
    const { dossierParPermission } = permissions;
    await seConnecter(page, dossierParPermission.compte as NomDeCompte);
    await accorderLesPermissions(page, dossierParPermission.compte as NomDeCompte, dossierParPermission.permissions);
    await simulerLApi(page, { ecransParPermission: ['/interpretations'] });

    await page.goto(`/usagers/${dossierParPermission.usager}/sante`);
    // L'onglet « Santé » de l'espace de l'usager (US-571) : le niveau 1 est le nom de l'usager, l'onglet titre au niveau 2.
    await expect(page.getByRole('heading', { level: 2, name: dossierParPermission.titre, exact: true })).toBeVisible();
    await expect(page.getByText('Écran non accessible')).toHaveCount(0);
    await verifierLAccessibilite(page, 'DYN-09 — dossier de santé ouvert par permission');

    await page.goto('/interpretations');
    await expect(page.getByRole('heading', { level: 1, name: dossierParPermission.titreDeLaFile })).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-09 — file d’interprétation ouverte par permission');
  });

  test('DYN-09 — sans la consultation du dossier, son adresse est refusée, avec la raison', async ({ page }) => {
    const { dossierParPermission } = permissions;
    await seConnecter(page, dossierParPermission.compte as NomDeCompte);
    // L'espace de l'usager lui est ouvert : c'est l'onglet du dossier, faute de sa permission, qui refuse.
    await accorderLesPermissions(page, dossierParPermission.compte as NomDeCompte, ['identite.profil.modifier', 'usager.usagers.consulter']);
    await simulerLApi(page);

    await page.goto(`/usagers/${dossierParPermission.usager}/sante`);
    await expect(page).toHaveURL(/\/accueil$/);
    await expect(page.getByText('Écran non accessible').first()).toBeVisible();
    await verifierLAccessibilite(page, 'DYN-09 — dossier refusé faute de permission');
  });

  /*
   * FONC-T01 — les actes de soin suivent leur permission, comme au serveur (AccesAuDossier) : un rôle
   * personnalisé qui porte l'écriture au dossier et la participation aux appels se les voit offrir;
   * qui ne tient que la lecture voit la note de lecture seule, sans rédaction ni appel. La portée
   * d'équipe, elle, se décide au serveur (PermissionsDynamiquesSurPostgresTest.porteeDesActesDeSoin).
   */
  test('FONC-T01 — un rôle personnalisé qui porte les actes de soin écrit et appelle depuis le dossier', async ({ page }) => {
    const { actesDeSoin } = permissions;
    await seConnecter(page, actesDeSoin.compte as NomDeCompte);
    await accorderLesPermissions(page, actesDeSoin.compte as NomDeCompte, [...actesDeSoin.lecture, ...actesDeSoin.actes]);
    await simulerLApi(page);

    await page.goto(`/usagers/${actesDeSoin.usager}/notes-et-formulaires`);
    await expect(page.getByRole('button', { name: actesDeSoin.envoyer })).toBeVisible();
    await expect(page.getByLabel(actesDeSoin.natureDAppel)).toBeVisible();
    await expect(page.getByText(actesDeSoin.lectureSeule)).toHaveCount(0);
    await verifierLAccessibilite(page, 'FONC-T01 — actes de soin offerts par permission');
  });

  test('FONC-T01 — sans la permission de l’acte, le dossier se lit sans rédaction, appel ni demande de lecture', async ({ page }) => {
    const { actesDeSoin } = permissions;
    await seConnecter(page, actesDeSoin.compte as NomDeCompte);
    await accorderLesPermissions(page, actesDeSoin.compte as NomDeCompte, actesDeSoin.lecture);
    await simulerLApi(page);

    await page.goto(`/usagers/${actesDeSoin.usager}/notes-et-formulaires`);
    await expect(page.getByText(actesDeSoin.lectureSeule)).toBeVisible();
    await expect(page.getByRole('button', { name: actesDeSoin.envoyer })).toHaveCount(0);
    await expect(page.getByLabel(actesDeSoin.natureDAppel)).toHaveCount(0);
    await verifierLAccessibilite(page, 'FONC-T01 — dossier en lecture seule faute de permission');

    await page.goto(`/usagers/${actesDeSoin.usager}/sante`);
    await expect(page.getByRole('heading', { level: 2, name: permissions.dossierParPermission.titre, exact: true })).toBeVisible();
    await expect(page.getByRole('button', { name: actesDeSoin.demander })).toHaveCount(0);
  });
});

/**
 * Session d'un rôle personnalisé : les permissions que le serveur résout et rend avec la session.
 * Le double d'API relit la session de la page; l'écrire ici suffit à ce qu'il la rende.
 */
async function accorderLesPermissions(page: Page, nom: NomDeCompte, accordees: readonly string[]): Promise<void> {
  await page.addInitScript(
    ([cle, charge]) => {
      window.sessionStorage.setItem(cle as string, charge as string);
    },
    ['telesoin.session', JSON.stringify({ ...compte(nom), permissions: accordees })] as const,
  );
}
