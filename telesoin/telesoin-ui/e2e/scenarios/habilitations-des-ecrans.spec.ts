import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';

/**
 * Ce que chaque habilitation peut ouvrir, et ce qu'elle ne peut pas.
 *
 * <p>Ces scénarios existent à cause d'un défaut qui s'est répété trois fois, sous trois formes :
 * l'écran offrait une action que le serveur refusait. Une intervenante ouvrait l'éditeur de
 * questionnaires, rédigeait, enregistrait — et lisait « Accès refusé ». Un pilote clinique rédigeait
 * un message à un usager, et de même. Chaque fois, l'utilisateur en concluait que l'application
 * était cassée, non qu'il n'avait pas ce droit.
 *
 * <p>La règle, désormais éprouvée ici : <strong>ne pas proposer ce que le serveur refusera</strong>.
 * Ni dans la navigation, ni par l'adresse — un lien copié d'un collègue ne doit pas conduire dans
 * une impasse.
 */

test.describe('File de tâches — qui peut ouvrir le dossier', () => {
  const TACHE = {
    identifiant: 'c0000000-0000-4000-8000-000000000001',
    usager: '11111111-1111-4111-8111-111111111111',
    nomUsager: 'Tremblay, Louise',
    libelle: 'Récupérer l’oxymètre',
    echeance: '2026-08-20T23:59:00Z',
    assigneA: 'magasin.capitale',
    equipeAssignee: null,
    etat: 'A_FAIRE',
    libelleEtat: 'À faire',
    origine: 'PARC',
    libelleOrigine: "Dérivée d'un appareil à récupérer ou en défaut",
    enRetard: false,
    motifDeCloture: null,
    creePar: 'inf.tremblay',
    creeeA: '2026-08-18T09:00:00Z',
  };
  const FILE = { elements: [TACHE], numeroPage: 0, taillePage: 25, total: 1 };

  test('le magasinier sait pour qui, sans se voir offrir un dossier qu’il ne peut pas ouvrir', async ({
    page,
  }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page, { taches: FILE });
    await page.goto('/taches');

    /*
     * Il doit savoir chez qui aller — c'est le sens même de sa tâche. Mais le dossier de télésuivi
     * est réservé aux soignants : lui en offrir le lien produirait « Accès refusé » sur un geste
     * que l'écran lui a proposé, ce que la plateforme s'interdit.
     */
    await expect(page.getByRole('cell', { name: 'Tremblay, Louise' })).toBeVisible();
    await expect(page.getByRole('link', { name: 'Tremblay, Louise' })).toHaveCount(0);
  });

  test('l’intervenante, elle, ouvre le dossier depuis la file', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page, { taches: FILE });
    await page.goto('/taches');

    await expect(page.getByRole('link', { name: 'Tremblay, Louise' })).toBeVisible();
  });
});

test.describe('Les personnes que j’accompagne', () => {
  test('un pilote clinique n’y entre pas, même par l’adresse', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);

    /*
     * L'écran s'ouvrait à toute personne connectée, puis appelait « /api/espace-usager/mes-acces »,
     * que le domaine réserve au proche aidant et au milieu de vie. Le pilote recevait donc
     * « Accès refusé » sur un écran que rien ne l'empêchait d'ouvrir — la plainte exacte relevée
     * en regardant le film.
     */
    await page.goto('/mes-acces');

    await expect(page).not.toHaveURL(/\/mes-acces/);
  });

  test('le proche aidant y entre, et y trouve les personnes qu’il accompagne', async ({ page }) => {
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.goto('/mes-acces');

    await expect(page).toHaveURL(/\/mes-acces/);
    await expect(page.getByRole('heading', { level: 1 })).toBeVisible();
  });
});

test.describe('Messagerie', () => {
  test('le magasinier n’y entre pas, même par l’adresse', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);

    // Gérer un parc d'appareils n'est pas correspondre avec les personnes suivies. La garde de
    // route redirige, plutôt que d'ouvrir un écran qui n'affichera jamais rien.
    await page.goto('/messagerie');
    await expect(page).not.toHaveURL(/\/messagerie/);
  });

  test('l’intervenante y entre, et son indicateur la mène au fil', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    // L'indicateur d'en-tête est la seule chose qui, depuis n'importe quel écran, annonce qu'un
    // message attend. S'il ne conduit nulle part, il ne sert qu'à inquiéter.
    // Depuis US-580, l'indicateur est l'entrée « Messages » de la barre; la messagerie est une vue de sa page.
    await page.getByRole('link', { name: /^Messages :/ }).click();
    await page.getByRole('navigation', { name: 'Vues de la page Messages', exact: true })
      .getByRole('link', { name: /^Messagerie avec les usagers/ }).click();
    await expect(page).toHaveURL(/\/messagerie/);
    await expect(page.locator('ts-messagerie .fil').first()).toBeVisible();
  });
});

