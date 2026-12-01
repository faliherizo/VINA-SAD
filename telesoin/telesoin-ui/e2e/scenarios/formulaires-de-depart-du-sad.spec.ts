import { Page, expect, test } from '@playwright/test';

import DONNEES from '../donnees/formulaires-de-depart-du-sad.json' with { type: 'json' };
import { verifierLAccessibilite } from '../librairie/accessibilite';
import { seConnecter } from '../librairie/connexion';
import {
  verifierAucunDebordement,
  verifierAucunRecouvrementGeneral,
  verifierAucunTexteRecouvert,
  verifierLesCibles,
} from '../librairie/mise-en-page';

/**
 * Formulaires de départ du SAD (US-566; addenda 1, Q26 et Q29; ADR-0180) : le pilotage part du formulaire
 * « Risques à domicile » ou « Équipements remis » que l'organisme tient au dossier, l'insère dans un brouillon et
 * l'ajuste. Cas : `formulaires-de-depart-du-sad.cas.md`; données : `donnees/formulaires-de-depart-du-sad.json`.
 */
const LARGEURS = [
  { nom: 'téléphone', largeur: 390, hauteur: 844 },
  { nom: 'tablette', largeur: 768, hauteur: 1024 },
  { nom: 'portable', largeur: 1280, hauteur: 800 },
  { nom: 'grand écran', largeur: 1680, hauteur: 1050 },
] as const;

const BROUILLON = DONNEES.brouillon;
const RISQUES = DONNEES.series[0];

async function verifierLEtat(page: Page, etat: string): Promise<void> {
  await verifierLAccessibilite(page, etat);
  await verifierAucunDebordement(page, etat);
  await verifierAucunRecouvrementGeneral(page, etat);
  await verifierAucunTexteRecouvert(page, etat);
  await verifierLesCibles(page, etat);
}

/** L'éditeur, son brouillon et les séries : la série insérée rejoint le brouillon relu. */
async function simulerLEditeur(page: Page): Promise<void> {
  let questions: readonly object[] = [];
  const brouillon = () => ({ ...BROUILLON, modifiePar: 'pilote.clinique', modifieA: '2026-12-01T15:00:00Z',
    destination: 'INTERVENANT', questions });
  await page.route('**/api/questionnaires/types-de-question', async (route) => {
    await route.fulfill({ json: ['OUI_NON', 'CHOIX_UNIQUE', 'CHOIX_MULTIPLE', 'NUMERIQUE', 'TEXTE', 'DATE']
      .map((code) => ({ code, libelle: code, exigeDesChoix: code.startsWith('CHOIX') })) });
  });
  await page.route('**/api/questionnaires?**', async (route) => {
    await route.fulfill({ json: { elements: [brouillon()], numeroPage: 0, taillePage: 25, total: 1 } });
  });
  await page.route('**/api/questionnaires/series', async (route) => {
    await route.fulfill({ json: DONNEES.series });
  });
  await page.route(`**/api/questionnaires/${BROUILLON.code}`, async (route) => {
    await route.fulfill({ json: brouillon() });
  });
  await page.route(`**/api/questionnaires/${BROUILLON.code}/versions`, async (route) => {
    await route.fulfill({ json: [] });
  });
  await page.route(`**/api/questionnaires/${BROUILLON.code}/series/*`, async (route) => {
    const serie = DONNEES.series.find((candidate) => route.request().url().endsWith(`/series/${candidate.code}`))!;
    questions = [...questions, ...serie.questions];
    await route.fulfill({ json: { ajoutees: serie.questions.length } });
  });
}

for (const { nom, largeur, hauteur } of LARGEURS) {
  test.describe(`Formulaires de départ du SAD — ${nom} (${largeur} px)`, () => {
    test.use({ viewport: { width: largeur, height: hauteur } });

    test.beforeEach(async ({ page }) => {
      await seConnecter(page, 'pilote');
      await simulerLEditeur(page);
    });

    test('CE-F1 et CE-F2 — partir de « Risques à domicile », puis l’insérer au brouillon', async ({ page }) => {
      await page.goto('/questionnaires');
      await page.getByRole('button', { name: new RegExp(BROUILLON.titre) }).first().click();
      const editeur = page.getByRole('region', { name: 'Édition du questionnaire' });
      await editeur.getByText("Partir d'une série clinique").click();

      for (const serie of DONNEES.series) {
        const article = editeur.getByRole('listitem').filter({ hasText: serie.titre });
        await expect(article).toContainText("Formulaire de l'intervenante");
        await expect(article.getByRole('button', { name: new RegExp(`Insérer ${serie.nombreDeQuestions} question`) }))
          .toBeVisible();
      }
      await verifierLEtat(page, `Formulaires de départ — séries dépliées (${nom})`);

      await editeur.getByRole('listitem').filter({ hasText: RISQUES.titre })
        .getByRole('button', { name: new RegExp(DONNEES.attendus.insere.replace(/[()]/g, '\\$&')) }).click();

      const libelles = editeur.getByRole('textbox', { name: "Libellé présenté à l'usager" });
      await expect(libelles).toHaveCount(RISQUES.questions.length);
      await expect(libelles.first()).toHaveValue(DONNEES.attendus.premiere);
      await expect(editeur.getByRole('textbox', { name: "Texte d'aide (facultatif)" }).nth(4))
        .toHaveValue(new RegExp(DONNEES.attendus.consigneAcces));
      await verifierLEtat(page, `Formulaires de départ — « Risques à domicile » inséré (${nom})`);
    });
  });
}
