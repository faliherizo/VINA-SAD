import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';

import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import donnees from './donnees/exigences-du-devis.json' with { type: 'json' };

/**
 * Tests bout en bout des 70 exigences fonctionnelles du Devis (sections 1 à 12), pilotés par les données de
 * `donnees/exigences-du-devis.json`; les cas sont décrits dans `cas-des-exigences-du-devis.md`.
 *
 * <p>Pour chaque critère : chaque écran qui le porte s'ouvre pour le compte habilité, affiche son titre et ses preuves,
 * en français et sans violation d'accessibilité; chaque compte non habilité en est tenu à l'écart. Un critère partiel
 * le dit dans le titre de son essai : la matrice nomme ce qui reste.
 */
type Statut = 'implementee' | 'partielle';

interface Verification {
  readonly compte: string;
  readonly chemin: string;
  readonly titre: string;
  /**
   * La vue ou l'onglet que l'adresse ouvre, marqué courant (`aria-current="page"`) : depuis la refonte (ADR-0181),
   * plusieurs écrans sont des vues d'une page qui porte le titre de niveau 1 — les demandes, les services rendus —, et
   * l'espace d'un usager titre de son nom les onglets qu'il héberge.
   */
  readonly vue?: string;
  /** Le titre de niveau 2 de l'écran hébergé, quand le niveau 1 est celui de la page qui l'héberge. */
  readonly section?: string;
  readonly textes?: readonly string[];
}

interface ExigenceDuDevis {
  readonly id: string;
  readonly titre: string;
  readonly statut: Statut;
  readonly critere: string;
  readonly verifications: readonly Verification[];
  readonly refus?: readonly { readonly compte: string; readonly chemin: string }[];
}

const EXIGENCES = donnees.exigences as readonly ExigenceDuDevis[];

const MATRICE = resolve(__dirname, '../../../../docs/XX977349-261102/analyse/01_analyse/10_exigences_du_devis.md');

const SYMBOLES: Record<string, Statut> = { '✅': 'implementee', '🟡': 'partielle' };

test('chaque exigence fonctionnelle du Devis a un cas, au même statut que dans la matrice', () => {
  const statuts = new Map<string, string>();
  for (const ligne of readFileSync(MATRICE, 'utf-8').split('\n')) {
    const colonnes = ligne.split('|').map((colonne) => colonne.trim());
    const id = colonnes[1] ?? '';
    const section = Number(id.split('.')[0]);
    // La première ligne d'un critère fait foi : la matrice en reprend certains plus bas, dans ses récapitulatifs.
    if (/^\d+\.\d+$/.test(id) && section <= 12 && !statuts.has(id)) {
      statuts.set(id, colonnes[4] ?? '');
    }
  }

  expect(statuts.size, 'critères fonctionnels trouvés dans la matrice').toBe(70);
  expect(EXIGENCES.map((exigence) => exigence.id).sort()).toEqual([...statuts.keys()].sort());
  for (const exigence of EXIGENCES) {
    const symbole = Object.keys(SYMBOLES).find((cle) => (statuts.get(exigence.id) ?? '').startsWith(cle));
    expect(symbole && SYMBOLES[symbole], `${exigence.id} : statut de la matrice`).toBe(exigence.statut);
    expect(exigence.verifications.length, `${exigence.id} : au moins un écran le prouve`).toBeGreaterThan(0);
  }
});

for (const exigence of EXIGENCES) {
  const etat = exigence.statut === 'partielle' ? 'partiel — voir la matrice' : 'conforme';
  test.describe(`Devis ${exigence.id} — ${exigence.titre} [${etat}]`, () => {
    for (const verification of exigence.verifications) {
      test(`« ${verification.compte} » ouvre ${verification.chemin}`, async ({ page }) => {
        await seConnecter(page, verification.compte as NomDeCompte);
        await simulerLApi(page);
        await page.goto(verification.chemin);

        await expect(page.getByRole('heading', { level: 1, name: verification.titre })).toBeVisible();
        if (verification.vue !== undefined) {
          await expect(page.getByRole('main').getByRole('link', { name: verification.vue, exact: true }))
            .toHaveAttribute('aria-current', 'page');
        }
        if (verification.section !== undefined) {
          await expect(page.getByRole('heading', { level: 2, name: verification.section, exact: true })).toBeVisible();
        }
        for (const texte of verification.textes ?? []) {
          await expect(page.getByText(texte, { exact: false }).first()).toBeVisible();
        }
        await expect(page.locator('html')).toHaveAttribute('lang', /^fr/);
        await verifierLAccessibilite(page, `Devis ${exigence.id} — ${verification.chemin}`);
      });
    }

    for (const refus of exigence.refus ?? []) {
      test(`« ${refus.compte} » n'ouvre pas ${refus.chemin}`, async ({ page }) => {
        await seConnecter(page, refus.compte as NomDeCompte);
        await simulerLApi(page);
        await page.goto(refus.chemin);

        await expect(page).not.toHaveURL(new RegExp(`${refus.chemin.replace(/\//g, '\\/')}$`));
      });
    }
  });
}
