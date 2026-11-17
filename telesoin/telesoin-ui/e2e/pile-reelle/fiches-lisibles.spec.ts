import { expect, test } from '@playwright/test';

import { BASE, seConnecter } from './connexion-reelle';

/**
 * Une fiche remise doit pouvoir être <strong>lue</strong>.
 *
 * <p>Elle ne le pouvait pas. La liste des fiches remises portait un titre, un résumé et un bouton
 * « J'ai lu » — mais jamais le texte, et aucune route ne le rendait à l'usager : la bibliothèque
 * est réservée à ceux qui publient. La plateforme distribuait donc de l'enseignement que personne
 * ne pouvait ouvrir, et demandait d'en accuser réception.
 *
 * <p>Le défaut ne se voyait pas à l'œil : l'écran paraissait complet, et l'accusé de lecture
 * fonctionnait. Il ne se voit qu'en essayant de lire.
 *
 * <p>Sur la pile réelle, parce que c'est le serveur qui omettait le champ : une interface simulée
 * rendrait ce que la fixture contient, et validerait un écran que le vrai serveur ne peut pas
 * alimenter.
 */

const USAGERE = '11111111-1111-4111-8111-111111111111';

test.beforeEach(async ({ page }) => {
  await seConnecter(page, 'usagere');
});

test("l'usagère ouvre une fiche remise et en lit le texte", async ({ page }) => {
  await page.goto(`${BASE}/mon-espace/${USAGERE}`);

  // Ciblé par la classe, non par le rôle « listitem » : la liste porte « list-style: none », ce
  // qui suffit à Chromium pour lui retirer sa sémantique de liste — le rôle désignait alors un
  // autre élément de la page, et l'essai passait sans rien vérifier.
  // « .first() » : une même fiche peut être remise deux fois — une intervenante qui la redonne
  // crée une seconde remise, et c'est voulu. L'essai porte sur une remise, pas sur leur nombre.
  const fiche = page.locator('li.fiche').filter({ hasText: 'Bien mesurer sa saturation' }).first();
  await expect(fiche).toBeVisible();

  // Par la classe et non par le libellé : celui-ci devient « Replier » une fois la fiche ouverte,
  // et un repère qui change au moment où l'on veut l'observer ne repère plus rien.
  const bascule = fiche.locator('button.fiche__bascule');
  await expect(bascule).toHaveAccessibleName(/Lire la fiche/);
  await expect(bascule).toHaveAttribute('aria-expanded', 'false');
  await bascule.click();

  // Le texte lui-même, non son résumé : c'est la consigne que l'usagère vient chercher.
  await expect(fiche).toContainText("Posez l'oxymètre sur l'index ou le majeur");
  await expect(bascule).toHaveAttribute('aria-expanded', 'true');

  await bascule.click();
  await expect(fiche).not.toContainText("Posez l'oxymètre sur l'index ou le majeur");
});

test("le texte rendu est celui de la version remise, et l'accusé de lecture reste possible", async ({
  page,
}) => {
  /*
   * La réponse est attendue explicitement, non collectée par un écouteur.
   *
   * L'écouteur précédent était asynchrone — il appelait « response.json() » avant d'empiler — de
   * sorte que son ajout pouvait survenir après l'assertion qui lisait la pile. Seul l'essai en
   * souffrait, et seulement sous charge : lancé seul il passait, lancé avec la suite complète il
   * échouait une fois sur deux, ce qui se lit comme une instabilité du produit alors que c'était
   * la course de l'essai contre lui-même.
   */
  const remisesAttendues = page.waitForResponse(
    (reponse) =>
      reponse.url().includes(`/api/education/usagers/${USAGERE}/remises`) && reponse.ok(),
    { timeout: 20_000 },
  );

  await page.goto(`${BASE}/mon-espace/${USAGERE}`);
  const remises = (await (await remisesAttendues).json()) as Array<Record<string, unknown>>;

  const fiche = page.locator('li.fiche').filter({ hasText: 'Bien mesurer sa saturation' }).first();
  await expect(fiche).toBeVisible();

  // Le contrat côté serveur : chaque remise porte son texte et son numéro de version. Sans ce
  // numéro, une fiche corrigée changerait rétroactivement ce que l'usagère a déclaré avoir lu.
  expect(remises.length).toBeGreaterThan(0);
  for (const remise of remises) {
    expect(remise['contenu']).toBeTruthy();
    expect(remise['numeroVersion']).toBeGreaterThan(0);
  }

  // Lue ou non lue, jamais ni l'un ni l'autre : l'accusé de lecture est proposé tant qu'il manque,
  // et daté une fois donné. L'essai n'exige pas un état précis du jeu de démonstration — une
  // fiche marquée lue par un essai antérieur le faisait échouer sans qu'aucun défaut n'existe.
  const boutonDeLecture = fiche.getByRole('button', { name: /J'ai lu/ });
  if ((await boutonDeLecture.count()) > 0) {
    await expect(boutonDeLecture).toBeVisible();
  } else {
    await expect(fiche).toContainText(/lue le/);
  }
});
