import { expect } from '@playwright/test';

import { enCoulisses } from '../moteur/coulisses';
import { AUJOURDHUI, instantDe } from '../intervenante/communs';
import { plusTard } from '../intervenante/visites';
import { journalDuBanc, EntreeDuBanc } from './bancs';

/** Hors champ : ce qui doit être arrivé pour qu'un système externe ait quelque chose à recevoir. */

/** La personne que les systèmes sources connaissent : son identifiant I-CLSC est au jeu de démonstration (Liquibase 203). */
export const LOUISE = { identifiant: '11111111-1111-4111-8111-111111111111', nom: 'Tremblay, Louise', iclsc: 'R-77-VBH', nam: 'TREL48031212' };
const INTERVENANTE = 'inf.tremblay';
const EQUIPE_NORD = 'ea000000-0000-4000-8000-000000000001';

/** Les échanges partent chaque minute sur la pile de tournage : deux passages suffisent, plus la marge. */
const DEUX_PASSAGES_MS = 150_000;

export async function attendre<T>(quoi: string, lire: () => Promise<T | undefined>): Promise<T> {
  let trouve: T | undefined;
  await expect.poll(async () => (trouve = await lire()) !== undefined, { message: quoi, timeout: DEUX_PASSAGES_MS, intervals: [2000] }).toBe(true);
  return trouve!;
}

/** Les entrées du banc qui ne s'y trouvaient pas avant. */
export async function nouvellesEntrees(filtre: string, depuis: string): Promise<readonly EntreeDuBanc[]> {
  return (await journalDuBanc(filtre)).filter((une) => une.instant >= depuis);
}

/** Une visite chez Louise Tremblay, rendue et confirmée : une statistique de plus à transmettre à I-CLSC. */
export async function rendreUnService(debut: string, lieu: string): Promise<void> {
  const visite = await enCoulisses('pilote', async ({ ecrire, valeur }) => {
    const { occurrences } = await ecrire<{ occurrences: readonly { identifiant: string }[] }>('/api/planification/interventions', {
      equipe: EQUIPE_NORD, usager: LOUISE.identifiant, lieu, premierJour: AUJOURDHUI, service: await valeur('service-offert', 'SOINS_INFIRMIERS'),
      mode: await valeur('mode-d-intervention', 'VISITE_A_DOMICILE'), priorite: await valeur('priorite-d-intervention', 'REGULIERE'),
      dureeMinutes: 30, fenetreDebut: debut, fenetreFin: plusTard(debut, 30), recurrence: null, competences: [], demande: null, plan: null,
    });
    await ecrire(`/api/planification/occurrences/${occurrences[0]!.identifiant}/assignation`, {
      intervenants: [INTERVENANTE], toutesLesOccurrencesAVenir: false, accepterLesConflits: true, motif: 'Préparation du film de démonstration',
    });
    return occurrences[0]!.identifiant;
  });
  await enCoulisses('intervenante', async ({ lire, ecrire }) => {
    const adresse = `/api/services-rendus/occurrences/${visite}`;
    const { service, choix } = await lire<{ service: { id: string }; choix: { statuts: readonly { id: string; nature: string }[] } }>(adresse);
    await ecrire(adresse, {
      mode: 'PAR_L_INTERVENANT', provenance: null, statut: choix.statuts.find(({ nature }) => nature === 'REALISE')!.id, service: service.id,
      debut: instantDe(AUJOURDHUI, debut), fin: instantDe(AUJOURDHUI, plusTard(debut, 30)), dureeMinutes: 30, lieu, taches: [], motif: null, precision: null,
    });
  });
}

export async function consignerUneNote(resume: string): Promise<void> {
  await enCoulisses('intervenante', async ({ lire, ecrire }) => {
    const types = await lire<readonly { identifiant: string }[]>('/api/interventions/types-permis');
    await ecrire(`/api/interventions/usagers/${LOUISE.identifiant}`, {
      type: types[0]!.identifiant, resume, dureeMinutes: 15, realiseeA: new Date(Date.now() - 3_600_000).toISOString(),
    });
  });
}
