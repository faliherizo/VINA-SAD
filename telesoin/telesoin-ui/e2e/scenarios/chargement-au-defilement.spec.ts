import { expect, test } from '@playwright/test';

import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Chargement de la file d'alertes au fil du défilement.
 *
 * <p>Dix alertes d'abord, la tranche suivante lorsqu'on approche du bas. Ce qui est éprouvé ici est
 * que la tranche arrive <strong>sans que rien ne soit cliqué</strong> : sans cette précaution,
 * l'essai ne distinguerait pas un observateur de défilement qui fonctionne d'un bouton qu'on aurait
 * actionné, et l'on aurait mesuré la pagination plutôt que le défilement.
 *
 * <p>Le bouton reste éprouvé lui aussi, et pour une raison qui n'est pas la symétrie : une personne
 * qui navigue au clavier ne fait pas défiler, elle tabule. Sans commande, la suite de la liste lui
 * serait inatteignable.
 */
test.describe('File d’alertes chargée au défilement', () => {
  const TOTAL = 34;
  const TRANCHE = 10;

  /** Sert de vraies pages, contrairement à la fixture commune qui rend toujours la même. */
  async function simulerUneFilePaginee(page: import('@playwright/test').Page, vues: string[]) {
    await page.route('**/api/tableau-bord/alertes**', async (route) => {
      const adresse = new URL(route.request().url());
      const numero = Number(adresse.searchParams.get('page') ?? 0);
      const taille = Number(adresse.searchParams.get('taille') ?? 0);
      vues.push(`page=${numero} taille=${taille}`);

      const debut = numero * TRANCHE;
      const elements = Array.from(
        { length: Math.max(0, Math.min(TRANCHE, TOTAL - debut)) },
        (_, rang) => ({
          identifiant: `a1000000-0000-4000-8000-${String(debut + rang).padStart(12, '0')}`,
          usager: '11111111-1111-4111-8111-111111111111',
          niveau: 'VIGILANCE',
          etat: 'GENEREE',
          parametre: 'SATURATION_OXYGENE',
          valeurDeclenchante: 90,
          seuilApplique: '≥ 92',
          motif: `Alerte numéro ${debut + rang + 1}`,
          genereeA: '2026-08-18T08:12:00Z',
          minutesEcoulees: 18,
          escaladeRequise: false,
        }),
      );

      await route.fulfill({
        json: {
          page: { elements, numeroPage: numero, taillePage: TRANCHE, total: TOTAL },
          indicateurs: {
            total: TOTAL,
            prioritaires: 0,
            nonConsultees: TOTAL,
            anciennetePlusVieilleMinutes: 18,
          },
        },
      });
    });
  }

  test('n’affiche que dix alertes à l’ouverture', async ({ page }) => {
    const vues: string[] = [];
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await simulerUneFilePaginee(page, vues);
    await page.goto('/tableau-bord');

    await expect(page.locator('.ligne')).toHaveCount(TRANCHE);
    // Le compteur dit où l'on en est. Une liste qui s'allonge seule ne le dit jamais.
    await expect(page.getByRole('status').filter({ hasText: 'sur' })).toContainText('10');
    expect(vues).toEqual(['page=0 taille=10']);
  });

  test('charge la tranche suivante quand on approche du bas, sans rien cliquer', async ({
    page,
  }) => {
    const vues: string[] = [];
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await simulerUneFilePaginee(page, vues);
    await page.goto('/tableau-bord');
    await expect(page.locator('.ligne')).toHaveCount(TRANCHE);

    await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight));

    await expect(page.locator('.ligne')).toHaveCount(TRANCHE * 2);
    expect(vues).toEqual(['page=0 taille=10', 'page=1 taille=10']);
  });

  test('ne redemande pas la même tranche pendant que la requête est en vol', async ({ page }) => {
    /*
     * La sentinelle reste visible tant que rien n'est arrivé. Sans garde, chaque pixel parcouru
     * pendant la requête redemanderait la même page — et la liste finirait par afficher la tranche
     * en double.
     */
    const vues: string[] = [];
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await simulerUneFilePaginee(page, vues);
    await page.goto('/tableau-bord');
    await expect(page.locator('.ligne')).toHaveCount(TRANCHE);

    for (let secousse = 0; secousse < 5; secousse++) {
      await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight));
    }

    /*
     * L'invariant n'est pas « une seule tranche est arrivée » — chaque retour au bas après un
     * chargement est un déclenchement légitime, et l'essai le premier écrit l'avait pris pour un
     * défaut. Ce qui doit être vrai est plus étroit : aucune page n'est demandée deux fois.
     */
    await expect(page.locator('.ligne')).toHaveCount(await page.evaluate(
      () => document.querySelectorAll('.ligne').length));
    expect(vues).toEqual([...new Set(vues)]);
  });

  test('cesse de demander une fois la file entière chargée', async ({ page }) => {
    const vues: string[] = [];
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await simulerUneFilePaginee(page, vues);
    await page.goto('/tableau-bord');
    // Attendre la première tranche : défiler avant qu'elle ne soit rendue ne déclenche rien, et
    // l'essai mesurerait alors sa propre précipitation.
    await expect(page.locator('.ligne')).toHaveCount(TRANCHE);

    for (let tranche = 0; tranche < 5; tranche++) {
      await page.evaluate(() => window.scrollTo(0, document.body.scrollHeight));
      await expect(page.locator('.ligne')).toHaveCount(Math.min(TOTAL, TRANCHE * (tranche + 2)));
    }

    await expect(page.locator('.ligne')).toHaveCount(TOTAL);
    // Quatre pages pour trente-quatre alertes : une cinquième serait une page qui n'existe pas.
    expect(vues).toHaveLength(4);
    await expect(page.getByRole('button', { name: 'Charger les suivants' })).toHaveCount(0);
  });

  test('reste atteignable au clavier : le bouton charge la suite sans défilement', async ({
    page,
  }) => {
    // Le défilement infini est l'un des rares motifs d'interface qui *retire* une fonction à qui
    // n'emploie pas la souris. La commande explicite est ce qui l'en empêche.
    const vues: string[] = [];
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await simulerUneFilePaginee(page, vues);
    await page.goto('/tableau-bord');
    await expect(page.locator('.ligne')).toHaveCount(TRANCHE);

    /*
     * Ce qui est vérifié n'est pas un nombre de lignes : atteindre le bouton au clavier le fait
     * défiler dans l'écran, ce qui déclenche aussi la sentinelle, et compter les deux effets ne
     * dirait rien de la commande elle-même.
     *
     * L'invariant est que la commande <em>reste tenable</em>. Elle ne l'était pas : le bouton
     * devenait « disabled » pendant le chargement, et un élément désactivé perd le focus — la
     * personne se le faisait retirer des doigts au moment d'appuyer.
     */
    const bouton = page.getByRole('button', { name: /Charger les suivants|Chargement/ });
    await bouton.focus();
    await expect(bouton).toBeFocused();

    const avant = await page.locator('.ligne').count();
    await page.keyboard.press('Enter');

    await expect(page.locator('.ligne')).not.toHaveCount(avant);
    await expect(bouton).toBeFocused();
  });
});
