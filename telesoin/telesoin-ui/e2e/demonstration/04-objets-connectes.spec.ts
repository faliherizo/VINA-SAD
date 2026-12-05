import { bancDisponible, emettreParLeBanc, IMAGE_DU_BANC, numeroDeSerieDuBanc } from '../pile-reelle/banc-objets';
import { entetesDEcriture, ouvrirUneSessionApi } from '../pile-reelle/connexion-reelle';
import { BASE, etape, expect, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 4 — un appareil réel entre en service, et déclenche une alerte.
 *
 * <p>Rien n'est mimé : l'appareil entre en parc depuis le catalogue, il est apparié au dossier,
 * puis <strong>VINA Banc d'objets connectés</strong> — un produit séparé, écrit en Python,
 * qui ne partage pas une ligne avec le serveur — produit ses octets au format du profil Bluetooth
 * et les dépose par HTTP, comme le ferait une passerelle au domicile.
 *
 * <p>L'alerte n'est pas provoquée par l'essai : elle naît de la règle du protocole quand la
 * saturation descend. Le segment se contente de l'attendre, et échoue si elle ne vient pas.
 */

const USAGERE = '11111111-1111-4111-8111-111111111111';

test.describe.configure({ mode: 'serial' });
test.skip(!bancDisponible(), `VINA Banc d'objets connectés absent : image ${IMAGE_DU_BANC} à construire`);

test('du capteur à l’alerte', async ({ page }) => {
  test.setTimeout(300_000);
  ouvrirLeSegment('04-objets-connectes');

  await seConnecter(page, 'magasinier');
  await page.goto(`${BASE}/parc`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Le parc — où est chaque appareil, et depuis quand',
      "Le magasinier ouvre le parc. Chaque appareil y porte son état, l'usager chez qui il se trouve, et depuis combien de temps.");

  // Le banc émet sous ce numéro : l'appareil entré au parc est celui qui transmettra.
  const suffixe = Date.now().toString().slice(-6);
  const numeroDeSerie = numeroDeSerieDuBanc('oxymetre', suffixe);
  await page.getByRole('button', { name: 'Entrer un appareil' }).click();
  await page.getByLabel('Numéro de série').fill(numeroDeSerie);
  await page.getByLabel('Modèle', { exact: true }).selectOption('BLE-OXYMETRE-GENERIQUE');

  // Le modèle impose sa famille : une balance déclarée « oxymètre » passerait l'inventaire et
  // échouerait au décodage, chez l'usager.
  await expect(page.getByLabel('Famille', { exact: true })).toHaveValue('OXYMETRE');
  await etape(page, 'Le modèle vient du catalogue, et impose sa famille',
      "Il entre un nouvel appareil. Le modèle est choisi dans le catalogue du serveur — celui des modèles réellement décodés par la plateforme — et le modèle impose sa famille : on ne peut pas déclarer un oxymètre comme une balance.");

  await page.getByRole('button', { name: 'Enregistrer' }).click();
  await expect(page.getByText(numeroDeSerie).first()).toBeVisible({ timeout: 15_000 });
  await etape(page, 'L’appareil est en stock',
      "L'appareil est en stock, prêt à être attribué.");

  await page.goto(`${BASE}/objets-connectes`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  await etape(page, 'Le catalogue — protocoles et formats réellement décodés',
      "Le catalogue documente, pour chaque objet connecté, le protocole employé, le format des données transmises et la procédure de mise en service, étape par étape.");

  // ------------------------------------------------------- L'appareil se met à émettre
  const magasinier = await ouvrirUneSessionApi('magasinier');
  const appairage = await fetch(`${BASE}/api/objets-connectes/appairages`, {
    method: 'POST',
    headers: entetesDEcriture(magasinier),
    body: JSON.stringify({ numeroDeSerie, codeModele: 'BLE-OXYMETRE-GENERIQUE', usager: USAGERE }),
  });
  expect(appairage.status, 'l’appareil doit s’apparier au dossier').toBeLessThan(300);

  await page.reload();
  await expect(page.getByText(numeroDeSerie).first()).toBeVisible();
  await etape(page, 'Connecté au dossier de l’usagère',
      "L'appareil est appairé au dossier de madame Tremblay. À partir de maintenant, ses mesures entreront dans son dossier, et dans aucun autre.");

  const avant = await nombreDAlertes();

  // Une trame refusée fait sortir le banc en erreur, et le segment avec lui.
  emettreParLeBanc(['--appareil', 'oxymetre', '--usager', USAGERE, '--suffixe', suffixe,
    '--scenario', 'degradation', '--cycles', '6', '--periode', '1', '--graine', '3']);

  await seConnecter(page, 'intervenante');
  await page.goto(`${BASE}/tableau-bord`);
  await expect(page.getByRole('heading', { level: 1 })).toBeVisible();

  await expect.poll(async () => nombreDAlertes(), { timeout: 30_000 }).toBeGreaterThan(avant);
  await page.reload();
  await etape(page, 'La saturation descend : l’alerte naît d’elle-même',
      "Le banc d'objets connectés transmet maintenant une trame d'oxymètre, au format du fabricant. La saturation passe sous le plancher du protocole, et l'alerte naît d'elle-même : personne ne l'a saisie.");
});

/** Nombre d'alertes ouvertes, vu du serveur — l'écran pagine et filtre, il ne compte pas. */
async function nombreDAlertes(): Promise<number> {
  const session = await ouvrirUneSessionApi('intervenante');
  const reponse = await fetch(`${BASE}/api/tableau-bord/alertes?page=0&taille=1`, {
    headers: { Cookie: session.cookie },
  });
  const corps = (await reponse.json()) as { indicateurs: { total: number } };
  return corps.indicateurs.total;
}
