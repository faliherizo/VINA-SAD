import { Coulisses, enCoulisses } from '../moteur/coulisses';
import { Scene } from '../moteur/scene';
import { AUJOURDHUI, FUSEAU, USAGER, jourCivil } from './communs';

/**
 * Les visites que le pilote a confiées à l'intervenante, refaites par l'API quand la diapositive se tourne sans lui.
 * Une visite se retrouve par son lieu, que seul le film écrit ainsi.
 */

const EQUIPE_NORD = 'ea000000-0000-4000-8000-000000000001';
const EQUIPE_DES_ROUTES = 'eb000000-0000-4000-8000-000000000203';
const INTERVENANTE = 'inf.tremblay';
const PLANIFICATION = '/api/planification';
/** Des conflits d'horaire avec d'autres essais de la pile sont possibles : le pilote les accepte, motif à l'appui. */
const ACCEPTATION = { motifDAcceptation: 'Visite de démonstration', derogation: false };

export interface Visite {
  readonly identifiant: string;
  /** Heure locale de l'établissement, « 14:00 ». */
  readonly debut: string;
  readonly usager: { readonly nom: string } | null;
  readonly lieu: string;
  readonly statut: string;
}
interface Agenda { readonly jours: readonly { readonly date: string; readonly occurrences: readonly Visite[] }[] }

export interface Moment {
  readonly jour: string;
  readonly de: string;
  readonly a: string;
  readonly lieu: string;
}

/** Les visites encore prévues à l'agenda de l'intervenante, ce jour-là. */
export const visitesDuJour = (jour = AUJOURDHUI): Promise<readonly Visite[]> => enCoulisses('intervenante', async ({ lire }) =>
  (await lire<Agenda>(`${PLANIFICATION}/agenda?vue=JOUR&jour=${jour}`)).jours
    .filter(({ date }) => date === jour).flatMap(({ occurrences }) => occurrences).filter(({ statut }) => statut !== 'ANNULEE'));

async function planifier(pilote: Coulisses, equipe: string, usager: string | null, moment: Moment): Promise<Visite> {
  const { occurrences } = await pilote.ecrire<{ occurrences: readonly Visite[] }>(`${PLANIFICATION}/interventions`, {
    equipe, usager, lieu: moment.lieu, premierJour: moment.jour,
    service: await pilote.valeur('service-offert', 'SOINS_INFIRMIERS'),
    mode: await pilote.valeur('mode-d-intervention', 'VISITE_A_DOMICILE'),
    priorite: await pilote.valeur('priorite-d-intervention', 'REGULIERE'),
    dureeMinutes: 30, fenetreDebut: moment.de, fenetreFin: moment.a,
    recurrence: null, competences: [], demande: null, plan: null,
  });
  return occurrences[0]!;
}

/** La visite chez l'usagère, confiée à l'intervenante : celle du lieu demandé si elle existe, à défaut une neuve. */
export async function assurerUneVisite(moment: Moment): Promise<Visite> {
  const deja = (await visitesDuJour(moment.jour)).find(({ lieu }) => lieu === moment.lieu);
  if (deja) return deja;
  return enCoulisses('pilote', async (pilote) => {
    const visite = await planifier(pilote, EQUIPE_NORD, USAGER.identifiant, moment);
    await pilote.ecrire(`${PLANIFICATION}/occurrences/${visite.identifiant}/assignation`,
      { intervenants: [INTERVENANTE], toutesLesOccurrencesAVenir: false, ...ACCEPTATION });
    return visite;
  });
}

export async function annulerLesVisites(visites: readonly Visite[]): Promise<void> {
  await enCoulisses('pilote', async ({ ecrire }) => {
    for (const { identifiant } of visites) {
      await ecrire(`${PLANIFICATION}/occurrences/${identifiant}/annulation`, { motif: 'Nettoyage de la démonstration' });
    }
  });
}

/**
 * Une visite d'aujourd'hui, déjà passée : un service ne se confirme qu'une fois rendu. Celles d'un essai antérieur, au
 * même lieu sous un autre suffixe, sont annulées si rien n'y a été confirmé, pour que l'agenda du jour reste lisible.
 */
export async function assurerLaVisiteDAujourdhui(scene: Pick<Scene, 'suffixe' | 'donnee'>, heure: string, base = scene.donnee('lieu')): Promise<Visite> {
  const lieu = scene.suffixe(base);
  const anciennes = (await visitesDuJour()).filter((une) => une.lieu.startsWith(base) && une.lieu !== lieu);
  await annulerLesVisites(await sansServiceRendu(anciennes));
  const restantes = await visitesDuJour();
  const deja = restantes.find((une) => une.lieu === lieu);
  if (deja) return deja;
  const de = heureLibre(heure, restantes.map(({ debut }) => debut));
  return assurerUneVisite({ jour: AUJOURDHUI, de, a: plusTard(de, DUREE), lieu });
}

