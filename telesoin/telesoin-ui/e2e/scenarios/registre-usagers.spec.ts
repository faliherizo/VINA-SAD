import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import index from '../donnees/index-patient.json' with { type: 'json' };
import { verifierAucunDebordement, verifierAucunRecouvrementGeneral, verifierLesCibles } from '../librairie/mise-en-page';

/**
 * Registre des usagers — les trois voies d'entrée d'une fiche.
 *
 * <p>L'API existait, éprouvée de bout en bout ; aucun écran ne s'en servait. Une fiche ne pouvait
 * donc naître que par une requête HTTP écrite à la main, et le registre restait vide sur un pilote
 * qui commence par inscrire quatre cents personnes. Ces scénarios éprouvent ce que l'écran doit
 * garantir : les trois voies mènent à la même liste, et aucune ne s'ouvre à qui le serveur
 * refuserait.
 */

test.describe('Registre des usagers', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/registre-usagers');
  });

  test('présente les fiches et l’origine de chacune', async ({ page }) => {
    await expect(page.getByRole('heading', { name: 'Usagers', level: 1 })).toBeVisible();

    const tableau = page.getByRole('table', { name: /Fiches du registre/ });
    await expect(tableau.getByRole('row')).toHaveCount(3);

    // L'origine figure sur chaque ligne : rapatrier une fiche déjà saisie à la main, ou l'inverse,
    // ne se décide pas sans savoir d'où elle vient.
    await expect(tableau.getByText('Import de fichier')).toBeVisible();
    await expect(tableau.getByText('Dossier clinique informatisé')).toBeVisible();
  });

  test('formate le numéro d’assurance maladie en trois groupes', async ({ page }) => {
    await expect(page.getByText('BOUS-7306-2012')).toBeVisible();
  });

  test('refuse la création tant que le numéro ne passe pas la clé de contrôle', async ({ page }) => {
    await page.getByRole('button', { name: 'Nouvelle fiche' }).click();

    const creer = page.getByRole('button', { name: 'Créer la fiche' });
    await expect(creer).toBeDisabled();

    await page.getByLabel("Numéro d'assurance maladie", { exact: true }).fill('TREL48031299');
    await page.getByLabel('Nom de famille').fill('Tremblay');
    await page.getByLabel('Prénom').fill('Louise');
    await page.getByLabel('Date de naissance').fill('1948-03-12');

    // La clé se vérifie sans réseau : laisser partir une saisie fautive ferait revenir un refus
    // dont l'utilisateur ne saurait pas quel caractère corriger.
    await expect(page.getByText(/ne passe pas la clé de contrôle/)).toBeVisible();
    await expect(creer).toBeDisabled();

    await page.getByLabel("Numéro d'assurance maladie", { exact: true }).fill('TREL48031212');
    await expect(creer).toBeEnabled();
  });

  test('montre les écarts avant de rapatrier, champ par champ', async ({ page }) => {
    await page.getByRole('tab', { name: 'Dossier clinique' }).click();
    await page.getByRole('button', { name: 'Chercher' }).click();

    // La source est nommée : rapatrier une identité fictive dans un suivi réel est une erreur
    // difficile à défaire.
    await expect(page.getByText(/Annuaire de démonstration/)).toBeVisible();
    await expect(page.getByText('Déjà au registre')).toBeVisible();

    await page.getByRole('button', { name: /Comparer/ }).click();

    await expect(page.getByRole('heading', { name: /Écarts à arbitrer/ })).toBeVisible();
    const ecarts = page.getByRole('table', { name: /Écarts entre le dossier clinique/ });
    await expect(ecarts.getByRole('row')).toHaveCount(2);
    await expect(ecarts).toContainText('418-555-0000');
    await expect(page.getByRole('button', { name: /écraser les écarts/ })).toBeVisible();
  });

  test('rend compte de l’import ligne par ligne', async ({ page }) => {
    await page.getByRole('tab', { name: 'Fichier' }).click();

    await expect(page.getByText('dateDeNaissance', { exact: true })).toBeVisible();

    await page.getByLabel("Fichier d'usagers").setInputFiles({
      name: 'usagers.csv',
      mimeType: 'text/csv',
      buffer: Buffer.from('nam;nom;prenom;dateDeNaissance\nTREL48031212;Tremblay;Louise;1948-03-12\n'),
    });

    await expect(page.getByRole('heading', { name: /Compte rendu/ })).toBeVisible();

    // « 1 ligne refusée » ne dit pas laquelle : un import partiel se corrige dans le fichier
    // d'origine, et sans le numéro de ligne il faut tout relire.
    const refus = page.getByRole('table', { name: /Lignes refusées/ });
    await expect(refus).toContainText('4');
    await expect(refus).toContainText(/PAS-UN-NAM/);
  });

  test('les onglets se parcourent aux flèches', async ({ page }) => {
    const registre = page.getByRole('tab', { name: 'Registre' });
    await registre.focus();
    await page.keyboard.press('ArrowRight');

    await expect(page.getByRole('tab', { name: 'Dossier clinique' })).toBeFocused();
    await expect(page.getByRole('tab', { name: 'Dossier clinique' })).toHaveAttribute(
      'aria-selected',
      'true',
    );
  });

  test("respecte l'accessibilité WCAG 2.1 AA, sur chacun des trois onglets", async ({ page }) => {
    await verifierLAccessibilite(page, 'Registre des usagers');

    await page.getByRole('tab', { name: 'Dossier clinique' }).click();
    await verifierLAccessibilite(page, 'Registre — dossier clinique');

    await page.getByRole('tab', { name: 'Fichier' }).click();
    await verifierLAccessibilite(page, 'Registre — import de fichier');
  });
});

