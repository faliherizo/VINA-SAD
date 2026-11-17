import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Aide automatisée dans l'espace de l'usager — section 10.6 de l'avis.
 *
 * <p>Ce qui est éprouvé ici n'est pas la qualité des réponses — elle dépend du modèle — mais le
 * <strong>tri</strong> tel qu'il se voit à l'écran : une question d'organisation reçoit une réponse
 * qui cite sa source, une question de santé reçoit une orientation vers l'équipe avec son message
 * déjà rédigé. C'est cette seconde branche qui compte : faire retaper sa question à quelqu'un est
 * le moment précis où il renonce.
 */
test.describe('Aide automatisée', () => {
  const USAGER = '11111111-1111-4111-8111-111111111111';

  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto(`/mon-espace/${USAGER}`);
    await expect(page.getByRole('heading', { name: 'Une question ?' })).toBeVisible();
  });

  test('une question d’organisation reçoit une réponse qui cite sa source', async ({ page }) => {
    // Citer sa source est ce qui distingue une réponse tirée du dossier d'une réponse tirée
    // d'ailleurs — c'est-à-dire de ce qu'un modèle a lu sur d'autres personnes.
    await page.getByLabel('Votre question').fill('Quand est ma prochaine mesure ?');
    await page.getByRole('button', { name: 'Poser ma question' }).click();

    await expect(page.getByText('Votre prochaine mesure de saturation')).toBeVisible();
    await expect(page.getByText("D'après vos mesures attendues.")).toBeVisible();
    await expect(page.getByRole('button', { name: 'Transmettre à mon équipe' })).toBeHidden();
  });

  test('une question de santé est orientée vers l’équipe, message déjà rédigé', async ({ page }) => {
    const posee = 'Je suis essoufflée depuis hier soir';
    await page.getByLabel('Votre question').fill(posee);
    await page.getByRole('button', { name: 'Poser ma question' }).click();

    await expect(page.getByText("demande l'avis de votre équipe")).toBeVisible();
    await expect(page.getByText('la question porte sur votre état de santé')).toBeVisible();

    // Le message proposé reprend la question telle qu'elle a été posée : la personne n'a rien à
    // réécrire, et c'est exactement ce qui décide qu'elle envoie ou renonce.
    await expect(page.getByText(posee).last()).toBeVisible();

    await page.getByRole('button', { name: 'Transmettre à mon équipe' }).click();
    await expect(page.getByText('Votre message est parti')).toBeVisible();
  });

  test('la provenance de la réponse est dite à côté du texte', async ({ page }) => {
    // Non dans une mention légale que personne ne lit : la personne doit savoir, en la lisant, que
    // la réponse vient d'une aide automatisée.
    await page.getByLabel('Votre question').fill('Quand est ma prochaine mesure ?');
    await page.getByRole('button', { name: 'Poser ma question' }).click();

    await expect(page.getByText('Assistant local VINA TÉLÉSOIN v1')).toBeVisible();
  });

  test('un refus n’est pas annoncé comme une panne, et dit quoi faire', async ({ page }) => {
    /*
     * Le serveur oppose un 403 tant que l'aide automatisée n'a pas été consentie sur ce dossier.
     * L'écran annonçait « ne répond pas en ce moment » — une panne, c'est-à-dire quelque chose à
     * attendre. La personne aurait réessayé sans fin, alors que la décision lui appartient et se
     * prend un peu plus haut dans la même page.
     */
    await page.route(`**/api/assistant/usagers/${USAGER}/questions`, async (route) => {
      await route.fulfill({ status: 403, body: '' });
    });

    await page.getByLabel('Votre question').fill('Quand est ma prochaine mesure ?');
    await page.getByRole('button', { name: 'Poser ma question' }).click();

    const avis = page.getByRole('alert');
    await expect(avis).toContainText("n'est pas autorisée sur votre dossier");
    await expect(avis).toContainText('Mon choix sur l’aide automatisée');
    await expect(avis).not.toContainText('ne répond pas');
  });

  test('la réponse s’efface, pour que la suivante ne la lise pas', async ({ page }) => {
    // En milieu de vie, la tablette passe d'une chambre à l'autre : ce qui reste à l'écran se lit.
    await page.getByLabel('Votre question').fill('Quand est ma prochaine mesure ?');
    await page.getByRole('button', { name: 'Poser ma question' }).click();
    await expect(page.getByText('Votre prochaine mesure de saturation')).toBeVisible();

    await page.getByRole('button', { name: 'Effacer cette réponse' }).click();

    await expect(page.getByText('Votre prochaine mesure de saturation')).toHaveCount(0);
  });

  test('respecte l’accessibilité SGQRI 008 3.0 / WCAG 2.2 AA, réponse affichée comprise', async ({
    page,
  }) => {
    await verifierLAccessibilite(page, 'Espace usager — assistant replié');

    await page.getByLabel('Votre question').fill('Je suis essoufflée');
    await page.getByRole('button', { name: 'Poser ma question' }).click();
    await expect(page.getByText("demande l'avis de votre équipe")).toBeVisible();

    await verifierLAccessibilite(page, 'Espace usager — assistant avec orientation');
  });
});
