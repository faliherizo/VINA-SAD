import { Page, Route } from '@playwright/test';

import donneesReferentiels from '../exigences/donnees/referentiels.json' with { type: 'json' };
import { identiteDuScenario } from './connexion';

/**
 * Doublure des horaires, exceptions, absences et disponibilités (lot E1, critère 5.1, ADR-0033), avec un
 * état propre à la page que les écritures modifient et que les lectures relisent — comme le serveur.
 *
 * <p>Reprend les règles du serveur qui se voient à l'écran : pas de date d'effet passée, une seule
 * exception active par jour, deux absences actives qui ne se chevauchent pas, motif d'annulation exigé.
 * Le calcul des journées est celui du serveur, réduit aux heures pleines d'une semaine sans changement
 * d'heure : quarts du jour, moins les pauses, moins les absences; une exception remplace les quarts.
 */

const AUJOURDHUI = '2026-11-23';
const LUNDI_COURANT = '2026-11-23';
export const INTERVENANTE = 'inf.tremblay';
export const COLLEGUE = 'inf.gagnon';
export const EQUIPE_SAD = 'e1000000-0000-4000-8000-000000000001';

interface Pause {
  debut: string;
  fin: string;
}

interface Plage {
  debut: string;
  fin: string;
  finLeLendemain: boolean;
  pauses: Pause[];
}

interface Version {
  identifiant: string;
  version: number;
  dateEffet: string;
  auteur: string;
  consigneA: string;
  statut: 'EN_VIGUEUR' | 'A_VENIR' | 'REMPLACEE';
  libelleStatut: string;
  quarts: { jour: string; libelleJour: string; plage: Plage }[];
  secteurs: { code: string; libelle: string; actif: boolean }[];
}

interface ExceptionSimulee {
  identifiant: string;
  date: string;
  plages: Plage[];
  motif: string;
  auteur: string;
  annulee: boolean;
  motifAnnulation: string | null;
}

interface AbsenceSimulee {
  identifiant: string;
  intervenant: string;
  type: { id: string; code: string; libelle: string; active: boolean };
  debut: string;
  fin: string;
  periode: string;
  motif: string | null;
  declareePar: string;
  annulee: boolean;
  motifAnnulation: string | null;
}

interface Dossier {
  versions: Version[];
  exceptions: ExceptionSimulee[];
  absences: AbsenceSimulee[];
}

const LIBELLES_DES_JOURS: Record<string, string> = {
  MONDAY: 'lundi', TUESDAY: 'mardi', WEDNESDAY: 'mercredi', THURSDAY: 'jeudi', FRIDAY: 'vendredi',
  SATURDAY: 'samedi', SUNDAY: 'dimanche',
};
const CODES_DES_JOURS = ['MONDAY', 'TUESDAY', 'WEDNESDAY', 'THURSDAY', 'FRIDAY', 'SATURDAY', 'SUNDAY'];
const MOIS = ['janvier', 'février', 'mars', 'avril', 'mai', 'juin', 'juillet', 'août', 'septembre', 'octobre',
  'novembre', 'décembre'];
const SECTEURS: Record<string, string> = { 'CN-EST': 'Capitale-Nationale Est', 'CN-OUEST': 'Capitale-Nationale Ouest' };
const PORT = { code: 'PS-CHARLESBOURG', libelle: 'CLSC de Charlesbourg', codeTerritoire: 'CN-EST' };

const refus = (route: Route, detail: string) => route.fulfill({ status: 422, json: { detail } });
const corps = (route: Route) => (route.request().postDataJSON() ?? {}) as Record<string, unknown>;

function typeDAbsence(id: string) {
  const valeur = donneesReferentiels.valeurs['type-d-absence'].find((candidate) => candidate.id === id);
  return valeur ? { id: valeur.id, code: valeur.code, libelle: valeur.libelleFrancais, active: true } : null;
}

function minutes(heure: string): number {
  const [h, m] = heure.split(':').map(Number);
  return h * 60 + m;
}

function heure(total: number): string {
  return `${String(Math.floor(total / 60)).padStart(2, '0')}:${String(total % 60).padStart(2, '0')}`;
}

function decaler(date: string, jours: number): string {
  const [a, m, j] = date.split('-').map(Number);
  return new Date(Date.UTC(a, m - 1, j + jours)).toISOString().slice(0, 10);
}

function lundiDe(date: string): string {
  const [a, m, j] = date.split('-').map(Number);
  const jour = new Date(Date.UTC(a, m - 1, j)).getUTCDay();
  return decaler(date, -((jour + 6) % 7));
}

function libelleDuJour(date: string, rang: number): string {
  const [, m, j] = date.split('-').map(Number);
  return `${LIBELLES_DES_JOURS[CODES_DES_JOURS[rang]]} ${j} ${MOIS[m - 1]}`;
}

