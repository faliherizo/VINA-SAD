import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import {
  LARGEURS,
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Les trois étages d'habilitation, et la cloison qui les sépare.
 *
 * <ul>
 *   <li><strong>Exploitant</strong> — inscrit les établissements. Aucune donnée de santé, dans
 *       aucun locataire.</li>
 *   <li><strong>Administration</strong> — ouvre et ferme les comptes de <em>son</em> établissement,
 *       et gère ce qui ne touche pas au soin.</li>
 *   <li><strong>Les autres</strong> — infirmière, usager, magasin… : ce que leur habilitation
 *       permet, et rien de plus.</li>
 * </ul>
 *
 * <p>Ce que ces scénarios vérifient est surtout ce qu'ils <em>refusent</em> : un étage qui verrait
 * l'étage voisin ne se remarquerait pas à l'usage — tout fonctionnerait, simplement trop.
 */
test.describe('Étages d’habilitation', () => {
  test.describe("Exploitant de la plateforme", () => {
    test('voit le registre des locataires, et peut en inscrire un', async ({ page }) => {
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);
      await page.goto('/exploitation');

      await expect(page.getByRole('heading', { name: 'Registre des établissements' })).toBeVisible();
      await expect(page.getByRole('cell', { name: 'SQ-CN', exact: true })).toBeVisible();
      await expect(page.getByRole('cell', { name: 'SQ-EST', exact: true })).toBeVisible();

      await page.getByLabel('Code').fill('SQ-MTL');
      await page.getByLabel('Nom').fill('Santé Québec — Montréal');
      await page.getByRole('button', { name: 'Inscrire' }).click();

      await expect(page.getByText(/Établissement inscrit/)).toBeVisible();
    });

    test("n'entre dans aucun locataire : ni cohorte, ni dossier, ni tâches", async ({ page }) => {
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);

      /*
       * Cela ne tient pas à une exception : les écrans cliniques exigent des rôles cliniques, que
       * ce compte ne porte pas. Il n'y a rien à contourner, parce qu'il n'y a rien à lui accorder.
       */
      for (const chemin of ['/cohorte', '/tableau-bord', '/taches']) {
        await page.goto(chemin);
        await expect(page, `« ${chemin} » ne doit pas s'ouvrir à l'exploitant`).not.toHaveURL(
          new RegExp(chemin.replace('/', '\\/')),
        );
      }
    });

    test("ouvre le premier compte d'administration d'un établissement (US-102)", async ({ page }) => {
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);
      await page.goto('/exploitation');

      const bouton = page.getByRole('button', { name: 'Administrateurs — SQ-CN' });
      await expect(bouton).toHaveAttribute('aria-expanded', 'false');
      await bouton.click();

      const titre = page.getByRole('heading', { name: 'Administration — SQ-CN' });
      await expect(titre, 'le focus suit le panneau qui vient de s’ouvrir').toBeFocused();
      await expect(bouton).toHaveAttribute('aria-expanded', 'true');
      await expect(page.getByText('admin.capitale')).toBeVisible();

      const ouvrir = page.getByRole('button', { name: 'Ouvrir le compte' });
      await page.getByLabel('Identifiant de connexion').fill('admin.deux');
      await page.getByLabel('Nom affiché').fill('Seconde administration');
      await page.getByLabel('Mot de passe provisoire').fill('court');
      await expect(ouvrir, 'moins de 12 caractères : le serveur refuserait').toBeDisabled();

      const envoi = page.waitForRequest(
        (requete) => requete.method() === 'POST' && requete.url().endsWith('/SQ-CN/administrateurs'),
      );
      await page.getByLabel('Mot de passe provisoire').fill('ProvisoireAssezLong1');
      await ouvrir.click();
      expect((await envoi).postDataJSON()).toEqual({
        identifiant: 'admin.deux',
        nomAffichage: 'Seconde administration',
        motDePasseProvisoire: 'ProvisoireAssezLong1',
      });
      await expect(page.getByText(/Compte d'administration ouvert/)).toBeVisible();
      await expect(page.getByLabel('Identifiant de connexion')).toHaveValue('');

      await page.getByRole('button', { name: /Fermer le panneau des administrateurs/ }).click();
      await expect(titre).toHaveCount(0);
      await expect(bouton, 'le focus revient au bouton qui avait ouvert le panneau').toBeFocused();
    });

    test("n'offre pas d'ouvrir un compte dans un établissement suspendu", async ({ page }) => {
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);
      await page.goto('/exploitation');

      await page.getByRole('button', { name: 'Administrateurs — SQ-EST' }).click();

      await expect(page.getByText(/Aucun compte d'administration/)).toBeVisible();
      await expect(page.getByText(/réactivez-le avant/)).toBeVisible();
      await expect(page.getByRole('button', { name: 'Ouvrir le compte' })).toHaveCount(0);
    });

    test('active et désactive les modules d’un établissement (US-104)', async ({ page }) => {
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);
      await page.goto('/exploitation');

      const bouton = page.getByRole('button', { name: 'Modules — SQ-CN' });
      await bouton.click();
      await expect(page.getByRole('heading', { name: 'Modules — SQ-CN' })).toBeFocused();
      const liste = page.getByRole('list', { name: 'Modules de SQ-CN' });
      await expect(liste.getByRole('listitem').filter({ hasText: 'Identité et accès' })).toContainText('Socle');
      await expect(liste.getByRole('listitem').filter({ hasText: 'Télésurveillance' }))
        .toContainText('Requiert : Communication : messages et appels · dossier-sante');

      // Activer : immédiat, l'état se met à jour.
      await page.getByRole('button', { name: 'Activer — education' }).click();
      await expect(page.getByText(/« education » activé pour SQ-CN/)).toBeVisible();
      await expect(page.getByRole('button', { name: 'Désactiver — education' })).toBeVisible();

      // Désactiver : confirmation, puis refus explicite du serveur quand un module le requiert.
      await page.getByRole('button', { name: 'Désactiver — usager' }).click();
      const dialogue = page.getByRole('dialog', { name: 'Désactiver un module' });
      await expect(dialogue).toContainText('Aucune donnée n\'est supprimée');
      await dialogue.getByRole('button', { name: 'Désactiver', exact: true }).click();
      await expect(page.getByText(/est requis par « telesurveillance »/)).toBeVisible();

      // Annuler la confirmation rend le focus au bouton d'origine.
      const desactiverEducation = page.getByRole('button', { name: 'Désactiver — education' });
      await desactiverEducation.click();
      await dialogue.getByRole('button', { name: 'Annuler' }).click();
      await expect(dialogue).toBeHidden();
      await expect(desactiverEducation).toBeFocused();

      await page.getByRole('button', { name: /Fermer le panneau des modules/ }).click();
      await expect(bouton).toBeFocused();
    });

    test("n'administre pas les comptes d'un établissement", async ({ page }) => {
      // Ouvrir un locataire n'est pas y entrer : les comptes d'un établissement sont à lui.
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);
      await page.goto('/administration');

      await expect(page).not.toHaveURL(/\/administration/);
    });
  });

  test.describe("Administration d'un établissement", () => {
    test('ouvre un compte pour son établissement', async ({ page }) => {
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/administration');

      await expect(page.getByRole('heading', { name: "Comptes de l'établissement" })).toBeVisible();
      await expect(page.getByRole('cell', { name: 'inf.tremblay', exact: true })).toBeVisible();

      await page.getByLabel('Identifiant de connexion').fill('nouvelle.agente');
      await page.getByLabel('Nom affiché').fill('Nouvelle agente');
      await page.getByLabel('Mot de passe initial').fill('MotDePasseAssezLong1');
      await page.getByRole('checkbox', { name: 'Inscription au suivi' }).check();
      await page.getByRole('button', { name: 'Ouvrir le compte' }).click();

      await expect(page.getByText(/Compte ouvert/)).toBeVisible();
    });

    test("ne se voit pas offrir le rôle d'exploitant de la plateforme", async ({ page }) => {
      /*
       * Le serveur le refuse de toute façon — c'est là qu'est la garantie. L'omettre de la liste
       * évite d'offrir un choix qui serait rejeté, ce que la plateforme s'interdit.
       */
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/administration');

      await expect(page.getByRole('checkbox', { name: /Exploitant/ })).toHaveCount(0);
      await expect(page.getByRole('checkbox', { name: 'Intervenant clinique' })).toBeVisible();
    });

    test("n'ouvre pas le registre des locataires", async ({ page }) => {
      await seConnecter(page, 'administration');
      await simulerLApi(page);
      await page.goto('/exploitation');

      await expect(page).not.toHaveURL(/\/exploitation/);
    });
  });

  test.describe('Les autres habilitations', () => {
    for (const compte of ['intervenant', 'pilote', 'magasinier', 'usager'] as const) {
      test(`« ${compte} » n'atteint ni le registre ni les comptes`, async ({ page }) => {
        await seConnecter(page, compte);
        await simulerLApi(page);

        for (const chemin of ['/exploitation', '/administration']) {
          await page.goto(chemin);
          await expect(page, `« ${compte} » ne doit pas ouvrir ${chemin}`).not.toHaveURL(
            new RegExp(chemin.replace('/', '\\/')),
          );
        }
      });
    }
  });

  test("respecte l'accessibilité SGQRI 008 3.0 / WCAG 2.2 AA", async ({ page }) => {
    await seConnecter(page, 'exploitation');
    await simulerLApi(page);
    await page.goto('/exploitation');
    await expect(page.getByRole('heading', { name: 'Registre des établissements' })).toBeVisible();
    await verifierLAccessibilite(page);

    // Panneau des administrateurs ouvert, formulaire affiché (US-102).
    await page.getByRole('button', { name: 'Administrateurs — SQ-CN' }).click();
    await expect(page.getByRole('heading', { name: 'Administration — SQ-CN' })).toBeVisible();
    await verifierLAccessibilite(page, 'registre — panneau des administrateurs');

    // Panneau des modules, puis dialogue de confirmation ouvert (US-104).
    await page.getByRole('button', { name: 'Modules — SQ-CN' }).click();
    await expect(page.getByRole('heading', { name: 'Modules — SQ-CN' })).toBeVisible();
    await verifierLAccessibilite(page, 'registre — panneau des modules');
    await page.getByRole('button', { name: 'Désactiver — usager' }).click();
    await expect(page.getByRole('dialog', { name: 'Désactiver un module' })).toBeVisible();
    await verifierLAccessibilite(page, 'registre — confirmation de désactivation');
    await page.keyboard.press('Escape');

    // Panneau d'un établissement suspendu : sans formulaire, avec son explication.
    await page.getByRole('button', { name: 'Administrateurs — SQ-EST' }).click();
    await expect(page.getByText(/réactivez-le avant/)).toBeVisible();
    await verifierLAccessibilite(page, 'registre — administrateurs d’un établissement suspendu');

    await seConnecter(page, 'administration');
    await page.goto('/administration');
    await expect(page.getByRole('heading', { name: "Comptes de l'établissement" })).toBeVisible();
    await verifierLAccessibilite(page);
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`panneaux administrateurs et modules sans débordement ni recouvrement — ${nom} (${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await seConnecter(page, 'exploitation');
      await simulerLApi(page);
      await page.goto('/exploitation');
      await page.getByRole('button', { name: 'Administrateurs — SQ-CN' }).click();
      await expect(page.getByRole('heading', { name: 'Administration — SQ-CN' })).toBeVisible();
      await page.getByRole('button', { name: 'Modules — SQ-CN' }).click();
      await expect(page.getByRole('heading', { name: 'Modules — SQ-CN' })).toBeVisible();

      const ecran = `panneaux des administrateurs et des modules à ${largeur} px`;
      await verifierAucunDebordement(page, ecran);
      await verifierAucunRecouvrementGeneral(page, ecran);
      await verifierAucunTexteRecouvert(page, ecran);
      await verifierLesCibles(page, ecran);
    });
  }
});
