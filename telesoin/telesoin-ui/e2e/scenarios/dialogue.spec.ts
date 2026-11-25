import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Ce qu'un dialogue modal doit faire, et que les panneaux dépliants ne faisaient pas.
 *
 * <p>Quatre comportements manquaient aux formulaires qui se dépliaient dans la page : le focus
 * n'était pas enfermé, {@code Échap} ne refermait rien, le reste de la page restait accessible à la
 * tabulation, et le focus ne revenait pas au bouton d'origine. <strong>Aucun outil ne le
 * signalait</strong> — un vérificateur d'accessibilité constate ce qui est présent, jamais ce qui
 * aurait dû l'être. Ces scénarios sont le seul endroit où l'absence se voit.
 *
 * <p>Éprouvés sur le tableau de bord parce que c'est l'écran où le geste est le plus fréquent : une
 * intervenante y ferme des alertes toute la journée, et c'est là qu'un focus perdu coûte le plus.
 */
test.describe('Dialogue modal', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');
  });

  test('s’ouvre sur le formulaire et non sur la page', async ({ page }) => {
    await page.getByRole('button', { name: 'Escalader…' }).first().click();

    const boite = page.getByRole('dialog');
    await expect(boite).toBeVisible();
    // Le dialogue porte son titre : sans nom accessible, un lecteur d'écran annonce « dialogue »
    // et rien d'autre, ce qui ne dit pas dans quoi l'on vient d'entrer.
    await expect(boite).toHaveAccessibleName("Escalader l'alerte");
  });

  test('rappelle de quelle alerte il s’agit', async ({ page }) => {
    /*
     * Le panneau déplié tenait ce contexte de sa position — il était dans la ligne. Une boîte
     * centrée le perd : sans rappel, l'intervenante documente une disposition sans plus voir sur
     * qui elle porte, et une liste de trente alertes ne pardonne pas cette confusion.
     */
    await page.getByRole('button', { name: 'Fermer…' }).first().click();

    await expect(page.getByRole('dialog').locator('.dialogue__contexte')).not.toBeEmpty();
  });

  test('ferme l’alerte sur un motif du référentiel, transmis par son identifiant (FONC-T03)', async ({ page }) => {
    /*
     * Les motifs viennent du référentiel « motif-de-fermeture-d-alerte » de l'établissement : le
     * serveur reçoit l'identifiant de la valeur, jamais un code que l'administration peut changer.
     */
    const corps: unknown[] = [];
    await page.route('**/api/alertes/*/fermeture', async (route) => {
      corps.push(route.request().postDataJSON());
      await route.fulfill({ status: 204 });
    });
    await page.getByRole('button', { name: 'Fermer…' }).first().click();
    const boite = page.getByRole('dialog');

    await boite.getByLabel('Disposition à documenter').selectOption({ label: 'Faux positif documenté' });
    await verifierLAccessibilite(page, 'Tableau de bord — motif de fermeture choisi');
    await boite.getByRole('button', { name: "Fermer l'alerte", exact: true }).click();

    await expect.poll(() => corps).toEqual([
      expect.objectContaining({ disposition: '0000003b-0000-4000-8000-000000000007' }),
    ]);
  });

  test('se referme par Échap, ce que le panneau ne faisait pas', async ({ page }) => {
    await page.getByRole('button', { name: 'Escalader…' }).first().click();
    await expect(page.getByRole('dialog')).toBeVisible();

    await page.keyboard.press('Escape');

    await expect(page.getByRole('dialog')).toBeHidden();
  });

  test('rend le focus au bouton qui l’a ouvert', async ({ page }) => {
    /*
     * Sans ce retour, une personne au clavier repart du début du document à chaque fermeture. Sur
     * une file d'alertes, cela veut dire retraverser toute la liste pour revenir où l'on était.
     */
    const ouvrir = page.getByRole('button', { name: 'Escalader…' }).first();
    await ouvrir.click();
    await expect(page.getByRole('dialog')).toBeVisible();
    await page.keyboard.press('Escape');

    await expect(ouvrir).toBeFocused();
  });

  test('enferme le focus : la tabulation ne sort pas de la boîte', async ({ page }) => {
    await page.getByRole('button', { name: 'Escalader…' }).first().click();
    // La boîte doit avoir PRIS le focus : des tabulations parties avant l'ouverture parcourent la page, à bon droit.
    await expect
      .poll(() => page.evaluate(() => document.activeElement?.closest('dialog') != null))
      .toBe(true);

    /*
     * Ce qui est vérifié est qu'aucun élément *de la page* ne reçoive le focus, non que le focus
     * reste à chaque instant sur un élément du dialogue : en bouclant, le navigateur repasse par
     * « body », ce qui est un état de transit et non une fuite. Exiger l'un pour l'autre faisait
     * échouer cet essai sur un comportement correct.
     */
    const visites: string[] = [];
    for (let pas = 0; pas < 12; pas++) {
      await page.keyboard.press('Tab');
      visites.push(
        await page.evaluate(() => {
          const actif = document.activeElement;
          if (!actif || actif === document.body) {
            return 'transit';
          }
          return actif.closest('dialog') ? 'dans la boîte' : `ÉCHAPPÉ vers ${actif.tagName}`;
        }),
      );
    }

    expect(visites.filter((etape) => etape.startsWith('ÉCHAPPÉ'))).toEqual([]);
    // Sans cette seconde assertion, un dialogue vide de tout élément focalisable passerait :
    // douze transits, aucune fuite, et rien qui prouve que le focus soit entré quelque part.
    expect(visites.filter((etape) => etape === 'dans la boîte').length).toBeGreaterThan(4);
  });

  test('rend la page inerte : ce qui est derrière ne prend pas le focus', async ({ page }) => {
    const actualiser = page.getByRole('button', { name: 'Actualiser' });
    // Contrôle d'existence d'abord. Sans lui, cet essai passait à vide : le bouton avait été
    // cherché sous un nom qu'il ne porte pas, et « n'est pas visible » est vrai de ce qui n'existe
    // pas. Un essai vacant se lit exactement comme un essai qui réussit.
    await expect(actualiser).toBeVisible();

    await page.getByRole('button', { name: 'Escalader…' }).first().click();

    /*
     * Attendre que la boîte ait PRIS le focus, et non qu'elle soit seulement affichée.
     *
     * Sans cette attente, l'essai mesurait un instant où l'élément actif était encore le corps du
     * document : « body.closest('dialog') » vaut alors nul, et le contrôle échouait par
     * chronométrage sur un produit correct. Un essai qui tombe une fois sur cent apprend surtout à
     * relancer sans lire — c'est-à-dire à ignorer le jour où il dit vrai.
     */
    await expect(page.getByRole('dialog')).toBeVisible();
    await expect
      .poll(() => page.evaluate(() => document.activeElement?.closest('dialog') !== null))
      .toBe(true);

    // Un élément rendu inerte ne peut pas recevoir le focus. Le panneau déplié, lui, laissait la
    // barre d'outils entièrement atteignable sous un formulaire ouvert.
    const resteDansLaBoite = await page.evaluate(() => {
      const bouton = [...document.querySelectorAll('button')].find(
        (candidat) => candidat.textContent?.trim() === 'Actualiser',
      );
      bouton?.focus();
      // « activeElement » n'est jamais absent en pratique ; l'écrire explicitement évite qu'une
      // valeur nulle satisfasse la comparaison et fasse passer l'essai à vide.
      const actif = document.activeElement;
      return actif !== null && actif.closest('dialog') !== null;
    });

    expect(resteDansLaBoite).toBe(true);
  });

  test('se referme au clic hors du cadre', async ({ page }) => {
    await page.getByRole('button', { name: 'Escalader…' }).first().click();
    const boite = page.getByRole('dialog');
    await expect(boite).toBeVisible();

    // Le coin supérieur gauche de la boîte est le fond : le cadre, lui, est à l'intérieur.
    await boite.click({ position: { x: 2, y: 2 }, force: true });

    await expect(boite).toBeHidden();
  });

  test('respecte l’accessibilité SGQRI 008 3.0 / WCAG 2.2 AA, ouvert', async ({ page }) => {
    // Un état non contrôlé est un état non conforme jusqu'à preuve du contraire, et le dialogue
    // ouvert est précisément un état que le balayage d'écran au repos ne visite jamais.
    await page.getByRole('button', { name: 'Fermer…' }).first().click();
    await expect(page.getByRole('dialog')).toBeVisible();

    await verifierLAccessibilite(page, 'Tableau de bord — dialogue ouvert');
  });
});
