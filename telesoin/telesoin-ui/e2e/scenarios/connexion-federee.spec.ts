import { expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';

/**
 * Connexion par le fournisseur d'identités de l'établissement (devis 18.1, 18.7, 18.14; ADR-0025).
 *
 * <p>Le protocole lui-même — découverte, PKCE, validation complète du jeton signé — est éprouvé
 * contre un fournisseur simulé réel côté serveur (FederationOidcTest,
 * ReglesDAuthentificationSurPostgresTest). Ces scénarios établissent ce qu'une personne voit :
 * rien quand l'établissement n'a rien configuré, la connexion institutionnelle en premier quand il
 * l'a fait, le motif d'une fin de session, et un message clair quand le retour n'aboutit pas.
 */
test.describe('Connexion fédérée', () => {
  test('sans fournisseur configuré, l’écran de connexion n’en montre aucune trace', async ({
    page,
  }) => {
    await simulerLApi(page);
    await page.goto('/connexion');

    await expect(page.getByLabel('Identifiant')).toBeVisible();
    // Le défaut : aucun bouton, aucun séparateur « ou ». Un bouton affiché d'office ferait passer
    // pour disponible un chemin que presque aucun établissement n'aura activé.
    await expect(page.getByRole('button', { name: /Se connecter avec/ })).toHaveCount(0);
  });

  test('le bouton nomme le fournisseur, pour qu’on sache chez qui l’on saisit son mot de passe', async ({
    page,
  }) => {
    await simulerLApi(page, {
      federation: [{ etablissement: 'SQ-CN', libelle: 'Annuaire du CIUSSS' }],
    });
    await page.goto('/connexion');

    const bouton = page.getByRole('button', { name: 'Se connecter avec Annuaire du CIUSSS' });
    await expect(bouton).toBeVisible();
    // Le mot de passe reste offert, en second : aux accès locaux autorisés (urgence, exploitation),
    // aux usagers et à leurs proches, qui ne figurent pas dans l'annuaire de l'établissement.
    await expect(page.getByLabel('Mot de passe')).toBeVisible();
    const institutionnelle = await page.getByRole('heading', { name: 'Connexion institutionnelle' }).boundingBox();
    const locale = await page.getByRole('heading', { name: 'Compte local autorisé' }).boundingBox();
    expect(institutionnelle!.y).toBeLessThan(locale!.y);
  });

  test('un retour refusé dit quoi faire, au lieu de laisser un formulaire muet', async ({
    page,
  }) => {
    await simulerLApi(page, {
      federation: [{ etablissement: 'SQ-CN', libelle: 'Annuaire du CIUSSS' }],
    });
    await page.goto('/connexion?federation=refus');

    const avis = page.getByRole('alert');
    await expect(avis).toBeVisible();
    await expect(avis).toContainText('n’a pas abouti');
    // Le message dit quoi faire : réessayer, ou s'adresser au soutien de l'établissement.
    await expect(avis).toContainText('Réessayez');
  });

  test('un retour accepté mais dû d’un second facteur va droit à la saisie du code', async ({
    page,
  }) => {
    /*
     * Le fournisseur a peut-être exigé un second facteur de son côté ; la plateforme n'en a aucune
     * preuve vérifiable et redemande le sien. L'écran ne doit pas pour autant redemander un mot de
     * passe : on vient de s'authentifier, et un formulaire de mot de passe ferait croire à un échec.
     */
    await simulerLApi(page, {
      federation: [{ etablissement: 'SQ-CN', libelle: 'Annuaire du CIUSSS' }],
    });
    await page.goto('/connexion?federation=second-facteur');

    await expect(page.getByLabel('Code à six chiffres')).toBeVisible();
    await expect(page.getByLabel('Mot de passe')).toHaveCount(0);
  });

  test('le bouton conduit chez le fournisseur, en quittant l’application', async ({ page }) => {
    await simulerLApi(page, {
      federation: [{ etablissement: 'SQ-CN', libelle: 'Annuaire du CIUSSS' }],
    });
    await page.goto('/connexion');

    // Une navigation de page entière, non un appel en arrière-plan : la barre d'adresse doit
    // montrer le fournisseur, c'est ce qui permet de reconnaître une imitation.
    const depart = page.waitForRequest((requete) =>
      requete.url().includes('fournisseur.exemple.quebec'),
    );
    await page.getByRole('button', { name: 'Se connecter avec Annuaire du CIUSSS' }).click();
    await depart;
  });

  test('l’établissement exige la connexion institutionnelle : le refus du mot de passe montre la bonne porte', async ({
    page,
  }) => {
    await simulerLApi(page, { federation: [{ etablissement: 'SQ-CN', libelle: 'Annuaire du CIUSSS' }] });
    await page.route('**/api/session', async (route) => {
      if (route.request().method() !== 'POST') {
        await route.fallback();
        return;
      }
      await route.fulfill({
        status: 401,
        json: {
          code: 'connexion-institutionnelle-exigee',
          detail: 'Votre établissement exige la connexion par son service d’identités. Utilisez le bouton de connexion institutionnelle.',
        },
      });
    });
    await page.goto('/connexion');
    await page.getByLabel('Identifiant').fill('inf.tremblay');
    await page.getByLabel('Mot de passe').fill('Telesoin2026!');
    await page.getByRole('button', { name: 'Se connecter', exact: true }).click();
    await expect(page.getByRole('alert')).toContainText('connexion institutionnelle');
  });

  test('une session fermée pour inactivité le dit à l’écran de connexion', async ({ page }) => {
    await simulerLApi(page);
    await page.goto('/connexion?motif=inactivite');
    await expect(page.getByRole('status').filter({ hasText: 'inactivité' })).toBeVisible();
  });

  test('une session institutionnelle à revalider repart d’elle-même chez le fournisseur', async ({ page }) => {
    await simulerLApi(page, { federation: [{ etablissement: 'SQ-CN', libelle: 'Annuaire du CIUSSS' }] });
    const depart = page.waitForRequest((requete) => requete.url().includes('fournisseur.exemple.quebec'));
    await page.goto('/connexion?revalidation=SQ-CN');
    await depart;
  });
});
