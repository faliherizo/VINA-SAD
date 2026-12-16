import { Locator, Page, expect } from '@playwright/test';

import { enCoulisses } from '../moteur/coulisses';
import { Scene } from '../moteur/scene';
import { aujourdhui } from './dates';
import { ecrireParLApi } from './ecriture';
import { EQUIPE_DU_FILM_ID, INTERVENANTE, annuler, lire } from './planification';
import { valeur } from './routes';
import { SOPHIE } from './usagere';

/** Les services rendus du jour : la file des écarts à l'écran, et les visites qui la nourrissent, hors champ. */

const SERVICES = '/api/services-rendus';

interface Valeur { readonly id: string; readonly libelle: string }
interface OccurrenceARendre {
  readonly serviceRendu: { readonly identifiant: string } | null;
  readonly service: Valeur;
  readonly choix: { readonly statuts: readonly (Valeur & { readonly nature: string })[]; readonly motifs: readonly Valeur[] };
}
interface LigneDEcart { readonly ecarts: readonly { readonly libelle: string }[] }

const aHeure = (heure: string): string => `${aujourdhui()}T${heure}`;

interface Moment { readonly jour: string; readonly de: string; readonly a: string }

/**
 * Une visite d'aujourd'hui, assignée à l'intervenante. Un service ne se confirme qu'une fois rendu, et l'API ne
 * planifie pas dans le passé : la fenêtre s'ouvre à minuit et se referme tôt.
 */
export const planifierLaVisiteDuJour = (page: Page, lieu: string): Promise<string> =>
  planifierUneVisiteAssignee(page, lieu, { jour: aujourdhui(), de: '00:00', a: '00:45' });

export async function planifierUneVisiteAssignee(page: Page, lieu: string, { jour, de, a }: Moment): Promise<string> {
  const { occurrences } = await ecrireParLApi(page, '/api/planification/interventions', {
    equipe: EQUIPE_DU_FILM_ID, usager: SOPHIE, lieu, premierJour: jour,
    service: await valeur(page, 'service-offert', 'SOINS_INFIRMIERS'),
    mode: await valeur(page, 'mode-d-intervention', 'VISITE_A_DOMICILE'),
    priorite: await valeur(page, 'priorite-d-intervention', 'REGULIERE'),
    dureeMinutes: 30, fenetreDebut: de, fenetreFin: a,
    recurrence: null, competences: [], demande: null, plan: null,
  }) as { occurrences: readonly { identifiant: string }[] };
  const identifiant = occurrences[0]!.identifiant;
  await ecrireParLApi(page, `/api/planification/occurrences/${identifiant}/assignation`, {
    intervenants: [INTERVENANTE], toutesLesOccurrencesAVenir: false,
    motifDAcceptation: 'Préparation du film de démonstration', derogation: false,
  });
  return identifiant;
}

/** Une visite annulée aujourd'hui : le suivi a ainsi au moins une intervention à retenir sous cet état. */
export async function laisserUneVisiteAnnulee(page: Page, lieu: string): Promise<void> {
  const identifiant = await planifierLaVisiteDuJour(page, lieu);
  await annuler(page, [{ identifiant, debut: '', lieu, statut: 'PREVUE', participants: [] }]);
}

interface Constat { readonly nature: string; readonly motif: string | null; readonly lieu: string }

/** L'intervenante constate le service sous son compte, comme à l'acte 5; rend le service et son constat. */
async function confirmer(occurrence: string, { nature, motif, lieu }: Constat): Promise<void> {
  await enCoulisses('intervenante', async ({ lire: lireEnCoulisses, ecrire }) => {
    const adresse = `${SERVICES}/occurrences/${occurrence}`;
    const { choix, service } = await lireEnCoulisses<OccurrenceARendre>(adresse);
    const constat = {
      mode: 'PAR_L_INTERVENANT', provenance: null, statut: choix.statuts.find((un) => un.nature === nature)!.id, service: service.id,
      debut: aHeure('00:00'), fin: aHeure('00:30'), dureeMinutes: 30, lieu, taches: [],
      motif: choix.motifs.find((un) => un.libelle === motif)?.id ?? null, precision: null,
    };
    const { serviceRendu } = await ecrire<OccurrenceARendre>(adresse, constat);
    if (nature !== 'REALISE') return;
    await ecrire(`${SERVICES}/${serviceRendu!.identifiant}/corrections`, {
      constat: { ...constat, fin: aHeure('00:40'), dureeMinutes: 40 }, motif: 'Fin de visite notée trop tôt',
    });
  });
}

/** L'écart et la correction que l'intervenante laisse à l'acte 5; recréés sous son compte s'ils manquent. */
export async function exigerLesServicesDeLIntervenante(scene: Scene): Promise<void> {
  const { page } = scene;
  const { lignes } = await lire<{ lignes: readonly LigneDEcart[] }>(page, `${SERVICES}/ecarts?du=${aujourdhui()}&au=${aujourdhui()}`);
  if (!lignes.some(({ ecarts }) => ecarts.some(({ libelle }) => libelle === scene.donnee('ecart')))) {
    const lieu = scene.suffixe('Visite écourtée');
    await confirmer(await planifierLaVisiteDuJour(page, lieu), { nature: 'PARTIELLEMENT_REALISE', motif: scene.donnee('motif'), lieu });
  }
  if ((await lire<readonly unknown[]>(page, `${SERVICES}/corrections`)).length > 0) return;
  const lieu = scene.suffixe('Visite à corriger');
  await confirmer(await planifierLaVisiteDuJour(page, lieu), { nature: 'REALISE', motif: null, lieu });
}

// ————— À l'écran —————

const carteDesEcarts = (page: Page): Locator => page.getByRole('form', { name: /[Ff]iltrer/ });

/** La file des écarts sur une période. Le premier chargement pose la sienne : la saisir avant l'écraserait. */
export async function afficherLaPeriode(scene: Scene, du: string, au: string): Promise<void> {
  const { page } = scene;
  await expect(page.getByRole('status').filter({ hasText: /Du \d{4}-\d{2}-\d{2} au / }).first()).toBeVisible();
  await scene.fixer(page.getByLabel('Du', { exact: true }), du);
  await scene.fixer(page.getByLabel('Au', { exact: true }), au);
  await scene.cliquer(carteDesEcarts(page).getByRole('button', { name: 'Afficher' }));
}

export const ecarts = (page: Page): Locator =>
  page.getByRole('table', { name: `Occurrences en écart du ${aujourdhui()} au ${aujourdhui()}` });

export const correctionsAApprouver = (page: Page): Locator => page.getByRole('region', { name: 'Corrections à approuver' });
