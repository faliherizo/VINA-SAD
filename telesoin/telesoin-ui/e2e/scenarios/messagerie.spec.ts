import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Messagerie et appels, dans leur propre écran.
 *
 * <p>Les échanges vivaient dans le dossier de télésuivi : on ne découvrait un fil qu'en ouvrant le
 * dossier de la personne concernée. Une intervenante qui n'ouvrait pas ce dossier ce jour-là ne
 * voyait rien, et l'usager concluait qu'on ne lui répondait pas — puis cessait d'écrire.
 *
 * <p>Ce que ces scénarios protègent : l'indicateur suit la personne <strong>sur tous les
 * écrans</strong>, il annonce son compte aux technologies d'assistance, et il mène au fil en un
 * clic.
 */

/*
 * Les fils se désignent dans « ts-messagerie » : depuis la refonte (US-568), le fil d'Ariane de la coquille porte
 * aussi la classe « fil ».
 */
test.describe('Messagerie', () => {
  test('l’indicateur suit la personne sur n’importe quel écran', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    // Depuis US-580, l'indicateur est l'entrée « Messages » de la barre, qui réunit les non-lus de la messagerie
    // et des échanges (aucun échange non lu ici).
    const indicateur = page.getByRole('link', { name: 'Messages : 2 non lus.' });
    await expect(indicateur).toBeVisible();
    // Le compte est écrit, non seulement coloré : une pastille muette ne dit pas combien.
    await expect(indicateur).toContainText('2');

    // Depuis un autre écran, le même indicateur : il ne dépend pas du dossier ouvert.
    await page.goto('/taches');
    await expect(page.getByRole('link', { name: 'Messages : 2 non lus.' })).toBeVisible();
  });

  test('l’indicateur conduit au fil, et le fil s’ouvre', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    // L'entrée mène à la vue où les non-lus attendent : ici, la messagerie avec les usagers.
    await page.getByRole('link', { name: /^Messages :/ }).click();
    await expect(page).toHaveURL(/\/messagerie$/);
    await expect(page.getByRole('heading', { name: 'Messagerie et appels' })).toBeVisible();

    const fils = page.locator('ts-messagerie .fil');
    await expect(fils.first()).toContainText('Louise Tremblay');
    await expect(fils.first()).toContainText('Je me sens un peu plus essoufflée');
    // Le fil sans message en attente ne porte pas de pastille.
    await expect(fils.nth(1)).toContainText('Sophie Boucher');
    // Le dernier auteur se lit par son nom, jamais par son identifiant de connexion.
    await expect(fils.nth(1)).toContainText('Julie Tremblay, infirmière');
    await expect(fils.nth(1)).not.toContainText('inf.tremblay');

    await fils.first().click();
    await expect(fils.first()).toHaveAttribute('aria-current', 'true');
    await expect(page.locator('ts-echanges')).toBeVisible();
    await expect(page.locator('ts-echanges .message__auteur').first()).toHaveText('Julie Tremblay, infirmière');
  });

  test('l’usagère écrit à son équipe et peut l’appeler', async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto('/messagerie');

    await expect(page.getByRole('heading', { name: 'Messagerie et appels' })).toBeVisible();
    await page.locator('ts-messagerie .fil').first().click();

    /*
     * L'usagère compose, elle aussi.
     *
     * C'est une décision du produit, non un oubli : la personne qui se sent mal doit pouvoir
     * joindre son équipe, et lui réserver le seul rôle de destinataire la laisserait attendre
     * qu'on la rappelle.
     */
    await expect(page.getByRole('button', { name: /Appeler/ }).first()).toBeVisible();
    await expect(page.getByRole('textbox', { name: /message/i }).first()).toBeVisible();
  });

  test('le pilote clinique lit les fils sans y écrire', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/messagerie');

    await page.locator('ts-messagerie .fil').first().click();
    // Régler des protocoles n'est pas soigner : le pilotage lit la correspondance pour mesurer la
    // charge de son service, il n'a rien à écrire à l'usager.
    await expect(page.getByRole('button', { name: /Appeler/ })).toHaveCount(0);
  });

  test('le magasinier n’a pas de messagerie du tout', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    // Ni indicateur, ni entrée de menu : une messagerie vide poserait la question de savoir
    // pourquoi elle l'est.
    await expect(page.getByRole('link', { name: /Messagerie/ })).toHaveCount(0);
  });

  test('respecte l’accessibilité, fil ouvert', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/messagerie');
    await verifierLAccessibilite(page);

    await page.locator('ts-messagerie .fil').first().click();
    await verifierLAccessibilite(page);
  });
});