function plage(debut: string, fin: string, pauses: Pause[] = []): Plage {
  return { debut, fin, finLeLendemain: minutes(fin) <= minutes(debut), pauses };
}

function semaineDeJour(identifiant: string, dateEffet: string, statut: Version['statut']): Version {
  return {
    identifiant, version: 1, dateEffet, auteur: 'pilote.clinique', consigneA: '2026-11-02T14:00:00Z', statut,
    libelleStatut: statut === 'EN_VIGUEUR' ? 'En vigueur' : 'À venir',
    quarts: CODES_DES_JOURS.slice(0, 5).map((jour) => ({
      jour, libelleJour: LIBELLES_DES_JOURS[jour], plage: plage('08:00', '16:00', [{ debut: '12:00', fin: '12:30' }]),
    })),
    secteurs: [{ code: 'CN-EST', libelle: SECTEURS['CN-EST'], actif: true }],
  };
}

/** Retire de [debut, fin) les intervalles donnés, en minutes. */
function soustraire(periodes: [number, number][], retraits: [number, number][]): [number, number][] {
  let reste = periodes;
  for (const [debut, fin] of retraits) {
    reste = reste.flatMap(([a, b]) => {
      if (fin <= a || debut >= b) return [[a, b] as [number, number]];
      const parts: [number, number][] = [];
      if (debut > a) parts.push([a, debut]);
      if (fin < b) parts.push([fin, b]);
      return parts;
    });
  }
  return reste;
}

function jour(dossier: Dossier, date: string, rang: number) {
  const exception = dossier.exceptions.find((candidate) => candidate.date === date && !candidate.annulee);
  const enVigueur = dossier.versions.filter((version) => version.dateEffet <= date && version.statut !== 'REMPLACEE')
    .sort((a, b) => b.version - a.version)[0];
  const plages = exception ? exception.plages
    : (enVigueur?.quarts ?? []).filter((quart) => quart.jour === CODES_DES_JOURS[rang]).map((quart) => quart.plage);
  const prevues: [number, number][] = plages.flatMap((p) => soustraire([[minutes(p.debut), minutes(p.fin)]],
    p.pauses.map((pause) => [minutes(pause.debut), minutes(pause.fin)] as [number, number])));
  const absences = dossier.absences.filter((absence) => !absence.annulee && absence.debut.slice(0, 10) <= date
    && absence.fin.slice(0, 10) >= date && absence.fin !== `${date}T00:00`)
    .map((absence) => ({
      type: absence.type.libelle,
      debut: absence.debut.slice(0, 10) < date ? '00:00' : absence.debut.slice(11, 16),
      fin: absence.fin.slice(0, 10) > date ? '24:00' : absence.fin.slice(11, 16),
    }));
  const disponibles = soustraire(prevues, absences.map((absence) => [minutes(absence.debut), minutes(absence.fin)]));
  const total = (periodes: [number, number][]) => periodes.reduce((somme, [a, b]) => somme + b - a, 0);
  let statut: 'DISPONIBLE' | 'PARTIEL' | 'ABSENT' | 'AUCUN_QUART';
  if (prevues.length === 0) statut = absences.length ? 'ABSENT' : 'AUCUN_QUART';
  else if (disponibles.length === 0) statut = 'ABSENT';
  else statut = total(disponibles) < total(prevues) ? 'PARTIEL' : 'DISPONIBLE';
  const libelles = { DISPONIBLE: 'Disponible', PARTIEL: 'Disponible en partie', ABSENT: 'Absent', AUCUN_QUART: 'Aucun quart prévu' };
  return {
    date, libelle: libelleDuJour(date, rang), statut, libelleStatut: libelles[statut],
    disponibles: disponibles.map(([a, b]) => ({ debut: heure(a), fin: heure(b) })), absences,
    minutesPrevues: total(prevues), minutesDisponibles: total(disponibles),
  };
}

function enHeures(total: number): string {
  return `${Math.floor(total / 60)} h ${String(total % 60).padStart(2, '0')}`;
}

function horaire(dossiers: Map<string, Dossier>, intervenant: string, semaine: string | null) {
  const dossier = dossiers.get(intervenant) ?? { versions: [], exceptions: [], absences: [] };
  const lundi = lundiDe(semaine ?? LUNDI_COURANT);
  const jours = CODES_DES_JOURS.map((_, rang) => jour(dossier, decaler(lundi, rang), rang));
  return {
    intervenant, portDAttache: intervenant === INTERVENANTE ? PORT : null, fuseau: 'America/Toronto', semaine: lundi,
    heuresPrevues: enHeures(jours.reduce((somme, j) => somme + j.minutesPrevues, 0)),
    heuresDisponibles: enHeures(jours.reduce((somme, j) => somme + j.minutesDisponibles, 0)),
    jours: jours.map(({ minutesPrevues: _p, minutesDisponibles: _d, ...vue }) => vue),
    versions: [...dossier.versions].sort((a, b) => b.version - a.version),
    exceptions: dossier.exceptions,
    absences: dossier.absences,
  };
}

