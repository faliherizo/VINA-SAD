import { Page, Route } from '@playwright/test';

/**
 * Doublures propres aux cas du parcours de A à Z (`e2e/exigences/fonctionnelles/parcours-a-z-sections-01-a-06.md`),
 * déclarées après la doublure générale : Playwright retient l'interception la plus récente.
 */

interface Provenance {
  code: string;
  licence: string;
  libelleLicence: string;
  source: string | null;
  reference: string | null;
  droitDUsageConfirme: boolean;
  confirmePar: string | null;
  confirmeA: string | null;
  publiable: boolean;
}

const LIBELLES_DE_LICENCE: Readonly<Record<string, string>> = {
  A_ETABLIR: 'Régime à établir',
  LIBRE: 'Libre de droits ou rédigé sur place',
  SOUS_LICENCE: 'Sous licence : droit d’usage requis',
};

function codeDuQuestionnaire(route: Route): string {
  return decodeURIComponent(new URL(route.request().url()).pathname.split('/')[3] ?? '');
}

/**
 * Provenance et droit d'usage d'un instrument (critère 4.10, section 10.3 de l'avis) : la règle du serveur, telle que
 * l'écran la montre — un instrument sous licence n'est publiable qu'une fois son droit d'usage confirmé, et la
 * provenance rendue est celle du questionnaire visé (la doublure générale rend toujours celle d'un autre code).
 */
export async function simulerLaProvenanceDesQuestionnaires(page: Page): Promise<void> {
  const provenances = new Map<string, Provenance>();
  const publiable = (provenance: Provenance) => provenance.licence !== 'SOUS_LICENCE' || provenance.droitDUsageConfirme;

  await page.route('**/api/questionnaires/provenances', (route) => route.fulfill({ json: [...provenances.values()] }));

  await page.route('**/api/questionnaires/*/provenance', async (route) => {
    const code = codeDuQuestionnaire(route);
    const saisie = route.request().postDataJSON() as Record<string, string | null>;
    const licence = saisie['licence'] ?? 'A_ETABLIR';
    const provenance: Provenance = {
      code,
      licence,
      libelleLicence: LIBELLES_DE_LICENCE[licence] ?? licence,
      source: saisie['source'] ?? null,
      reference: saisie['reference'] ?? null,
      droitDUsageConfirme: false,
      confirmePar: null,
      confirmeA: null,
      publiable: false,
    };
    provenance.publiable = publiable(provenance);
    provenances.set(code, provenance);
    await route.fulfill({ json: provenance });
  });

  await page.route('**/api/questionnaires/*/provenance/droit-d-usage', async (route) => {
    const code = codeDuQuestionnaire(route);
    const provenance = provenances.get(code);
    if (!provenance) {
      await route.fulfill({
        status: 422,
        contentType: 'application/problem+json',
        json: { status: 422, title: 'Règle métier', detail: 'Déclarez la provenance avant le droit d’usage.' },
      });
      return;
    }
    const retire = route.request().method() === 'DELETE';
    Object.assign(provenance, {
      droitDUsageConfirme: !retire,
      confirmePar: retire ? null : 'pilote.clinique',
      confirmeA: retire ? null : '2026-11-24T12:00:00Z',
    });
    provenance.publiable = publiable(provenance);
    await route.fulfill({ json: provenance });
  });
}
