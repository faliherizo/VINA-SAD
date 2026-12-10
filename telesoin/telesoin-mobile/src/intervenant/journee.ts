import { PaquetDeTournee, VisiteDeTournee } from './contrats';
import { CompteursDeTaches } from './taches';

/**
 * La journée de l'intervenante (M01, US-590, ADR-0193; Devis 6.4, 6.5, 6.9, 5.6, 4.8, 10.1).
 *
 * <p>Tout ce qui sert la route vient du paquet de tournée, lisible hors réseau : prochaine visite, compte des visites,
 * changements depuis le premier paquet du jour. Les compteurs (tâches, signatures, messages) exigent le serveur et se
 * lisent chacun pour soi : un compteur qui ne répond pas le dit sans masquer les autres.
 */

/** Le jour (« AAAA-MM-JJ ») et l'heure (« HH:MM ») au calendrier de l'établissement — ceux du paquet. */
export interface MomentLocal {
  readonly jour: string;
  readonly heure: string;
}

/**
 * Le moment présent au fuseau de l'établissement, comme le paquet écrit ses visites. Sans fuseau (serveur antérieur)
 * ou fuseau inconnu de l'appareil, l'heure locale de l'appareil.
 */
export function momentDeLEtablissement(instant: Date, fuseau: string | undefined): MomentLocal {
  const deux = (nombre: number) => String(nombre).padStart(2, '0');
  const local = {
    jour: `${instant.getFullYear()}-${deux(instant.getMonth() + 1)}-${deux(instant.getDate())}`,
    heure: `${deux(instant.getHours())}:${deux(instant.getMinutes())}`,
  };
  if (!fuseau) {
    return local;
  }
  try {
    const parties = new Intl.DateTimeFormat('en-CA', {
      timeZone: fuseau, year: 'numeric', month: '2-digit', day: '2-digit', hour: '2-digit', minute: '2-digit',
      hourCycle: 'h23',
    }).formatToParts(instant);
    const p = Object.fromEntries(parties.map((partie) => [partie.type, partie.value]));
    return { jour: `${p.year}-${p.month}-${p.day}`, heure: `${p.hour}:${p.minute}` };
  } catch {
    return local;
  }
}

/** Les visites d'un jour, dans l'ordre de l'horaire. */
export function visitesDuJour(paquet: PaquetDeTournee, jour: string): readonly VisiteDeTournee[] {
  return paquet.visites.filter((visite) => visite.jour === jour).sort((a, b) => a.debut.localeCompare(b.debut));
}

/** La visite en cours ou la suivante : du jour, non annulée, pas encore finie. */
export function prochaineVisite(paquet: PaquetDeTournee, moment: MomentLocal): VisiteDeTournee | null {
  return visitesDuJour(paquet, moment.jour).find((visite) => !visite.annulee && visite.fin > moment.heure) ?? null;
}

export interface CompteDesVisites {
  readonly total: number;
  readonly aVenir: number;
}

/** Visites du jour (annulées exclues) et celles qui ne sont pas encore finies. */
export function compterLesVisites(paquet: PaquetDeTournee, moment: MomentLocal): CompteDesVisites {
  const maintenues = visitesDuJour(paquet, moment.jour).filter((visite) => !visite.annulee);
  return { total: maintenues.length, aVenir: maintenues.filter((visite) => visite.fin > moment.heure).length };
}

/** Le nom de la personne visitée, tel que le paquet l'emporte; `null` pour une visite sans dossier emporté. */
export function nomDeLaPersonne(paquet: PaquetDeTournee, visite: VisiteDeTournee): string | null {
  return paquet.dossiers.find((dossier) => dossier.usager === visite.usager)?.nom ?? null;
}

/** Ce que le premier paquet du jour disait des visites du jour : la référence des changements. */
export interface RepereDuJour {
  readonly jour: string;
  readonly visites: readonly Pick<VisiteDeTournee, 'occurrence' | 'debut' | 'annulee' | 'usager'>[];
}

export function repereDe(paquet: PaquetDeTournee, jour: string): RepereDuJour {
  return {
    jour,
    visites: visitesDuJour(paquet, jour)
      .map(({ occurrence, debut, annulee, usager }) => ({ occurrence, debut, annulee, usager })),
  };
}

