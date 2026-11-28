import { APIRequestContext, expect, Page, test } from '@playwright/test';

import donnees from '../donnees/connexion-federee-keycloak.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Connexion institutionnelle de bout en bout, contre un vrai fournisseur OpenID Connect (ADR-0025, ADR-0158) :
 * Keycloak du bac à sable, deux royaumes à la forme d'Entra ID v2.0, un par établissement. Cas :
 * `connexion-federee-keycloak.cas.md`.
 *
 * <p>Ignoré par défaut : il exige le fournisseur (`docker compose up -d entra-simule`) et l'API sur le poste, démarrée
 * avec l'adresse de retour et les deux secrets du bac à sable. `E2E_FEDERATION_KEYCLOAK=1` l'active.
 */
const ACTIF = process.env['E2E_FEDERATION_KEYCLOAK'] === '1';
const API = (process.env['E2E_API'] ?? 'http://localhost:8080').replace(/\/+$/, '');
const LARGEURS = [390, 768, 1280, 1680] as const;

test.describe('Connexion institutionnelle contre Keycloak « à la forme d’Entra ID »', () => {
  test.skip(!ACTIF, 'E2E_FEDERATION_KEYCLOAK=1 et la pile du bac à sable sont requis (voir le cas .md).');
  test.describe.configure({ mode: 'serial' });

  /** FK-01 et FK-08 : l'exploitation déclare (ou retire) le fournisseur de chaque établissement. */
  async function declarer(requete: APIRequestContext, active: boolean): Promise<void> {
    for (const etablissement of donnees.etablissements) {
      const reponse = await requete.put(`${API}/api/exploitation/etablissements/${etablissement.code}/federation`, {
        headers: {
          'X-Telesoin-Utilisateur': 'exploitation',
          'X-Telesoin-Etablissement': etablissement.code,
          'X-Telesoin-Roles': 'ROLE_TS_SUPER_ADMIN',
        },
        data: {
          libelle: etablissement.libelle,
          emetteur: `${donnees.fournisseur}/realms/${etablissement.royaume}`,
          identifiantClient: 'telesoin',
          referenceDuSecret: etablissement.referenceDuSecret,
          revendicationDIdentifiant: 'preferred_username',
          portees: [],
          mfaExigeeDuFournisseur: false,
          active,
        },
      });
      expect(reponse.status(), await reponse.text()).toBe(200);
    }
  }

  test.beforeAll(async ({ playwright }) => {
    const requete = await playwright.request.newContext();
    await declarer(requete, true);
    await requete.dispose();
  });

  test.afterAll(async ({ playwright }) => {
    const requete = await playwright.request.newContext();
    await declarer(requete, false);
    await requete.dispose();
  });

  /** Ce que fait la personne : le bouton de son établissement, puis la page de son fournisseur. */
  async function parLeFournisseur(page: Page, libelle: string, utilisateur: string): Promise<void> {
    await page.goto('/connexion');
    await page.getByRole('button', { name: `Se connecter avec ${libelle}` }).click();
    // Une navigation de page entière : la barre d'adresse montre le fournisseur.
    await page.waitForURL((adresse) => adresse.origin === donnees.fournisseur);
    await page.locator('#username').fill(utilisateur);
    await page.locator('#password').fill(donnees.motDePasse);
    await page.locator('#kc-login').click();
  }

  test('FK-02 — l’écran de connexion offre un bouton par établissement, conforme à chaque largeur', async ({ page }) => {
    for (const largeur of LARGEURS) {
      await page.setViewportSize({ width: largeur, height: 900 });
      await page.goto('/connexion');
      for (const etablissement of donnees.etablissements) {
        await expect(page.getByRole('button', { name: `Se connecter avec ${etablissement.libelle}` })).toBeVisible();
      }
      const ecran = `connexion institutionnelle (${largeur} px)`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierLesCibles(page, ecran);
      await verifierLAccessibilite(page, ecran);
    }
  });

  test('FK-03 à FK-05 — connecté avec son nom et les rôles de son compte Télésoin, puis déconnecté', async ({ page }) => {
    const { rattache } = donnees;
    const libelle = donnees.etablissements.find((e) => e.code === rattache.etablissement)!.libelle;
    await parLeFournisseur(page, libelle, rattache.utilisateur);
    await expect(page).toHaveURL(/\/(accueil|tableau-bord)/);

    const session = await page.request.get('/api/session');
    expect(session.status()).toBe(200);
    const vue = await session.json();
    expect(vue.identifiant).toBe(rattache.utilisateur);
    expect(vue.nomAffichage).toBe(rattache.nomAffiche);
    expect(vue.etablissement).toBe(rattache.etablissement);
    expect(vue.etablissementFederation).toBe(rattache.etablissement);
    // Le jeton porte le rôle d'application « Telesoin.Administration » : il n'accorde rien (ADR-0158).
    expect(vue.roles).toEqual(['ROLE_TS_INTERVENANT']);
    await verifierLAccessibilite(page, 'accueil après connexion institutionnelle');

    await page.goto('/mon-compte');
    await expect(page.getByText(rattache.nomAffiche).first()).toBeVisible();
    await verifierLAccessibilite(page, 'mon compte après connexion institutionnelle');

    await page.getByRole('button', { name: 'Se déconnecter' }).click();
    await expect(page).toHaveURL(/\/connexion/);
    expect((await page.request.get('/api/session')).status()).toBe(401);
    await verifierLAccessibilite(page, 'connexion après déconnexion');
  });

  test('FK-06 — une personne de l’annuaire sans compte Télésoin est refusée, et aucun compte n’est créé', async ({
    page,
  }) => {
    const { nonRattache } = donnees;
    const libelle = donnees.etablissements.find((e) => e.code === nonRattache.etablissement)!.libelle;
    await parLeFournisseur(page, libelle, nonRattache.utilisateur);
    await expect(page).toHaveURL(/\/connexion\?federation=refus/);
    const avis = page.getByRole('alert');
    await expect(avis).toContainText('n’a pas abouti');
    await expect(avis).toContainText('Réessayez');
    expect((await page.request.get('/api/session')).status()).toBe(401);
    await verifierLAccessibilite(page, 'connexion institutionnelle refusée');
  });

  test('FK-07 — le même UPN dans le locataire d’un autre établissement n’ouvre pas le compte', async ({ page }) => {
    const { autreLocataire } = donnees;
    const libelle = donnees.etablissements.find((e) => e.code === autreLocataire.etablissement)!.libelle;
    await parLeFournisseur(page, libelle, autreLocataire.utilisateur);
    await expect(page).toHaveURL(/\/connexion\?federation=refus/);
    expect((await page.request.get('/api/session')).status()).toBe(401);
  });
});
