import { expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { NomDeCompte, seConnecter } from '../librairie/connexion';
import donnees from './donnees/exigences-fonctionnelles.json' with { type: 'json' };

/**
 * Tests bout en bout des exigences fonctionnelles, pilotés par les données.
 *
 * <p>Chaque exigence de `donnees/exigences-fonctionnelles.json` produit ses tests :
 *
 * <ul>
 *   <li><strong>implémentée ou partielle</strong> — chaque écran qui la porte s'ouvre pour le compte
 *       habilité, affiche ce qui la prouve, et ne présente aucune violation d'accessibilité;</li>
 *   <li><strong>refus</strong> — les comptes non habilités n'y entrent pas;</li>
 *   <li><strong>manquante</strong> — un test `fixme` porte son critère d'acceptation. Il reste
 *       visible au rapport, et sa marque ne peut être retirée qu'en livrant la fonction;</li>
 *   <li><strong>hors logiciel</strong> — consignée, sans test : la preuve est un livrable.</li>
 * </ul>
 *
 * <p>Le statut vient de la matrice de traçabilité; un écart entre la matrice et ces données est
 * détecté par le test de cohérence de `coherence.spec.ts`.
 */
export type Statut = 'implementee' | 'partielle' | 'manquante' | 'hors-logiciel';

export interface Verification {
  readonly compte: string;
  readonly chemin: string;
  readonly titre: string;
  /**
   * La vue ou l'onglet que l'adresse ouvre, marqué courant (`aria-current="page"`) : depuis la refonte (ADR-0181),
   * plusieurs écrans sont des vues d'une page qui porte le titre de niveau 1, et l'espace d'un usager titre de son nom
   * les onglets qu'il héberge.
   */
  readonly vue?: string;
  /** Le titre de niveau 2 de l'écran hébergé, quand le niveau 1 est celui de la page qui l'héberge. */
  readonly section?: string;
  readonly textes?: readonly string[];
}

export interface Exigence {
  readonly id: string;
  readonly titre: string;
  readonly statut: Statut;
  readonly story: string;
  readonly critere: string;
  readonly verifications?: readonly Verification[];
  readonly refus?: readonly { readonly compte: string; readonly chemin: string }[];
}

export const EXIGENCES: readonly Exigence[] = donnees.exigences as readonly Exigence[];

export function exigencesDeLaFamille(prefixe: string): readonly Exigence[] {
  return EXIGENCES.filter((exigence) => exigence.id.startsWith(prefixe));
}

export function declarerLesTests(prefixe: string): void {
  for (const exigence of exigencesDeLaFamille(prefixe)) {
    test.describe(`${exigence.id} — ${exigence.titre} [${exigence.statut}, ${exigence.story}]`, () => {
      if (exigence.statut === 'manquante') {
        test.fixme(`critère : ${exigence.critere}`, async () => {
          // Fonction non livrée : voir la story indiquée. Retirer « fixme » en la livrant.
        });
        return;
      }
      if (exigence.statut === 'hors-logiciel') {
        test.skip(`hors logiciel : ${exigence.critere}`, async () => undefined);
        return;
      }

      for (const verification of exigence.verifications ?? []) {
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
          await verifierLAccessibilite(page, `${exigence.id} — ${verification.chemin}`);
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
}
