import { ouvrirUneSessionApi } from '../pile-reelle/connexion-reelle';
import { numeroInedit } from '../librairie/numero-assurance-maladie';
import { BASE, etape, expect, ouvrirLeSegment, seConnecter, test } from './film';

/**
 * Segment 2 — inscrire une personne, par les trois voies.
 *
 * <p>Chacune est <strong>exécutée</strong>, non montrée : la fiche est créée et vérifiée dans la
 * liste, l'identité est rapatriée du dossier clinique après arbitrage des écarts, et le fichier est
 * importé avec son compte rendu ligne par ligne.
 */

test.describe.configure({ mode: 'serial' });

test('les trois voies d’entrée d’une fiche', async ({ page }) => {
  test.setTimeout(240_000);
  ouvrirLeSegment('02-inscription');

  await seConnecter(page, 'inscription');
  await page.goto(`${BASE}/registre-usagers`);
  await expect(page.getByRole('table', { name: /Fiches du registre/ })).toBeVisible();
  await etape(page, 'Le registre des usagers',
      "L'agent d'inscription ouvre le registre. Trois voies mènent à une fiche : la saisie manuelle, le rapatriement depuis le dossier clinique de l'établissement, et l'import d'un fichier.");

  // ------------------------------------------------------------ Saisie à la main
  const nam = await numeroLibre();
  await page.getByRole('button', { name: 'Nouvelle fiche' }).click();
  await page.getByLabel("Numéro d'assurance maladie", { exact: true }).fill(nam);
  await page.getByLabel('Nom de famille').fill('Lavoie');
  await page.getByLabel('Prénom').fill('Jeanne');
  await page.getByLabel('Date de naissance').fill('1941-05-08');
  await page.getByLabel('Téléphone').fill('418-555-0141');
  await etape(page, 'Saisie à la main — le numéro est validé avant l’envoi',
      "Il saisit une identité à la main. Le numéro d'assurance maladie est vérifié dans le navigateur avant même d'être envoyé, chiffre de contrôle compris : une frappe erronée est arrêtée tout de suite, pas après un aller-retour.");

  await page.getByRole('button', { name: 'Créer la fiche' }).click();
  // La ligne portant *ce* numéro, non la première « Lavoie, Jeanne » venue : le film se tourne
  // plusieurs fois, et les exécutions précédentes ont laissé leurs fiches. Vérifier le nom seul
  // aurait donc passé sans que la création de cette exécution ait réussi.
  await expect(page.getByRole('row', { name: new RegExp(formaterLeNumero(nam)) })).toBeVisible();
  await etape(page, 'La fiche existe, et son origine est tracée',
      "La fiche est créée, et son origine reste inscrite : saisie manuelle, dossier clinique ou import. Savoir d'où vient une identité change la confiance qu'on lui accorde.");

  // --------------------------------------------- Rapatriement du dossier clinique
  await page.getByRole('tab', { name: 'Dossier clinique' }).click();
  await page.getByRole('button', { name: 'Chercher' }).click();
  await expect(page.getByText(/Source :/)).toBeVisible();
  await etape(page, 'Le dossier clinique — la source est nommée',
      "Il interroge maintenant le dossier clinique de l'établissement. La source est nommée à l'écran, jamais présentée comme une donnée locale.");

  await page.locator('.identite').first().getByRole('button', { name: /Comparer|Examiner/ }).click();
  await expect(
    page.getByRole('heading', { name: /encore inconnue|Aucun écart|Écarts à arbitrer/ }),
  ).toBeVisible();
  await etape(page, 'Les écarts sont arbitrés avant tout écrasement',
      "Quand les deux versions divergent, l'écart est présenté champ par champ, et c'est une personne qui tranche. Rien n'est écrasé en silence.");

  // ------------------------------------------------------------ Import de fichier
  await page.getByRole('tab', { name: 'Fichier' }).click();
  await expect(page.getByText('dateDeNaissance', { exact: true })).toBeVisible();
  await etape(page, 'Import de fichier — le format vient du serveur',
      "Pour l'import de masse, le format attendu est décrit par le serveur lui-même. Une documentation recopiée à la main finit toujours par mentir sur ce que le serveur accepte réellement.");

  await page.getByLabel("Fichier d'usagers").setInputFiles({
    name: 'usagers.csv',
    mimeType: 'text/csv',
    buffer: Buffer.from(
      'nam;nom;prenom;dateDeNaissance;telephone\n'
        + `${await numeroLibre()};Bergeron;Paul;1955-09-14;418-555-0155\n`
        + 'PAS-UN-NAM;Fortin;Claire;1962-02-03;\n',
    ),
  });

  await expect(page.getByRole('heading', { name: /Compte rendu/ })).toBeVisible();
  const refus = page.getByRole('table', { name: /Lignes refusées/ });
  await expect(refus).toContainText('3');
  await etape(page, 'Le compte rendu dit quelle ligne a été refusée, et pourquoi',
      "L'import rend un compte rendu ligne par ligne : ce qui est entré, ce qui a été refusé, et pour quelle raison. Un import qui échoue en bloc ne se corrige pas.");
});

/**
 * Réserve de numéros d'assurance maladie valables.
 *
 * <p>Calculés une fois avec l'algorithme du domaine, et écrits ici : les recalculer dans l'essai
 * exigerait d'en réécrire la clé de contrôle, donc d'en produire une seconde version qui
 * dériverait de la première sans que rien ne le signale.
 *
 * <p>Le film se tourne plusieurs fois sur la même base : on prend le premier numéro que le registre
 * ne connaît pas encore, faute de quoi la création échouerait au second passage.
 */

/** Le registre affiche le numéro en trois groupes : c'est sous cette forme qu'on le retrouve. */
function formaterLeNumero(nam: string): string {
  return `${nam.slice(0, 4)}-${nam.slice(4, 8)}-${nam.slice(8)}`;
}

/**
 * Un numéro d'assurance maladie qui n'est pas encore au registre.
 *
 * <p>Fabriqué, non tiré d'une réserve. Une liste écrite à la main s'épuise : la treizième
 * exécution de la démonstration échouait sur « tous les numéros sont déjà inscrits », un échec qui
 * ne dit rien du produit et beaucoup du jeu d'essai.
 *
 * <p>La vérification auprès du registre demeure : deux exécutions dans la même milliseconde
 * produiraient le même numéro, et mieux vaut le constater ici qu'au moment de la saisie.
 */
async function numeroLibre(): Promise<string> {
  const session = await ouvrirUneSessionApi('inscription');
  for (let tentative = 0; tentative < 10; tentative += 1) {
    const numero = numeroInedit();
    const reponse = await fetch(`${BASE}/api/registre-usagers?terme=${numero}&page=0&taille=1`, {
      headers: { Cookie: session.cookie },
    });
    const page = (await reponse.json()) as { total: number };
    if (page.total === 0) {
      return numero;
    }
    await new Promise((resoudre) => setTimeout(resoudre, 50));
  }
  throw new Error('Impossible de fabriquer un numéro d’assurance maladie inédit.');
}
