import { Page, Request, expect, test } from '@playwright/test';

import donnees from '../donnees/identite-numerique.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter, seDeconnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * US-649 (ADR-0264; devis 18.1, 18.2, 18.4, 18.12) — l'identité numérique gouvernementale en option, sur l'API simulée :
 * la configuration par l'exploitation, le bouton des usagers et des proches à la connexion, le choix de la voie à
 * l'activation et les issues du retour. Cas : `identite-numerique.cas.md`; données : `e2e/donnees/identite-numerique.json`.
 *
 * <p>La liaison `iss` + `sub` et les refus sont décidés côté serveur et éprouvés contre un vrai Keycloak simulé
 * (`IdentiteNumeriqueSurKeycloakTest`); ces scénarios établissent ce que voient l'exploitant et la personne invitée.
 */
const LARGEURS = [360, 390, 768, 1280, 1680] as const;
const CIBLE_DU_PERSONNEL = 24;
const CIBLE_DU_PUBLIC = 44;
const f = donnees.francais;

/** Les messages de la coquille sont éprouvés par leurs propres scénarios : on les ferme avant de mesurer. */
async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: 'Fermer le message' });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

/** axe-core, puis aucun débordement ni recouvrement et des cibles assez grandes, à chaque largeur de référence. */
async function verifierLEtat(page: Page, ecran: string, cible: number): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const largeur of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: 900 });
    await verifierAucunDebordement(page, `${ecran} — ${largeur} px`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${largeur} px`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${largeur} px`);
    await verifierLesCibles(page, `${ecran} — ${largeur} px`, cible);
  }
  await page.setViewportSize({ width: 1280, height: 900 });
}

/** Le départ vers le fournisseur quitte l'application : on l'attend comme une navigation, sans aller plus loin. */
async function attendreLeDepart(page: Page, geste: () => Promise<void>): Promise<void> {
  await page.route('https://identite.exemple.invalid/**', (route) =>
    route.fulfill({ contentType: 'text/html', body: '<!doctype html><title>Fournisseur simulé</title>' }));
  const depart = page.waitForRequest((requete) => requete.url() === donnees.departDuFournisseur);
  await geste();
  await depart;
}

