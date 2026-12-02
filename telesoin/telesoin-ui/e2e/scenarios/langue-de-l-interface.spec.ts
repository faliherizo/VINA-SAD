import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter, seDeconnecter } from '../librairie/connexion';
import DONNEES from '../donnees/langue-de-l-interface.json' with { type: 'json' };
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Critère 1.2 du Devis (ADR-0108, US-460) : la personne choisit l'anglais dans l'en-tête; la coquille et les
 * écrans passés aux clés s'affichent en anglais, la page annonce sa langue (WCAG 3.1.1) et le contenu d'un
 * écran encore rédigé en français annonce le français (3.1.2); le choix survit au rechargement; une clé que
 * l'anglais ne traduit pas s'affiche en français.
 *
 * <p>Chaque état est éprouvé : axe-core sans violation (SGQRI 008 3.0 / WCAG 2.2 AA), aucun débordement ni
 * recouvrement, cibles d'au moins 24 px, aux quatre largeurs.
 */

const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

async function ouvrir(page: Page, chemin: string, compte: 'pilote' | 'partenaire' = 'pilote'): Promise<void> {
  await seConnecter(page, compte);
  await simulerLApi(page);
  await page.goto(chemin);
}

async function fermerLesMessages(page: Page): Promise<void> {
  const fermer = page.getByRole('button', { name: /^(Fermer le message|Close the message)$/ });
  for (let essai = 0; essai < 10 && (await fermer.count()) > 0; essai++) {
    await fermer.first().click({ timeout: 3000 }).catch(() => undefined);
  }
  await expect(fermer).toHaveCount(0);
}

async function verifierLEtat(page: Page, ecran: string): Promise<void> {
  await fermerLesMessages(page);
  await verifierLAccessibilite(page, ecran);
  for (const { nom, largeur, hauteur } of LARGEURS) {
    await page.setViewportSize({ width: largeur, height: hauteur });
    await verifierAucunDebordement(page, `${ecran} — ${nom}`);
    await verifierAucunRecouvrementGeneral(page, `${ecran} — ${nom}`);
    await verifierAucunTexteRecouvert(page, `${ecran} — ${nom}`);
    await verifierLesCibles(page, `${ecran} — ${nom}`, 24);
  }
  await page.setViewportSize({ width: 1280, height: 800 });
}

async function langueDeLaPage(page: Page): Promise<string | null> {
  return page.locator('html').getAttribute('lang');
}

