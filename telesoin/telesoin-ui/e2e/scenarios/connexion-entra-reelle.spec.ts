import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';

/**
 * Essai contre un VRAI locataire Entra ID (ADR-0158) — facultatif, ignoré sauf si les cinq variables sont définies :
 *
 *   TELESOIN_ESSAI_ENTRA_TENANT        identifiant du locataire (GUID, « tid »)
 *   TELESOIN_ESSAI_ENTRA_CLIENT        identifiant d'application (client) de l'inscription
 *   TELESOIN_ESSAI_ENTRA_SECRET        secret client — aussi dans l'environnement de l'API, que la configuration désigne
 *                                      par « env:TELESOIN_ESSAI_ENTRA_SECRET »
 *   TELESOIN_ESSAI_ENTRA_UTILISATEUR   UPN d'un compte d'essai du locataire, sans MFA interactive
 *   TELESOIN_ESSAI_ENTRA_MOT_DE_PASSE  son mot de passe
 *
 * Aucune valeur n'est versionnée. Création d'un locataire de développement et inscription de l'application :
 * docs/XX977349-261102/analyse/02_architecture/16_federation_oidc_entra_id.md, § 9. Pile : l'API sur le poste
 * (profil dev, TELESOIN_FEDERATION_RETOUR=http://localhost:4310/api/session/federation/retour), cette suite sur 4310.
 *
 * Ce qu'il éprouve et que Keycloak ne peut pas prouver : la découverte, l'émetteur v2.0 et les clefs de Microsoft, la
 * forme réelle du jeton (sub par application, oid, tid), le refus d'un jeton d'un autre locataire par l'émetteur.
 */
const VARIABLES = ['TENANT', 'CLIENT', 'SECRET', 'UTILISATEUR', 'MOT_DE_PASSE'].map(
  (nom) => `TELESOIN_ESSAI_ENTRA_${nom}`,
);
const MANQUANTES = VARIABLES.filter((nom) => !process.env[nom]);
const API = (process.env['E2E_API'] ?? 'http://localhost:8080').replace(/\/+$/, '');
const ETABLISSEMENT = process.env['TELESOIN_ESSAI_ENTRA_ETABLISSEMENT'] ?? 'SQ-CN';
const LIBELLE = 'Entra ID — essai réel';

test.describe('Connexion institutionnelle contre un vrai locataire Entra ID', () => {
  test.skip(MANQUANTES.length > 0, `Variables absentes : ${MANQUANTES.join(', ')} (essai facultatif).`);

  const entete = (role: string) => ({
    'X-Telesoin-Utilisateur': role === 'ROLE_TS_SUPER_ADMIN' ? 'exploitation' : 'admin.capitale',
    'X-Telesoin-Etablissement': ETABLISSEMENT,
    'X-Telesoin-Roles': role,
  });

  test.beforeAll(async ({ playwright }) => {
    const requete = await playwright.request.newContext();
    const tenant = process.env['TELESOIN_ESSAI_ENTRA_TENANT']!;
    const declaration = await requete.put(`${API}/api/exploitation/etablissements/${ETABLISSEMENT}/federation`, {
      headers: entete('ROLE_TS_SUPER_ADMIN'),
      data: {
        libelle: LIBELLE,
        emetteur: `https://login.microsoftonline.com/${tenant}/v2.0`,
        identifiantClient: process.env['TELESOIN_ESSAI_ENTRA_CLIENT'],
        referenceDuSecret: 'env:TELESOIN_ESSAI_ENTRA_SECRET',
        revendicationDIdentifiant: 'preferred_username',
        portees: [],
        mfaExigeeDuFournisseur: false,
        active: true,
      },
    });
    expect(declaration.status(), await declaration.text()).toBe(200);
    // Le compte Télésoin que l'administration de l'établissement ouvrirait : l'UPN en est l'identifiant de connexion.
    const creation = await requete.post(`${API}/api/administration/comptes`, {
      headers: entete('ROLE_TS_ADMINISTRATION'),
      data: {
        identifiant: process.env['TELESOIN_ESSAI_ENTRA_UTILISATEUR']!.toLowerCase(),
        nomAffichage: 'Compte d’essai Entra ID',
        roles: ['ROLE_TS_INTERVENANT'],
        motDePasseInitial: `Essai-${Date.now()}-Entra!`,
      },
    });
    expect([201, 409]).toContain(creation.status());
    await requete.dispose();
  });

  test.afterAll(async ({ playwright }) => {
    const requete = await playwright.request.newContext();
    const vue = await requete.get(`${API}/api/exploitation/etablissements/${ETABLISSEMENT}/federation`, {
      headers: entete('ROLE_TS_SUPER_ADMIN'),
    });
    const actuelle = await vue.json();
    await requete.put(`${API}/api/exploitation/etablissements/${ETABLISSEMENT}/federation`, {
      headers: entete('ROLE_TS_SUPER_ADMIN'),
      data: { ...actuelle, active: false },
    });
    await requete.dispose();
  });

  test('connexion par la page de Microsoft, retour connecté sous le compte Télésoin', async ({ page }) => {
    await page.goto('/connexion');
    await page.getByRole('button', { name: `Se connecter avec ${LIBELLE}` }).click();
    await page.waitForURL(/login\.microsoftonline\.com/);
    await page.locator('input[name="loginfmt"]').fill(process.env['TELESOIN_ESSAI_ENTRA_UTILISATEUR']!);
    await page.locator('#idSIButton9').click();
    await page.locator('input[name="passwd"]').fill(process.env['TELESOIN_ESSAI_ENTRA_MOT_DE_PASSE']!);
    await page.locator('#idSIButton9').click();
    // « Rester connecté? » : non — la session Télésoin ne doit pas dépendre d'un témoin persistant de Microsoft.
    const resterConnecte = page.locator('#idBtn_Back');
    if (await resterConnecte.isVisible({ timeout: 10_000 }).catch(() => false)) {
      await resterConnecte.click();
    }
    await expect(page).toHaveURL(/localhost:\d+\/(accueil|tableau-bord|connexion\?federation=)/, { timeout: 60_000 });
    await expect(page).toHaveURL(/\/(accueil|tableau-bord)/);

    const vue = await (await page.request.get('/api/session')).json();
    expect(vue.identifiant).toBe(process.env['TELESOIN_ESSAI_ENTRA_UTILISATEUR']!.toLowerCase());
    expect(vue.roles).toEqual(['ROLE_TS_INTERVENANT']);
    expect(vue.etablissementFederation).toBe(ETABLISSEMENT);
    await verifierLAccessibilite(page, 'accueil après connexion Entra ID réelle');
  });
});