export type NatureDuChangement = 'ajoutee' | 'retiree' | 'deplacee' | 'annulee';

export interface ChangementDeTournee {
  readonly nature: NatureDuChangement;
  readonly occurrence: string;
  readonly usager: string | null;
  /** L'heure de début actuelle; celle d'avant pour une visite retirée. */
  readonly debut: string;
  /** L'heure d'avant, pour une visite déplacée. */
  readonly avant?: string;
}

/**
 * Ce qui a changé aux visites du jour depuis le repère : ajouts, retraits, déplacements, annulations (6.5), dans
 * l'ordre de l'horaire. Aucun changement sans repère du même jour : le premier paquet du jour est la référence.
 */
export function changementsDepuis(
  repere: RepereDuJour | null,
  paquet: PaquetDeTournee,
  jour: string,
): readonly ChangementDeTournee[] {
  if (!repere || repere.jour !== jour) {
    return [];
  }
  const avant = new Map(repere.visites.map((visite) => [visite.occurrence, visite]));
  const actuelles = visitesDuJour(paquet, jour);
  const changements: ChangementDeTournee[] = [];
  for (const visite of actuelles) {
    const precedente = avant.get(visite.occurrence);
    const base = { occurrence: visite.occurrence, usager: visite.usager, debut: visite.debut };
    if (!precedente) {
      changements.push({ ...base, nature: 'ajoutee' });
    } else if (visite.annulee && !precedente.annulee) {
      changements.push({ ...base, nature: 'annulee' });
    } else if (visite.debut !== precedente.debut) {
      changements.push({ ...base, nature: 'deplacee', avant: precedente.debut });
    }
  }
  const restantes = new Set(actuelles.map((visite) => visite.occurrence));
  for (const precedente of repere.visites.filter((visite) => !restantes.has(visite.occurrence))) {
    changements.push({ nature: 'retiree', occurrence: precedente.occurrence, usager: precedente.usager,
      debut: precedente.debut });
  }
  return changements.sort((a, b) => a.debut.localeCompare(b.debut));
}

/** Le strict nécessaire du coffre : lire et écrire le repère. */
export interface RangementDuRepere {
  lire<T>(entree: 'repereDuJour'): Promise<T | null>;
  ecrire(entree: 'repereDuJour', donnees: unknown, expireA: string | null): Promise<void>;
}

/**
 * Le repère du jour : celui du coffre s'il est d'aujourd'hui, sinon celui du paquet présent, rangé pour la suite. Il
 * expire avec le paquet : rien ne survit sur l'appareil au-delà de l'échéance de la tournée (16.11).
 */
export async function repereAJour(
  coffre: RangementDuRepere,
  paquet: PaquetDeTournee,
  jour: string,
): Promise<RepereDuJour> {
  const garde = await coffre.lire<RepereDuJour>('repereDuJour');
  if (garde && garde.jour === jour) {
    return garde;
  }
  const nouveau = repereDe(paquet, jour);
  await coffre.ecrire('repereDuJour', nouveau, paquet.expireA);
  return nouveau;
}

/** Les compteurs du serveur; `null` pour celui qui n'a pas répondu. */
export interface CompteursDeLaJournee {
  readonly taches: CompteursDeTaches | null;
  readonly aSigner: number | null;
  readonly nonLus: number | null;
}

export interface PortDeLaJournee {
  /** Ses tâches ouvertes à elle — celles que « Mes tâches » montre —, comptées. */
  compteursDesTaches(moi: string): Promise<CompteursDeTaches>;
  documentsATraiter(): Promise<readonly unknown[]>;
  echanges(): Promise<{ readonly nonLus: number }>;
}

/** Lit les trois compteurs en même temps, chacun pour soi. */
export async function lireLesCompteurs(port: PortDeLaJournee, moi: string): Promise<CompteursDeLaJournee> {
  const [taches, aSigner, echanges] = await Promise.allSettled([
    port.compteursDesTaches(moi), port.documentsATraiter(), port.echanges()]);
  return {
    taches: taches.status === 'fulfilled' ? taches.value : null,
    aSigner: aSigner.status === 'fulfilled' ? aSigner.value.length : null,
    nonLus: echanges.status === 'fulfilled' ? echanges.value.nonLus : null,
  };
}