async function sansServiceRendu(visites: readonly Visite[]): Promise<readonly Visite[]> {
  return enCoulisses('intervenante', async ({ lire }) => {
    const lues = await Promise.all(visites.map(async (une) =>
      ({ une, rendue: await lire<{ serviceRendu?: object }>(`/api/services-rendus/occurrences/${une.identifiant}`) })));
    return lues.filter(({ rendue }) => !rendue.serviceRendu).map(({ une }) => une);
  });
}

const DUREE = 30;
/** Une correction porte la fin dix minutes plus tard que prévu, et reste elle aussi dans le passé. */
const MARGE = 45;
const JOURNEE_ENTIERE = 24 * 60;

const minutesDe = (heure: string): number => Number(heure.slice(0, 2)) * 60 + Number(heure.slice(3, 5));
export const plusTard = (heure: string, minutes: number): string => {
  const total = minutesDe(heure) + minutes;
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
};

/** Une journée déjà pleine de répétitions se complète entre les demi-heures, du pas le plus naturel au plus fin. */
const PAS = [30, 15, 5] as const;

/**
 * L'heure voulue, à défaut l'heure libre suivante, parmi celles déjà passées : une visite rendue ne s'annule pas,
 * et deux visites à la même heure ne se distingueraient plus au téléphone. Tournée le matin, la journée part de minuit.
 */
function heureLibre(voulue: string, prises: readonly string[]): string {
  const maintenant = minutesDe(new Date().toLocaleTimeString('en-GB', { timeZone: FUSEAU }));
  const candidates = PAS.flatMap((pas) => {
    const heures = Array.from({ length: JOURNEE_ENTIERE / pas }, (_, rang) => plusTard('00:00', rang * pas))
      .filter((heure) => minutesDe(heure) + MARGE < maintenant);
    return [...heures.filter((heure) => heure >= voulue), ...heures.filter((heure) => heure < voulue)];
  });
  const libre = candidates.find((heure) => !prises.includes(heure));
  if (!libre) throw new Error('Les visites du jour se confirment une fois passées : tourner plus tard dans la journée.');
  return libre;
}

// ————— L'avis d'affectation et la cloche —————

/** Adresses publiques (OpenStreetMap) de la démonstration des routes; aucune donnée d'usager. */
const ADRESSES = ['300, avenue de la Cathédrale, Rimouski', '150, avenue Rouleau, Rimouski'] as const;
const DANS_TROIS_SEMAINES = 23;

/** Un jour ouvrable que le pilote ne filme pas : son propre plan des routes reste tel qu'il l'a laissé. */
function jourDuPlanDeSecours(): string {
  const jour = new Date(Date.now() + DANS_TROIS_SEMAINES * 86_400_000);
  while (['Sat', 'Sun', 'Tue'].includes(jour.toLocaleDateString('en-CA', { weekday: 'short' }))) jour.setDate(jour.getDate() + 1);
  return jourCivil(jour);
}

/** Deux visites retenues chez l'intervenante, puis le plan appliqué : il lui vaut des avis et une notification. */
export async function appliquerUnPlanDesRoutes(precision: string): Promise<void> {
  const jour = jourDuPlanDeSecours();
  const routes = `${PLANIFICATION}/equipes/${EQUIPE_DES_ROUTES}/routes`;
  await enCoulisses('pilote', async (pilote) => {
    for (const lieu of ADRESSES) {
      const visite = await planifier(pilote, EQUIPE_DES_ROUTES, null, { jour, de: '09:00', a: '15:00', lieu });
      await pilote.ecrire(`${routes}/verrous`, { occurrence: visite.identifiant, intervenant: INTERVENANTE });
    }
    await pilote.ecrire(`${routes}/optimisation`, { jour, motif: null });
    await pilote.ecrire(`${routes}/application`,
      { jour, motif: await pilote.valeur('motif-de-transfert', 'Répartition de la charge'), precision, ...ACCEPTATION });
  });
}

/** Ce que le plan des routes du pilote a laissé à l'intervenante : `reste` dit s'il faut en refaire un. */
async function assurerLePlanApplique(precision: string, reste: (coulisses: Coulisses) => Promise<boolean>): Promise<void> {
  if (!(await enCoulisses('intervenante', reste))) await appliquerUnPlanDesRoutes(precision);
}

export const assurerUnAvisALire = (precision: string): Promise<void> => assurerLePlanApplique(precision, async ({ lire }) =>
  (await lire<readonly { motif: string; prisEnConnaissance: boolean }[]>(`${PLANIFICATION}/mes-avis-d-affectation`))
    .some((avis) => !avis.prisEnConnaissance && avis.motif.includes(precision)));

export const assurerUneNotification = (precision: string): Promise<void> => assurerLePlanApplique(precision, async ({ lire }) =>
  (await lire<readonly { sujet: string }[]>('/api/notifications')).some(({ sujet }) => sujet === 'TOURNEE_MODIFIEE'));
