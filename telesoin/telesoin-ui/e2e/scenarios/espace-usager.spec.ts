import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { DONNEES, simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { verifierAucunDebordement, verifierAucunTexteRecouvert, verifierLesCibles } from '../librairie/mise-en-page';
import mesConsentements from '../donnees/mes-consentements.json' with { type: 'json' };

const USAGER = '11111111-1111-4111-8111-111111111111';

test.describe('Dossier qu’on n’accompagne pas', () => {
  test('dit que le suivi n’est pas le sien, plutôt que d’annoncer une panne', async ({ page }) => {
    /*
     * On arrive ici par une adresse conservée, un lien reçu, un signet. Le dossier existe, mais on
     * ne l'accompagne pas. L'écran annonçait « Nous ne parvenons pas à afficher votre suivi […]
     * réessayez dans quelques minutes » — ce qui est faux, et fait attendre devant un écran qui ne
     * changera jamais.
     */
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.route('**/api/espace-usager/*', async (route) => {
      await route.fulfill({ status: 403, body: '' });
    });
    await page.goto('/mon-espace/22222222-2222-4222-8222-222222222222');

    await expect(page.getByRole('heading', { name: /Ce suivi n.est pas le vôtre/ })).toBeVisible();
    await expect(page.getByText(/réessayer dans quelques minutes/i)).toHaveCount(0);
    // Une issue, et une seule : sans elle, la personne reste sur un écran sans suite.
    await expect(page.getByRole('link', { name: /Revenir à mon accueil/ })).toBeVisible();
  });

  test('ne nomme jamais la personne dont le dossier est refusé', async ({ page }) => {
    // Dire de qui il s'agit divulguerait précisément ce que le refus protège.
    await seConnecter(page, 'proche');
    await simulerLApi(page);
    await page.route('**/api/espace-usager/*', async (route) => {
      await route.fulfill({ status: 403, body: '' });
    });
    await page.goto('/mon-espace/22222222-2222-4222-8222-222222222222');
    await expect(page.getByRole('heading', { name: /Ce suivi n.est pas le vôtre/ })).toBeVisible();

    await expect(page.locator('main')).not.toContainText('22222222');
  });

  test('distingue encore une vraie panne d’un refus', async ({ page }) => {
    // Les confondre dans l'autre sens serait tout aussi faux : un service tombé se réessaie.
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.route('**/api/espace-usager/*', async (route) => {
      await route.fulfill({ status: 500, body: '' });
    });
    await page.goto('/mon-suivi');

    await expect(page.getByRole('heading', { name: /n.est pas accessible/ })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Réessayer' })).toBeVisible();
  });
});

test.describe("Espace de l'usager", () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'usager');
    await simulerLApi(page);
    await page.goto(`/mon-espace/${USAGER}`);
  });

  test('16.18 — l’usager retire lui-même un accord; le choix est transmis et la liste relue', async ({ page }) => {
    const bloc = page.getByRole('region', { name: 'Mes consentements' });
    await expect(bloc).toContainText('Vous avez accepté');
    await verifierLAccessibilite(page, 'Espace de l’usager — mes consentements');

    const envoi = page.waitForRequest((r) => r.method() === 'POST' && r.url().endsWith('/mes-consentements'));
    await page.route('**/api/registre-usagers/*/mes-consentements', async (route) => {
      if (route.request().method() === 'POST') {
        await route.fulfill({ status: 201, json: { identifiant: 'd2', message: 'ok' } });
        return;
      }
      await route.fulfill({ json: mesConsentements.apres });
    });
    await page.getByRole('button', { name: 'Je retire mon accord : Objets connectés' }).click();

    expect((await envoi).postDataJSON()).toEqual({ finalite: 'c0000000-0000-4000-8000-000000000002', nature: 'REVOCATION' });
    await expect(bloc).toContainText('Vous avez retiré votre accord');
    await expect(bloc.getByRole('button', { name: "J'accepte : Objets connectés" })).toBeVisible();
    await verifierLAccessibilite(page, 'Espace de l’usager — consentement retiré');
    await verifierAucunTexteRecouvert(page, 'mes consentements');
    await verifierLesCibles(page, 'mes consentements');
  });

  test('accueille en langage clair et annonce ce qu’il y a à faire', async ({ page }) => {
    await expect(page.getByRole('heading', { name: 'Bonjour' })).toBeVisible();
    await expect(page.getByText("Voici ce qu'il y a à faire aujourd'hui.")).toBeVisible();
    await expect(page.getByRole('heading', { name: 'Saturation en oxygène' })).toBeVisible();
  });

  test("ne demande au serveur rien que l'usager n'ait le droit de lire", async ({ page }) => {
    // Ce défaut ne se voyait pas à l'écran : les notes d'intervention n'y sont pas affichées, mais
    // elles étaient tout de même réclamées — deux « Accès refusé » à chaque ouverture de l'espace.
    // Une requête qu'on sait refusée apprend à l'usager que l'application se plaint sans raison,
    // et le jour où le refus est réel, il ne le lira pas.
    const interdites: string[] = [];
    page.on('request', (requete) => {
      if (/\/api\/(interventions|rapports|extraction|taches)\b/.test(requete.url())) {
        interdites.push(requete.url());
      }
    });

    await page.reload();
    await expect(page.getByRole('heading', { name: 'Bonjour' })).toBeVisible();
    await page.waitForTimeout(500);

    expect(interdites).toEqual([]);
  });

  test('ne pose la relance que si la réponse l’appelle', async ({ page }) => {
    await page.getByRole('button', { name: /Répondre aux questions/ }).click();

    // Poser à tout le monde les mêmes questions est le meilleur moyen qu'un questionnaire ne soit
    // pas rempli — et une question sans objet à laquelle on répond quand même est une donnée fausse.
    await expect(page.getByText('Depuis combien de jours ?')).toHaveCount(0);

    await page.getByRole('radio', { name: 'Beaucoup plus' }).check();
    await expect(page.getByText('Depuis combien de jours ?')).toBeVisible();
  });

  test('retire la relance si l’usager se ravise', async ({ page }) => {
    await page.getByRole('button', { name: /Répondre aux questions/ }).click();
    await page.getByRole('radio', { name: 'Beaucoup plus' }).check();
    await expect(page.getByText('Depuis combien de jours ?')).toBeVisible();

    await page.getByRole('radio', { name: "Comme d'habitude" }).check();

    await expect(page.getByText('Depuis combien de jours ?')).toHaveCount(0);
  });

  test('reçoit tout de même ses fiches éducatives', async ({ page }) => {
    // La moitié utile de ce bloc est bien pour l'usager : ne plus rien demander du tout aurait
    // corrigé le refus en supprimant la fonction.
    await expect(page.getByRole('heading', { name: 'Vos fiches' })).toBeVisible();
  });

  test("ne montre à l'usager ni alerte, ni seuil, ni tendance", async ({ page }) => {
    await expect(page.getByText(/seuil/i)).toHaveCount(0);
    await expect(page.getByText(/alerte/i)).toHaveCount(0);
    await expect(page.getByText(/critique|urgente|vigilance/i)).toHaveCount(0);
  });

  test('rappelle une mesure en retard sans dramatiser', async ({ page }) => {
    const enRetard = page.locator('.bloc--retard');

    await expect(enRetard).toContainText('Cette mesure était attendue.');
    await expect(enRetard).toContainText('Vous pouvez la prendre maintenant.');
  });

  test('saisit et transmet une mesure', async ({ page }) => {
    await page.getByRole('button', { name: 'Saisir ma mesure' }).first().click();

    const champ = page.getByLabel(/Inscrivez votre saturation en oxygène/i);
    await expect(champ).toBeVisible();
    await champ.fill('95');

    await page.getByRole('button', { name: 'Envoyer', exact: true }).click();

    await expect(page.getByText('Merci, votre mesure est transmise.')).toBeVisible();
  });

  test("n'autorise pas l'envoi tant qu'aucune valeur n'est saisie", async ({ page }) => {
    await page.getByRole('button', { name: 'Saisir ma mesure' }).first().click();

    await expect(page.getByRole('button', { name: 'Envoyer', exact: true })).toBeDisabled();
  });

  test('présente le message du serveur lorsque la valeur est refusée', async ({ page }) => {
    await simulerLApi(page, { ecritureEnEchec: true });
    await page.reload();

    await page.getByRole('button', { name: 'Saisir ma mesure' }).first().click();
    await page.getByLabel(/Inscrivez votre/i).fill('999');
    await page.getByRole('button', { name: 'Envoyer', exact: true }).click();

    await expect(page.getByText("Cette valeur n'est pas recevable pour cette mesure.")).toBeVisible();
  });

  test('répond au questionnaire par de grands choix cliquables', async ({ page }) => {
    await page.getByRole('button', { name: 'Répondre aux questions' }).click();

    await expect(page.getByRole('group', { name: /essoufflement/i })).toBeVisible();

    await page.getByRole('radio', { name: 'Un peu plus' }).check();
    await page.getByRole('radio', { name: 'Non' }).check();
    await page.getByRole('button', { name: 'Envoyer mes réponses' }).click();

    await expect(page.getByText('Merci, vos réponses sont transmises.')).toBeVisible();
  });

  test('félicite sobrement lorsque tout est fait', async ({ page }) => {
    await simulerLApi(page, { espace: DONNEES.espaceTermine });
    await page.reload();

    await expect(page.getByText("Vous n'avez rien à faire pour le moment.")).toBeVisible();
    await expect(page.getByRole('button', { name: 'Saisir ma mesure' })).toHaveCount(0);
  });

  test('rappelle la conduite en cas d’urgence', async ({ page }) => {
    await expect(page.getByText(/composez le/i)).toContainText('911');
  });

  test('ne présente pas la navigation professionnelle', async ({ page }) => {
    await expect(page.getByRole('navigation', { name: 'Navigation principale' })).toHaveCount(0);
  });

  test('offre des cibles d’au moins 44 pixels de haut', async ({ page }) => {
    const bouton = page.getByRole('button', { name: 'Saisir ma mesure' }).first();
    await expect(bouton).toBeVisible();
    const boite = await bouton.boundingBox();

    expect(boite?.height ?? 0).toBeGreaterThanOrEqual(44);
  });

  test("lit le texte d'une fiche remise, sans changer d'écran", async ({ page }) => {
    const fiche = page.locator('li.fiche').filter({ hasText: 'Bien mesurer sa saturation' });
    await expect(fiche).toBeVisible();

    // Avant correction, seuls le titre et le résumé étaient rendus : la plateforme remettait un
    // enseignement que personne ne pouvait ouvrir, et demandait d'en accuser réception.
    await expect(fiche).not.toContainText("Posez l'oxymètre");

    await fiche.locator('button.fiche__bascule').click();
    await expect(fiche).toContainText("Posez l'oxymètre sur l'index ou le majeur");
  });

  test('la fiche dépliée ne déborde pas sur un téléphone', async ({ page }) => {
    await page.setViewportSize({ width: 390, height: 844 });
    await page.locator('li.fiche').first().locator('button.fiche__bascule').click();

    // Un texte long est ce qui déborde le plus facilement : le mesurer replié ne prouverait rien.
    await verifierAucunDebordement(page, "Espace de l'usager — fiche dépliée");
  });

  /*
   * Un contrôle d'accessibilité par état, plutôt que trois dans un même scénario.
   *
   * Un état non contrôlé est un état non conforme jusqu'à preuve du contraire — d'où les trois.
   * Mais les enchaîner faisait dépasser le délai du scénario dès que la machine était chargée, et
   * l'échec ne disait alors pas lequel des trois avait tardé.
   */
  test("respecte l'accessibilité WCAG 2.1 AA, au repos", async ({ page }) => {
    await verifierLAccessibilite(page, "Espace de l'usager");
  });

  test("respecte l'accessibilité WCAG 2.1 AA, questionnaire ouvert", async ({ page }) => {
    await page.getByRole('button', { name: 'Répondre aux questions' }).click();
    await verifierLAccessibilite(page, "Espace de l'usager — questionnaire");
  });

  test("respecte l'accessibilité WCAG 2.1 AA, fiche dépliée", async ({ page }) => {
    await page.locator('li.fiche').first().locator('button.fiche__bascule').click();
    await verifierLAccessibilite(page, "Espace de l'usager — fiche dépliée");
  });
});