/** Installe la doublure des horaires; les routes plus précises passent avant la route générale. */
export async function simulerLesHoraires(page: Page): Promise<void> {
  let compteur = 0;
  const nouvelId = (prefixe: string) => `${prefixe}000000-0000-4000-8000-${String(++compteur).padStart(12, '0')}`;
  const dossiers = new Map<string, Dossier>([
    [INTERVENANTE, {
      versions: [semaineDeJour('a1000000-0000-4000-8000-000000000001', '2026-11-02', 'EN_VIGUEUR')],
      exceptions: [],
      absences: [{
        identifiant: 'b1000000-0000-4000-8000-000000000001', intervenant: INTERVENANTE,
        type: typeDAbsence('00000018-0000-4000-8000-000000000003')!, debut: '2026-11-24T13:00', fin: '2026-11-24T15:00',
        periode: '2026-11-24 13:00 → 2026-11-24 15:00', motif: 'Formation PDSB', declareePar: INTERVENANTE,
        annulee: false, motifAnnulation: null,
      }],
    }],
    [COLLEGUE, { versions: [semaineDeJour('a1000000-0000-4000-8000-000000000002', '2026-11-02', 'EN_VIGUEUR')],
      exceptions: [], absences: [] }],
  ]);

  const declarer = async (route: Route, intervenant: string) => {
    const saisie = corps(route);
    const type = typeDAbsence(String(saisie['type'] ?? ''));
    const debut = String(saisie['debut'] ?? '');
    const fin = String(saisie['fin'] ?? '');
    if (!type) return refus(route, 'Une valeur de « Types d\'absence » est obligatoire.');
    if (!debut || !fin || fin <= debut) return refus(route, 'Une période finit après son début.');
    const dossier = dossiers.get(intervenant) ?? { versions: [], exceptions: [], absences: [] };
    dossiers.set(intervenant, dossier);
    if (dossier.absences.some((a) => !a.annulee && a.debut < fin && debut < a.fin)) {
      return refus(route, 'Une absence déclarée couvre déjà une partie de cette période : annulez-la ou choisissez '
        + 'd’autres heures.');
    }
    const absence: AbsenceSimulee = {
      identifiant: nouvelId('b2'), intervenant, type, debut, fin,
      periode: `${debut.replace('T', ' ')} → ${fin.replace('T', ' ')}`,
      motif: saisie['motif'] ? String(saisie['motif']) : null, declareePar: identiteDuScenario()?.identifiant ?? '',
      annulee: false, motifAnnulation: null,
    };
    dossier.absences.push(absence);
    return route.fulfill({ status: 201, json: absence });
  };

  await page.route('**/api/horaires/**', async (route) => {
    const requete = route.request();
    const url = new URL(requete.url());
    const chemin = decodeURIComponent(url.pathname.replace(/^.*\/api\/horaires/, ''));
    const semaine = url.searchParams.get('semaine');
    const moi = identiteDuScenario()?.identifiant ?? INTERVENANTE;
    const methode = requete.method();

    if (chemin === '/mon-horaire' && methode === 'GET') {
      return route.fulfill({ json: horaire(dossiers, moi, semaine) });
    }
    if (chemin === '/mon-horaire/absences' && methode === 'POST') {
      return declarer(route, moi);
    }
    if (chemin === '/intervenants' && methode === 'GET') {
      return route.fulfill({ json: [
        { identifiant: COLLEGUE, equipes: ['Soutien à domicile Est'], portDAttache: null },
        { identifiant: INTERVENANTE, equipes: ['Soutien à domicile Est'], portDAttache: PORT },
      ] });
    }
    if (chemin === '/equipes' && methode === 'GET') {
      return route.fulfill({ json: [{ identifiant: EQUIPE_SAD, libelle: 'Soutien à domicile Est' }] });
    }
    const semaineDEquipe = chemin.match(/^\/equipes\/([^/]+)\/semaine$/);
    if (semaineDEquipe) {
      const lundi = lundiDe(semaine ?? LUNDI_COURANT);
      const vues = [COLLEGUE, INTERVENANTE].map((intervenant) => horaire(dossiers, intervenant, lundi));
      return route.fulfill({ json: {
        equipe: { identifiant: EQUIPE_SAD, libelle: 'Soutien à domicile Est' }, fuseau: 'America/Toronto',
        du: lundi, au: decaler(lundi, 6),
        jours: CODES_DES_JOURS.map((_, rang) => {
          const membres = vues.map((vue) => ({ intervenant: vue.intervenant, statut: vue.jours[rang].statut,
            libelleStatut: vue.jours[rang].libelleStatut, disponibles: vue.jours[rang].disponibles,
            absences: vue.jours[rang].absences }));
          return { date: decaler(lundi, rang), libelle: libelleDuJour(decaler(lundi, rang), rang),
            disponibles: membres.filter((membre) => membre.disponibles.length > 0).length, membres };
        }),
      } });
    }
    const annulation = chemin.match(/^\/(exceptions|absences)\/([^/]+)\/annulation$/);
    if (annulation && methode === 'POST') {
      const motif = String(corps(route)['motif'] ?? '').trim();
      const toutes = [...dossiers.values()].flatMap((d): (AbsenceSimulee | ExceptionSimulee)[] => annulation[1] === 'absences' ? d.absences : d.exceptions);
      const cible = (toutes as (AbsenceSimulee | ExceptionSimulee)[]).find((c) => c.identifiant === annulation[2]);
      if (!cible) return route.fulfill({ status: 404, json: { detail: 'Introuvable.' } });
      if (!motif) return refus(route, 'Une annulation dit pourquoi : le motif est obligatoire.');
      cible.annulee = true;
      cible.motifAnnulation = motif;
      return route.fulfill({ json: cible });
    }
    const intervenant = chemin.match(/^\/intervenants\/([^/]+)(\/[a-z]+)?$/);
    if (intervenant) {
      const qui = intervenant[1];
      const geste = intervenant[2];
      const dossier = dossiers.get(qui) ?? { versions: [], exceptions: [], absences: [] };
      dossiers.set(qui, dossier);
      if (!geste && methode === 'GET') {
        return route.fulfill({ json: horaire(dossiers, qui, semaine) });
      }
      if (geste === '/absences' && methode === 'POST') {
        return declarer(route, qui);
      }
      if (geste === '/versions' && methode === 'POST') {
        const saisie = corps(route);
        const dateEffet = String(saisie['dateEffet'] ?? '');
        if (!dateEffet) return refus(route, 'Un horaire type s’applique à compter d’une date d’effet.');
        if (dateEffet < AUJOURDHUI) {
          return refus(route, `Un horaire ne s’applique pas rétroactivement : la date d’effet est aujourd’hui (${AUJOURDHUI}) ou plus tard.`);
        }
        const enVigueur = dateEffet <= AUJOURDHUI;
        if (enVigueur) dossier.versions.forEach((v) => { v.statut = 'REMPLACEE'; v.libelleStatut = 'Remplacée'; });
        const quarts = (saisie['quarts'] as { jour: string; debut: string; fin: string; pauses: Pause[] }[]) ?? [];
        const version: Version = {
          identifiant: nouvelId('a2'), version: dossier.versions.length + 1, dateEffet,
          auteur: identiteDuScenario()?.identifiant ?? '', consigneA: '2026-11-23T15:00:00Z',
          statut: enVigueur ? 'EN_VIGUEUR' : 'A_VENIR', libelleStatut: enVigueur ? 'En vigueur' : 'À venir',
          quarts: quarts.map((q) => ({ jour: q.jour, libelleJour: LIBELLES_DES_JOURS[q.jour], plage: plage(q.debut, q.fin, q.pauses) })),
          secteurs: ((saisie['secteurs'] as string[]) ?? []).map((code) => ({ code, libelle: SECTEURS[code] ?? code, actif: true })),
        };
        dossier.versions.push(version);
        return route.fulfill({ status: 201, json: version });
      }
      if (geste === '/exceptions' && methode === 'POST') {
        const saisie = corps(route);
        const date = String(saisie['date'] ?? '');
        if (!saisie['motif']) return refus(route, 'Une exception d’horaire dit pourquoi : le motif est obligatoire.');
        if (dossier.exceptions.some((e) => e.date === date && !e.annulee)) {
          return refus(route, `Une exception est déjà prévue le ${date} : annulez-la avant d’en prévoir une autre.`);
        }
        const exception: ExceptionSimulee = {
          identifiant: nouvelId('c1'), date,
          plages: ((saisie['plages'] as { debut: string; fin: string }[]) ?? []).map((p) => plage(p.debut, p.fin)),
          motif: String(saisie['motif']), auteur: identiteDuScenario()?.identifiant ?? '', annulee: false,
          motifAnnulation: null,
        };
        dossier.exceptions.push(exception);
        return route.fulfill({ status: 201, json: exception });
      }
    }
    return route.fulfill({ status: 404, json: { detail: 'Adresse inconnue de la doublure des horaires.' } });
  });
}