test.describe("Éditeurs réservés au pilotage clinique", () => {
  test('l’intervenante ne voit ni protocoles ni questionnaires dans la navigation', async ({
    page,
  }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/tableau-bord');

    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });

    /*
     * La barre est attendue avant toute chose, et ce n'est pas une précaution de style.
     *
     * Cet essai a longtemps passé à vide : « toHaveCount(0) » réussit sur-le-champ tant que la
     * barre n'est pas rendue, et il ne restait alors qu'un essai qui vérifiait la lenteur du
     * chargement. Il n'a échoué qu'une fois la machine assez rapide pour le prendre en défaut.
     */
    await expect(navigation).toBeVisible();

    /*
     * La rubrique « Administration » s'ouvre à l'intervenante — elle range, depuis la refonte (US-568),
     * l'horaire des rappels et l'organisation, qu'elle consulte. Ce qui doit rester vrai est plus fin
     * que sa disparition, et c'est cela qui est vérifié : la rubrique s'ouvre, mais les deux éditeurs
     * réservés au pilotage n'y figurent pas.
     */
    await navigation.getByRole('link', { name: 'Administration', exact: true }).click();

    // Ces deux écrans n'ont pas de mode « lecture seule » : ils n'existent que pour écrire, et
    // toute écriture y est réservée au pilotage.
    await expect(navigation.getByRole('link', { name: 'Horaire des rappels' })).toBeVisible();
    await expect(navigation.getByRole('link', { name: 'Questionnaires' })).toHaveCount(0);
    await expect(navigation.getByRole('link', { name: 'Protocoles' })).toHaveCount(0);
  });

  test('le pilote clinique les voit, dans la rubrique « Administration »', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/accueil');

    const navigation = page.getByRole('navigation', { name: 'Navigation principale' });
    const administration = navigation.getByRole('link', { name: 'Administration', exact: true });

    // Les fonctions rares sont rangées dans une rubrique du rail (US-568) : ouverte, elle déplie ses
    // destinations dans le flux du rail — et c'est bien la même chose qui doit s'y trouver.
    await expect(administration).not.toHaveAttribute('aria-current', /.+/);
    await administration.click();
    await expect(administration).toHaveAttribute('aria-current', 'page');

    await expect(navigation.getByRole('link', { name: /Questionnaires/ })).toBeVisible();
    await expect(navigation.getByRole('link', { name: /Protocoles/ })).toBeVisible();
  });

  test('le menu se referme à l’échappement, et rend le focus à son bouton', async ({ page }) => {
    // Sous 1024 px, le rail se replie derrière le bouton « Menu » de la barre supérieure (US-568).
    await page.setViewportSize({ width: 768, height: 1024 });
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/accueil');

    const menu = page.getByRole('button', { name: 'Menu', exact: true });

    await menu.click();
    await expect(menu).toHaveAttribute('aria-expanded', 'true');
    await page.keyboard.press('Escape');

    // Le focus revient au bouton : le laisser dans un menu disparu renvoie au début de la page, et
    // l'on repart de zéro à chaque fermeture.
    await expect(menu).toHaveAttribute('aria-expanded', 'false');
    await expect(menu).toBeFocused();
  });

  test('l’adresse directe ne conduit pas l’intervenante dans une impasse', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);

    // Un lien copié d'un collègue ne doit pas ouvrir un écran dont le premier enregistrement sera
    // refusé : mieux vaut le dire tout de suite.
    await page.goto('/questionnaires');

    await expect(page).toHaveURL(/\/accueil/);
    await expect(page.getByText(/habilitation ne permet pas/)).toBeVisible();
  });

  test('l’adresse directe des protocoles est refusée de la même façon', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);

    await page.goto('/protocoles');

    await expect(page).toHaveURL(/\/accueil/);
  });

  test('le pilote clinique ouvre bien l’éditeur de questionnaires', async ({ page }) => {
    await seConnecter(page, 'pilote');
    await simulerLApi(page);
    await page.goto('/questionnaires');

    await expect(page.getByRole('heading', { name: 'Questionnaires' })).toBeVisible();
    await expect(page.getByRole('button', { name: /Nouveau questionnaire/ })).toBeVisible();
  });

  test('le refus est annoncé de façon accessible', async ({ page }) => {
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/questionnaires');
    await expect(page.getByText(/habilitation ne permet pas/)).toBeVisible();

    await verifierLAccessibilite(page, 'Refus d’accès à un écran');
  });
});

test.describe("Ce que le magasinier peut ouvrir", () => {
  test('accède au parc, non aux éditeurs cliniques', async ({ page }) => {
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/accueil');

    await expect(page.getByRole('link', { name: /Parc d'appareils/ }).first()).toBeVisible();

    await page.goto('/questionnaires');
    await expect(page).toHaveURL(/\/accueil/);
  });
});

test.describe('Console d’essai — éprouver n’est pas mettre en service', () => {
  test('n’offre pas la mise en service à l’intervenante, que le serveur refuse', async ({
    page,
  }) => {
    /*
     * L'écran ouvrait le formulaire à l'intervenante et au pilote clinique. Le cas d'utilisation
     * « entrerEnParc », lui, exige ROLE_TS_PARC seul : on remplissait le formulaire, on l'envoyait,
     * et on lisait « Rôle requis absent du contexte d'autorisation ». Signalé depuis l'écran, et
     * lu — à juste titre — comme une application cassée.
     */
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto('/console-objets');

    const service = page.getByRole('region', { name: /Mettre l.appareil en service/ });
    await expect(service).toBeVisible();
    await expect(service.getByRole('button', { name: /Mettre en service|Entrer au parc/ }))
      .toHaveCount(0);
    // L'explication existait déjà et disait juste ; elle ne s'affichait jamais à qui la concernait.
    await expect(service).toContainText('la mise en service revient à qui gère le parc');
  });

  test('l’offre au magasinier, à qui le serveur l’accorde', async ({ page }) => {
    // Le contrôle du contrôle : une habilitation resserrée trop loin retirerait la fonction à
    // celui dont c'est le métier, et l'essai précédent passerait quand même.
    await seConnecter(page, 'magasinier');
    await simulerLApi(page);
    await page.goto('/console-objets');

    const service = page.getByRole('region', { name: /Mettre l.appareil en service/ });
    await expect(service).toBeVisible();
    await expect(service).not.toContainText('la mise en service revient à qui gère le parc');
  });
});