test.describe('Langue de l’interface (critère 1.2, US-460)', () => {
  test('passe à l’anglais : coquille et écrans traduits en anglais, page annoncée en anglais, choix retenu', async ({ page }) => {
    test.slow();
    await ouvrir(page, '/services-rendus');
    await expect(page.getByRole('heading', { level: 1, name: 'Services rendus' })).toBeVisible();
    const versLAnglais = page.getByRole('button', { name: 'English', exact: true });
    await expect(versLAnglais).toHaveAttribute('lang', 'en');
    expect(await langueDeLaPage(page)).toBe('fr');
    await verifierLEtat(page, 'Langue — services rendus en français');

    await versLAnglais.click();
    await expect(page.getByRole('heading', { level: 1, name: 'Services rendered' })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
    await expect(page.getByRole('navigation', { name: 'Main navigation' })).toBeVisible();
    // Depuis US-577, les corrections à approuver sont une vue de la page, nommée dans sa navigation.
    await expect(page.getByRole('heading', { level: 2, name: 'Gap queue' })).toBeVisible();
    await expect(page.getByRole('navigation', { name: 'Views of the Services rendered page' })
      .getByRole('link', { name: /^Corrections to approve/ })).toBeVisible();
    await expect(page.getByRole('button', { name: 'Show', exact: true })).toBeVisible();
    const versLeFrancais = page.getByRole('button', { name: 'Français', exact: true });
    await expect(versLeFrancais).toHaveAttribute('lang', 'fr');
    await verifierLEtat(page, 'Langue — services rendus en anglais');

    await page.goto('/demandes');
    await expect(page.getByRole('heading', { level: 1, name: 'Service requests' })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
    await expect(page.getByRole('button', { name: /^All \(\d+\)$/ })).toBeVisible();
    await verifierLEtat(page, 'Langue — demandes en anglais');

    await page.getByRole('button', { name: 'Receive a request' }).first().click();
    await expect(page.getByLabel('Requested service')).toBeVisible();
    await verifierLEtat(page, 'Langue — réception d’une demande en anglais');
  });

  test('un contenu rédigé en français annonce le français dans un écran anglais; retour au français (US-489)', async ({ page }) => {
    test.slow();
    await ouvrir(page, '/nouveautes');
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
    await expect(page.locator('.note__titre[lang="fr"]').first()).toBeVisible();
    await expect(page.getByRole('navigation', { name: 'Main navigation' })).toBeVisible();
    await verifierLEtat(page, 'Langue — contenu français dans un écran anglais');

    await page.reload();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.getByRole('button', { name: 'Français', exact: true })).toBeVisible();

    await page.getByRole('button', { name: 'Français', exact: true }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
    await expect(page.getByRole('navigation', { name: 'Navigation principale' })).toBeVisible();
    await expect(page.getByRole('button', { name: 'English', exact: true })).toBeVisible();
  });

  test('le portail partenaire en anglais : orientations, mandats et réponse; les panneaux intégrés aussi', async ({ page }) => {
    test.slow();
    await ouvrir(page, '/portail-partenaire', 'partenaire');
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page.getByRole('heading', { level: 1, name: /^Partner portal/ })).toBeVisible();
    await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
    await expect(page.getByRole('list', { name: 'Referred requests' })).toContainText('Gagnon, Paul');
    await expect(page.getByRole('list', { name: 'My mandates' })).toBeVisible();
    await expect(page.locator('ts-pieces-partagees')).toHaveAttribute('lang', 'en');
    await verifierLEtat(page, 'Langue — portail partenaire en anglais');

    await page.getByRole('button', { name: 'Decline the request for Gagnon, Paul' }).click();
    await expect(page.getByLabel('Reason for declining')).toBeVisible();
    await verifierLEtat(page, 'Langue — refus ouvert au portail, en anglais');
    await page.getByRole('button', { name: 'Cancel', exact: true }).click();

    await page.getByRole('button', { name: 'Accept the request for Gagnon, Paul' }).click();
    await expect(page.getByText('Request accepted: a mandate is entrusted to you.').first()).toBeVisible();
  });

  for (const [chemin, titre] of [
    ['/agenda', 'Calendar'],
    ['/routes', 'Team routes'],
    ['/taches', 'Follow-up tasks'],
    ['/registre-usagers', 'Patients'],
  ] as const) {
    test(`CE-10 — ${chemin} se lit et s’annonce en anglais`, async ({ page }) => {
      test.slow();
      await ouvrir(page, chemin);
      await page.getByRole('button', { name: 'English', exact: true }).click();
      await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
      await expect(page.getByRole('heading', { level: 1, name: titre })).toBeVisible();
      await verifierLEtat(page, `Langue — ${chemin} en anglais`);
    });
  }

  test('CE-12 — titre d’onglet et message réseau en anglais; le refus du serveur annonce le français', async ({ page }) => {
    test.slow();
    await ouvrir(page, '/charge-de-travail');
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page).toHaveTitle('Workload — VINA TÉLÉSOIN');
    const refus = 'Cette équipe relève d’un autre établissement.';
    await page.route('**/api/**', (route) =>
      route.request().url().includes('charge') ? route.fulfill({ status: 422, json: { detail: refus } }) : route.fallback(),
    );
    await page.locator('main form').first().evaluate((formulaire: HTMLFormElement) => formulaire.requestSubmit());
    const message = page.getByRole('region', { name: 'Messages' });
    await expect(message.locator('strong', { hasText: 'Operation refused' }).first()).toHaveAttribute('lang', 'en');
    await expect(message.locator('span', { hasText: refus }).first()).toHaveAttribute('lang', 'fr');
    await expect(page.locator('main [role="alert"]', { hasText: refus })).toHaveAttribute('lang', 'fr');
    await verifierLAccessibilite(page, 'Langue — refus du serveur dans une page anglaise');
  });

  test('CE-12 — le message d’une garde annonce la langue dans laquelle il est écrit', async ({ page }) => {
    await ouvrir(page, '/accueil', 'partenaire');
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await page.goto('/agenda');
    // La page vient d'être rechargée : le message est composé avant ou après l'arrivée des libellés anglais.
    const message = page.locator('strong', { hasText: /^(Screen not accessible|Écran non accessible)$/ }).first();
    await expect(message).toBeVisible();
    const attendue = (await message.textContent())?.startsWith('Screen') ? 'en' : 'fr';
    await expect(message).toHaveAttribute('lang', attendue);
  });

  test('une clé que l’anglais ne rend pas s’affiche en français, le reste en anglais', async ({ page }) => {
    // Le partenaire garde l'accueil commun (« Bonjour ») : le pilotage ouvre, depuis US-573, son tableau de coordination.
    await ouvrir(page, '/accueil', 'partenaire');
    // Un serveur plus ancien que l'interface : il ne connaît pas encore la clé du titre de l'accueil.
    await page.route('**/api/interface/libelles', (route) =>
      route.fulfill({
        json: (route.request().headers()['accept-language'] ?? '').startsWith('en')
          ? { 'coquille.navigation.principale': 'Main navigation', 'ecran.accueil.espaces': 'Your workspaces' }
          : {},
      }),
    );
    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.getByRole('heading', { level: 1, name: 'Bonjour' })).toBeVisible();
    await expect(page.getByRole('navigation', { name: 'Your workspaces' })).toBeVisible();
    await verifierLEtat(page, 'Langue — accueil avec repli français');
  });

  /* Cas : scenarios/langue-de-l-interface.cas.md; données : donnees/langue-de-l-interface.json. */
  test('CE-13 — l’écran de connexion en anglais, avant toute session (US-484)', async ({ page }) => {
    test.slow();
    await seDeconnecter(page);
    await simulerLApi(page);
    await page.goto('/connexion');
    await expect(page.getByRole('heading', { name: DONNEES.connexion.titreFrancais })).toBeVisible();
    const versLAnglais = page.getByRole('button', { name: DONNEES.connexion.boutonVersLAnglais, exact: true });
    await expect(versLAnglais).toHaveAttribute('lang', 'en');
    await verifierLEtat(page, 'Langue — connexion en français');

    await versLAnglais.click();
    await expect(page.getByLabel(DONNEES.connexion.identifiantAnglais)).toBeVisible();
    await expect(page.getByRole('button', { name: DONNEES.connexion.connexionAnglaise, exact: true })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.locator('ts-connexion')).toHaveAttribute('lang', 'en');
    await page.getByText(DONNEES.connexion.comptesDeDemonstrationAnglais).click();
    await expect(page.getByText(DONNEES.connexion.metierAnglais)).toBeVisible();
    await verifierLEtat(page, 'Langue — connexion en anglais, comptes ouverts');

    await page.getByRole('button', { name: DONNEES.connexion.boutonVersLeFrancais, exact: true }).click();
    await expect(page.locator('html')).toHaveAttribute('lang', 'fr');
    await expect(page.getByLabel('Identifiant')).toBeVisible();
  });

  test('CE-14 — la langue choisie dans « Mon compte » est retenue au profil (US-483)', async ({ page }) => {
    test.slow();
    await ouvrir(page, '/mon-compte');
    const profil = page.getByRole('group', { name: DONNEES.profil.legendeFrancaise });
    await expect(profil).toBeVisible();
    await verifierLEtat(page, 'Langue — mon compte en français');

    const retenue = page.waitForRequest((requete) => requete.url().endsWith('/api/mon-compte/langue') && requete.method() === 'PUT');
    // ADR-0123 : la liste des métiers, déjà lue, se relit dans la nouvelle langue.
    const metiersRelus = page.waitForRequest((requete) => requete.url().endsWith('/api/referentiels/profession')
      && (requete.headers()['accept-language'] ?? '').startsWith('en'));
    await profil.getByRole('radio', { name: 'English' }).check();
    expect((await retenue).postDataJSON()).toEqual({ langue: 'en' });
    await metiersRelus;
    await expect(page.getByRole('group', { name: DONNEES.profil.legendeAnglaise })).toBeVisible();
    await expect(page.getByRole('heading', { level: 2, name: DONNEES.profil.titreAnglais })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await verifierLEtat(page, 'Langue — mon compte en anglais');

    // Un autre poste : le navigateur ne retient rien, le profil sert l'anglais dès la connexion.
    await page.evaluate(() => localStorage.removeItem('telesoin.langue'));
    await page.reload();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await expect(page.getByRole('group', { name: DONNEES.profil.legendeAnglaise })).toBeVisible();
  });

  test('CE-16 — l’enrôlement obligatoire du second facteur suit la langue du profil (ADR-0123)', async ({ page }) => {
    test.slow();
    await ouvrir(page, '/accueil', 'pilote');
    // La personne a retenu l'anglais à son profil; ce navigateur, lui, n'a rien retenu.
    await page.route('**/api/mon-compte/langue', (route) => route.fulfill({ json: { langue: 'en', offertes: ['en', 'fr'] } }));
    await page.evaluate(() => localStorage.removeItem('telesoin.langue'));
    await page.goto('/second-facteur-requis');
    await expect(page.getByRole('heading', { name: DONNEES.enrolement.titreAnglais })).toBeVisible();
    await expect(page.locator('html')).toHaveAttribute('lang', 'en');
    await verifierLEtat(page, 'Langue — enrôlement du second facteur en anglais');
  });

  test('CE-15 — les dates suivent la langue choisie, sans rechargement (US-486)', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'intervenant');
    await simulerLApi(page);
    await page.goto(`/usagers/${DONNEES.dates.usager}/chronologie`);
    const date = page.locator('main time').first();
    await expect(date).toHaveText(new RegExp(DONNEES.dates.moisFrancais));

    await page.getByRole('button', { name: 'English', exact: true }).click();
    await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
    await expect(date).toHaveText(new RegExp(DONNEES.dates.moisAnglais));
    await verifierLEtat(page, 'Langue — dates de la chronologie en anglais');
  });

  test('CE-17 — le mode d’emploi se lit en anglais, mêmes sections, page annoncée en anglais (US-487)', async ({ page }) => {
    test.slow();
    await ouvrir(page, '/aide?ecran=%2Ftableau-bord');
    await expect(page.getByRole('heading', { level: 2, name: DONNEES.aide.titreFrancais })).toBeVisible();

    await page.getByRole('button', { name: 'English', exact: true }).click();

    await expect(page.getByRole('heading', { level: 1, name: DONNEES.aide.titreAnglais })).toBeVisible();
    await expect(page.getByRole('heading', { level: 2, name: DONNEES.aide.sectionAnglaise })).toBeVisible();
    await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
    await expect(page.locator('.ecran-courant [lang="fr"]')).toHaveCount(0);
    await expect(page.getByRole('region', { name: DONNEES.aide.ecransAnglais }).locator('details[open] summary'))
      .toContainText(DONNEES.aide.titreDeLEcranAnglais);
    await verifierLEtat(page, 'Langue — mode d’emploi en anglais');

    await page.getByRole('button', { name: 'Français', exact: true }).click();
    await expect(page.getByRole('heading', { level: 2, name: DONNEES.aide.titreFrancais })).toBeVisible();
  });

  test('CE-18 — dictionnaire de données et gouvernance de l’IA en anglais; ce que la source rédige en français s’annonce en français (US-488)', async ({ page }) => {
    test.slow();
    await seConnecter(page, 'administration');
    await simulerLApi(page);
    await page.goto('/dictionnaire-de-donnees');
    await page.getByRole('button', { name: 'English', exact: true }).click();

    await expect(page.getByRole('heading', { level: 1, name: DONNEES.dictionnaire.titreAnglais })).toBeVisible();
    await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
    await expect(page.getByText(DONNEES.dictionnaire.avisAnglais)).toBeVisible();
    await expect(page.locator('.table__signification[lang="fr"]').first()).toBeVisible();
    await verifierLEtat(page, 'Langue — dictionnaire de données en anglais');

    await page.goto('/gouvernance-ia');
    await expect(page.getByRole('heading', { level: 1, name: DONNEES.gouvernance.titreAnglais })).toBeVisible();
    await expect(page.locator('main#contenu')).toHaveAttribute('lang', 'en');
    await expect(page.locator('.rubriques dd[lang="fr"]').first()).toBeVisible();
    await verifierLEtat(page, 'Langue — gouvernance de l’IA en anglais');
  });
});
