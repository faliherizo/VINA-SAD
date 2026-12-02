import { Page } from '@playwright/test';

import donnees from '../donnees/travaux-planifies.json' with { type: 'json' };

/**
 * Doublure des travaux planifiés (Devis 14.8, 17.1; US-586) — un état propre à la page, que les gestes modifient :
 * une fenêtre annoncée s'ajoute à la liste, une annulation la marque annulée, les exclusions du mois se recalculent.
 *
 * <p>Les refus suivent les règles du domaine, réduites à ce que l'écran doit montrer : un avis trop tardif (le début
 * tombe avant 42 jours civils en production, 28 en test et formation — l'équivalent arrondi de 30 et 20 jours
 * ouvrables), et une fenêtre exclue qui porterait le mois au-delà de 240 minutes. Les données : `donnees/travaux-planifies.json`.
 */

type Fenetre = (typeof donnees.vue.fenetres)[number];

interface Annonce {
  environnement: string;
  debut: string;
  fin: string;
  touteLaPlateforme: boolean;
  etablissements: string[];
  motif: string;
  motifEnAnglais: string | null;
  urgente: boolean;
  exclueDuCalcul: boolean;
}

const JOUR = 86_400_000;
const PREAVIS_EN_JOURS_CIVILS: Readonly<Record<string, number>> = { PRODUCTION: 42, ESSAI_ET_FORMATION: 28 };

function minutes(debut: string, fin: string): number {
  return Math.round((Date.parse(fin) - Date.parse(debut)) / 60_000);
}

/** Le mois civil d'un instant, en UTC : la doublure n'a pas le fuseau de la plateforme, l'écran ne le montre pas. */
function moisDe(instant: string): string {
  return instant.slice(0, 7);
}

function exclues(fenetres: readonly Fenetre[], environnement: string, mois: string): Fenetre[] {
  return fenetres.filter((fenetre) => fenetre.etat === 'PLANIFIEE' && fenetre.exclueDuCalcul
    && fenetre.environnement === environnement && moisDe(fenetre.debut) === mois);
}

export async function simulerLesTravauxPlanifies(page: Page): Promise<void> {
  const fenetres: Fenetre[] = structuredClone(donnees.vue.fenetres);
  let sequence = 0;

  await page.route('**/api/exploitation/travaux-planifies', async (route) => {
    if (route.request().method() !== 'POST') {
      await route.fulfill({ json: { fenetres, regles: donnees.vue.regles } });
      return;
    }
    const annonce = route.request().postDataJSON() as Annonce;
    const preavis = PREAVIS_EN_JOURS_CIVILS[annonce.environnement] ?? 42;
    if (!annonce.urgente && Date.parse(annonce.debut) < Date.now() + preavis * JOUR) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: donnees.refusPreavis });
      return;
    }
    const duree = minutes(annonce.debut, annonce.fin);
    const dejaExclues = exclues(fenetres, annonce.environnement, moisDe(annonce.debut))
      .reduce((total, fenetre) => total + fenetre.dureeEnMinutes, 0);
    if (annonce.exclueDuCalcul && dejaExclues + duree > donnees.vue.regles.plafondMensuelEnMinutes) {
      await route.fulfill({ status: 422, contentType: 'application/problem+json', json: donnees.refusPlafond });
      return;
    }
    sequence += 1;
    const fenetre: Fenetre = {
      ...annonce,
      identifiant: `5b0b6c1e-0f6a-4d3e-9a51-2c1d8e7f1${String(sequence).padStart(3, '0')}`,
      dureeEnMinutes: duree,
      etat: 'PLANIFIEE',
      annonceePar: 'exploitation',
      annonceeA: new Date().toISOString(),
      annuleePar: null,
      annuleeA: null,
      avis: donnees.avisDUneAnnonce,
    } as Fenetre;
    fenetres.unshift(fenetre);
    await route.fulfill({ status: 201, json: fenetre });
  });

  await page.route('**/api/exploitation/travaux-planifies/*/annulation', async (route) => {
    const identifiant = new URL(route.request().url()).pathname.split('/').at(-2);
    const rang = fenetres.findIndex((fenetre) => fenetre.identifiant === identifiant);
    if (rang < 0) {
      await route.fulfill({ status: 404, contentType: 'application/problem+json', json: { title: 'Introuvable', status: 404 } });
      return;
    }
    const annulee = { ...fenetres[rang]!, etat: 'ANNULEE', annuleePar: 'exploitation', annuleeA: new Date().toISOString() } as Fenetre;
    fenetres[rang] = annulee;
    await route.fulfill({ json: annulee });
  });

  await page.route('**/api/exploitation/travaux-planifies/exclusions?**', async (route) => {
    const parametres = new URL(route.request().url()).searchParams;
    const environnement = parametres.get('environnement') ?? 'PRODUCTION';
    const mois = parametres.get('mois') ?? '';
    const retenues = exclues(fenetres, environnement, mois);
    await route.fulfill({
      json: {
        environnement,
        mois,
        minutesExclues: retenues.reduce((total, fenetre) => total + fenetre.dureeEnMinutes, 0),
        plafondEnMinutes: donnees.vue.regles.plafondMensuelEnMinutes,
        fenetres: retenues.map(({ identifiant, debut, fin, dureeEnMinutes }) => ({
          identifiant, debut, fin, minutesDansLeMois: dureeEnMinutes,
        })),
      },
    });
  });

  // Le bandeau : aucune fenêtre par défaut, pour ne rien ajouter aux autres écrans; un scénario la déclare.
  await page.route('**/api/travaux-annonces', async (route) => {
    await route.fulfill({ json: [] });
  });
}