test.describe('Registre des usagers — habilitations', () => {
  test('le pilote clinique cherche, sans se voir proposer les imports', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/registre-usagers');

    await expect(page.getByRole('table', { name: /Fiches du registre/ })).toBeVisible();

    // Le serveur réserve la création et les deux imports à l'inscription : les proposer ferait
    // découvrir le refus après la saisie.
    await expect(page.getByRole('button', { name: 'Nouvelle fiche' })).toHaveCount(0);
    await expect(page.getByRole('tab', { name: 'Dossier clinique' })).toHaveCount(0);
    await expect(page.getByRole('tab', { name: 'Fichier' })).toHaveCount(0);

    // Et l'écran dit pourquoi : une fonction absente sans explication est indiscernable d'une
    // fonction qui n'existe pas, et c'est la conclusion qu'on en tire.
    await expect(page.getByText(/réservée aux agents d'inscription/)).toBeVisible();
  });

  test('l’agent d’inscription dispose des trois voies d’entrée', async ({ page }) => {
    await seConnecter(page, 'inscription');
    await simulerLApi(page);
    await page.goto('/registre-usagers');

    await expect(page.getByRole('button', { name: 'Nouvelle fiche' })).toBeVisible();
    await expect(page.getByRole('tab', { name: 'Dossier clinique' })).toBeVisible();
    await expect(page.getByRole('tab', { name: 'Fichier' })).toBeVisible();
  });

  test('l’accueil de l’agent d’inscription conduit au registre, non à la cohorte', async ({
    page,
  }) => {
    await seConnecter(page, 'inscription');
    await simulerLApi(page);
    await page.goto('/accueil');

    // La cohorte liste les personnes *déjà* inscrites : y envoyer l'agent d'inscription le plaçait
    // devant le résultat de son travail plutôt que devant l'outil qui le fait.
    await page.getByRole('link', { name: /Inscription au suivi/ }).click();
    await expect(page).toHaveURL(/\/registre-usagers/);
  });

  test('le magasinier n’y accède pas du tout', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/registre-usagers');

    await expect(page).toHaveURL(/\/accueil/);
  });
});

/** Cas : telesoin-api/telesoin-application/src/bdd/cas-d-essai/US-466-interroger-l-index-patient.md. */
test.describe('Index patient interrogé à l’inscription (US-466)', () => {
  test('l’index propose, l’agent choisit; un index muet laisse l’inscription à la main', async ({ page }) => {
    await seConnecter(page, 'inscription');
    await simulerLApi(page);
    let reponse: { status: number; json: object } = { status: 503, json: index.muet };
    await page.route('**/api/registre-usagers/index-patient/recherche', (route) => route.fulfill(reponse));
    await page.route('**/api/registre-usagers/index-patient/retenue', (route) => {
      expect(route.request().postDataJSON()).toEqual({ identifiant: 'IPM-1' });
      return route.fulfill({ json: index.retenue });
    });
    await page.goto('/registre-usagers');
    await page.getByRole('tab', { name: 'Index patient' }).click();
    const panneau = page.getByRole('tabpanel');
    const interroger = panneau.getByRole('button', { name: 'Interroger l’index' });
    await expect(interroger).toBeDisabled();
    await panneau.getByLabel('Nom de famille').fill('Tremblay');
    await panneau.getByLabel('Prénom').fill('Louise');
    await interroger.click();
    await expect(panneau.getByRole('alert')).toContainText('ne répond pas');
    reponse = { status: 200, json: index.deux };
    await interroger.click();
    await expect(panneau.getByRole('listitem')).toHaveCount(2);
    for (const largeur of [390, 768, 1280, 1680]) {
      await page.setViewportSize({ width: largeur, height: 900 });
      await verifierAucunDebordement(page, `Index patient — ${largeur}`);
      await verifierAucunRecouvrementGeneral(page, `Index patient — ${largeur}`);
      await verifierLesCibles(page, `Index patient — ${largeur}`);
    }
    await verifierLAccessibilite(page, 'Index patient — réponses');
    await expect(panneau.getByText('Prénom — index : Lise; registre : Lise-Anne')).toBeVisible();
    await expect(panneau.getByRole('listitem').nth(1).getByRole('button')).toHaveCount(0);
    await panneau.getByRole('button', { name: /^Inscrire/ }).click();
    await expect(page.getByText('Fiche créée depuis l’index patient.')).toBeVisible();
  });
});
