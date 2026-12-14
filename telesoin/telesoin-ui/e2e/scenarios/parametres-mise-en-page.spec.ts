import { Page, expect, test } from '@playwright/test';

import { verifierLAccessibilite } from '../librairie/accessibilite';
import { simulerLApi } from '../librairie/api-simulee';
import { seConnecter } from '../librairie/connexion';
import { LARGEURS, verifierAucunDebordement, verifierAucuneCollision, verifierLesCibles } from '../librairie/mise-en-page';

/**
 * Administration › Paramètres (DYN-05) — mise en page (signalé le 2026-12-14 : « aligner les champs, ils sont
 * affichés de haut en bas »). Cas : `parametres-mise-en-page.cas.md`.
 *
 * <p>Dès la tablette, chaque paramètre tient sur une rangée : valeur, date d'effet et bouton « Fixer » côte à côte,
 * leurs contrôles alignés sur le même bord. Sous la tablette, l'empilement est voulu (une colonne lisible).
 */

/** Largeur à partir de laquelle un paramètre tient sur une rangée. */
const RANGEE_DES = 768;

/** Tolérance d'alignement, en pixels : les arrondis de rendu, pas un décalage visible. */
const TOLERANCE = 2;

interface Rangee {
  readonly nom: string;
  readonly valeur: DOMRect;
  readonly date: DOMRect;
  readonly bouton: DOMRect;
}

async function rangees(page: Page): Promise<Rangee[]> {
  return page.locator('form.parametre').evaluateAll((formulaires) =>
    formulaires.map((formulaire) => {
      const controles = formulaire.querySelectorAll<HTMLElement>('.ts-champ__controle');
      const boite = (element: Element | null) => (element as HTMLElement).getBoundingClientRect().toJSON() as DOMRect;
      return {
        nom: (formulaire.querySelector('label')?.textContent ?? '').trim().slice(0, 40),
        valeur: boite(controles[0]),
        date: boite(formulaire.querySelector('input[type=date]')),
        bouton: boite(formulaire.querySelector('button[type=submit]')),
      };
    }),
  );
}

test.describe('Paramètres — mise en page', () => {
  test.beforeEach(async ({ page }) => {
    await seConnecter(page, 'administration');
    await simulerLApi(page);
  });

  for (const { nom, largeur, hauteur } of LARGEURS) {
    test(`PM-1 — champs alignés, sans recouvrement ni débordement (${nom}, ${largeur} px)`, async ({ page }) => {
      await page.setViewportSize({ width: largeur, height: hauteur });
      await page.goto('/parametres');
      await expect(page.locator('form.parametre').first()).toBeVisible();
      const ecran = `Paramètres (${largeur} px)`;

      for (const rangee of await rangees(page)) {
        if (largeur >= RANGEE_DES) {
          // Une rangée : la date suit la valeur, le bouton suit la date, et les trois partagent leur bord haut.
          expect(rangee.date.left, `${rangee.nom} : date à droite de la valeur`).toBeGreaterThanOrEqual(rangee.valeur.right);
          expect(rangee.bouton.left, `${rangee.nom} : bouton à droite de la date`).toBeGreaterThanOrEqual(rangee.date.right);
          expect(Math.abs(rangee.date.top - rangee.valeur.top), `${rangee.nom} : date et valeur alignées`).toBeLessThanOrEqual(TOLERANCE);
          expect(Math.abs(rangee.bouton.top - rangee.valeur.top), `${rangee.nom} : bouton et valeur alignés`).toBeLessThanOrEqual(TOLERANCE);
        } else {
          // Une colonne : chaque contrôle sous le précédent, bord gauche commun.
          expect(rangee.date.top, `${rangee.nom} : date sous la valeur`).toBeGreaterThanOrEqual(rangee.valeur.bottom);
          expect(Math.abs(rangee.date.left - rangee.valeur.left), `${rangee.nom} : bord gauche commun`).toBeLessThanOrEqual(TOLERANCE);
        }
      }
      await verifierAucunDebordement(page, ecran);
      for (const formulaire of await page.locator('form.parametre').all()) {
        await verifierAucuneCollision(formulaire, '.ts-champ__intitule, .ts-champ__controle, .precision, button', ecran);
      }
      await verifierLesCibles(page, ecran);
      await verifierLAccessibilite(page, ecran);
    });
  }
});