test.describe('Identité numérique des usagers et des proches (US-649)', () => {
  test('IN-01 — l’exploitation déclare et offre l’identité numérique de l’établissement', async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    const envois: Request[] = [];
    page.on('request', (requete) => {
      if (requete.method() === 'PUT' && requete.url().endsWith('/federation-citoyenne')) envois.push(requete);
    });
    await page.goto('/exploitation');
    await page.getByRole('button', { name: new RegExp(`^Identités — ${donnees.etablissement}`) }).click();
    const section = page.getByRole('region', { name: f.titreAdministration });
    await expect(section).toContainText(f.nonConfiguree);
    await verifierLEtat(page, 'Identité numérique — non configurée', CIBLE_DU_PERSONNEL);

    const r = donnees.reglage;
    await section.getByLabel('Libellé du bouton d’identité numérique').fill(r.libelle);
    await section.getByLabel('Émetteur de l’identité numérique (issuer)').fill(r.emetteur);
    await section.getByLabel('Client de l’identité numérique (client_id)').fill(r.identifiantClient);
    await section.getByLabel('Secret de l’identité numérique, par référence').fill(r.referenceDuSecret);
    await section.getByLabel('Niveaux de garantie (acr), du plus faible au plus élevé').fill(r.niveauxDeGarantie);
    await section.getByLabel('Niveau minimal').fill(r.garantieMinimale);
    await section.getByLabel('Offrir l’identité numérique aux usagers et aux proches').check();
    await section.getByRole('button', { name: 'Enregistrer l’identité numérique' }).click();

    await expect(section).toContainText(f.offerte);
    await expect(section).toContainText('fourni au serveur');
    expect(envois).toHaveLength(1);
    expect(envois[0]!.postDataJSON()).toMatchObject({
      referenceDuSecret: r.referenceDuSecret,
      niveauxDeGarantie: r.niveauxDeGarantie.split(' '),
      garantieMinimale: r.garantieMinimale,
      portees: [],
      active: true,
    });
    // Le fournisseur du personnel garde ses propres libellés : aucun champ n'en porte deux.
    await expect(page.locator('#panneau-identites').getByLabel('Émetteur (issuer)')).toHaveCount(1);
    await verifierLEtat(page, 'Identité numérique — offerte', CIBLE_DU_PERSONNEL);
  });

  test('IN-02 — à la connexion, un bouton pour les usagers et les proches, qui part chez le fournisseur', async ({ page }) => {
    await simulerLApi(page, { identiteNumerique: [donnees.offre] });
    await page.goto('/connexion');
    const section = page.getByRole('region', { name: f.sectionConnexion });
    const bouton = section.getByRole('button', { name: `Se connecter avec ${donnees.offre.libelle}` });
    await expect(bouton).toBeVisible();
    await expect(page.getByLabel('Mot de passe')).toBeVisible();
    await verifierLEtat(page, 'Connexion — identité numérique offerte', CIBLE_DU_PUBLIC);

    await attendreLeDepart(page, () => bouton.click());
  });

  test('IN-03 — un retour non lié, ou de garantie insuffisante, dit quoi faire', async ({ page }) => {
    await simulerLApi(page, { identiteNumerique: [donnees.offre] });
    await page.goto('/connexion?identite-numerique=non-liee');
    await expect(page.getByRole('alert')).toContainText(f.nonLiee);
    await expect(page.getByLabel('Mot de passe')).toBeVisible();
    await verifierLEtat(page, 'Connexion — identité non liée', CIBLE_DU_PUBLIC);

    await page.goto('/connexion?identite-numerique=garantie-insuffisante');
    await expect(page.getByRole('alert')).toContainText(f.garantieConnexion);
  });

  test('IN-04 — à l’activation, la voie de l’identité numérique : la preuve part, aucun mot de passe', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page, { identiteNumerique: [donnees.offre] });
    const envois: Request[] = [];
    await page.route('**/api/activation/identite-numerique', async (route) => {
      envois.push(route.request());
      await route.fulfill({ json: { adresse: donnees.departDuFournisseur } });
    });
    await page.goto(`/activation#jeton=${donnees.jeton}`);
    const voies = page.getByRole('group', { name: f.voie });
    await expect(voies).toBeVisible();
    await expect(page.getByLabel('Mot de passe choisi')).toBeVisible();
    await verifierLEtat(page, 'Activation — choix de la voie', CIBLE_DU_PUBLIC);

    await voies.getByLabel(f.voieIdentite).check();
    await expect(page.getByLabel('Mot de passe choisi')).toHaveCount(0);
    await page.getByLabel('Code de remise').fill(donnees.saisie.code);
    await page.getByLabel('Date de naissance de la personne suivie').fill(donnees.saisie.dateDeNaissance);
    await verifierLEtat(page, 'Activation — voie de l’identité numérique', CIBLE_DU_PUBLIC);

    await attendreLeDepart(page, () => page.getByRole('button', { name: f.activer }).click());
    expect(envois).toHaveLength(1);
    const corps = envois[0]!.postDataJSON() as Record<string, unknown>;
    expect(corps).toMatchObject({ jeton: donnees.jeton, dateDeNaissance: donnees.saisie.dateDeNaissance });
    expect(corps).not.toHaveProperty('motDePasse');
    expect(envois[0]!.url()).not.toContain(donnees.jeton);
  });

  test('IN-05 — les issues du retour d’activation, puis la connexion', async ({ page }) => {
    await seDeconnecter(page);
    await simulerLApi(page, { identiteNumerique: [donnees.offre] });
    await page.goto('/activation?identite-numerique=activee');
    await expect(page.getByRole('status').filter({ hasText: f.activee })).toBeVisible();
    await verifierLEtat(page, 'Activation — identité numérique liée', CIBLE_DU_PUBLIC);

    await page.goto('/activation?identite-numerique=garantie-insuffisante');
    await expect(page.getByRole('alert')).toContainText(f.garantieActivation);
    await expect(page.getByText(f.reprendre)).toBeVisible();
    await verifierLEtat(page, 'Activation — garantie insuffisante', CIBLE_DU_PUBLIC);

    await page.goto('/activation?identite-numerique=deja-liee');
    await expect(page.getByRole('alert')).toContainText(f.dejaLiee);
    await page.getByRole('button', { name: 'Aller à la connexion' }).click();
    await expect(page).toHaveURL(/\/connexion/);
  });
});
