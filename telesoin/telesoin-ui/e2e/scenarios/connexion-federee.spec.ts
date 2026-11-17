import { expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';

/**
 * Connexion par le fournisseur d'identité de l'établissement.
 *
 * <p><strong>Ce que ces scénarios n'établissent pas.</strong> Que la fédération fonctionne : le
 * fournisseur est simulé, et ni la découverte, ni la validation de signature, ni la propagation de
 * déconnexion ne sont en jeu. Cette réserve est écrite dans le code de l'adaptateur, et elle tient
 * tant qu'un fournisseur réel n'a pas été branché.
 *
 * <p><strong>Ce qu'ils établissent.</strong> Ce qu'une personne voit : rien du tout quand
 * l'établissement n'a rien configuré, un bouton qui nomme le fournisseur quand il l'a fait, et un
 * message clair quand le retour n'aboutit pas — plutôt qu'un formulaire vide devant lequel on
 * conclut à une panne.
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
      federation: { disponible: true, libelle: 'Annuaire du CIUSSS' },
    });
    await page.goto('/connexion');

    const bouton = page.getByRole('button', { name: 'Se connecter avec Annuaire du CIUSSS' });
    await expect(bouton).toBeVisible();
    // Le mot de passe reste offert : la fédération s'ajoute, elle ne remplace pas — un compte
    // d'administration locale doit pouvoir entrer même quand l'annuaire est en panne.
    await expect(page.getByLabel('Mot de passe')).toBeVisible();
  });

  test('un retour refusé dit quoi faire, au lieu de laisser un formulaire muet', async ({
    page,
  }) => {
    await simulerLApi(page, {
      federation: { disponible: true, libelle: 'Annuaire du CIUSSS' },
    });
    await page.goto('/connexion?federation=refus');

    const avis = page.getByRole('alert');
    await expect(avis).toBeVisible();
    await expect(avis).toContainText('n’a pas abouti');
    // Le message renvoie vers l'autre voie : sans cela, la personne réessaie le même chemin.
    await expect(avis).toContainText('mot de passe');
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
      federation: { disponible: true, libelle: 'Annuaire du CIUSSS' },
    });
    await page.goto('/connexion?federation=second-facteur');

    await expect(page.getByLabel('Code à six chiffres')).toBeVisible();
    await expect(page.getByLabel('Mot de passe')).toHaveCount(0);
  });

  test('le bouton conduit chez le fournisseur, en quittant l’application', async ({ page }) => {
    await simulerLApi(page, {
      federation: { disponible: true, libelle: 'Annuaire du CIUSSS' },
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
});
