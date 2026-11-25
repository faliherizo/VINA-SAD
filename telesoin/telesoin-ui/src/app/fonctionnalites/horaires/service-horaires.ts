import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Choix, Territoire } from '../organisation/service-organisation';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_HORAIRES } from './libelles-service-horaires';

/** Référentiel des types d'absence (ADR-0033), administré à l'écran Référentiels. */
export const TYPE_D_ABSENCE = 'type-d-absence';

/** Les jours de la semaine, dans l'ordre ISO, avec leur nom tel que l'écran le montre. */
export const JOURS = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_HORAIRES> = livre(LIBELLES_SERVICE_HORAIRES)) => ([
  { code: 'MONDAY', get libelle() { return traduire('ecran.service-horaires.lundi'); } },
  { code: 'TUESDAY', get libelle() { return traduire('ecran.service-horaires.mardi'); } },
  { code: 'WEDNESDAY', get libelle() { return traduire('ecran.service-horaires.mercredi'); } },
  { code: 'THURSDAY', get libelle() { return traduire('ecran.service-horaires.jeudi'); } },
  { code: 'FRIDAY', get libelle() { return traduire('ecran.service-horaires.vendredi'); } },
  { code: 'SATURDAY', get libelle() { return traduire('ecran.service-horaires.samedi'); } },
  { code: 'SUNDAY', get libelle() { return traduire('ecran.service-horaires.dimanche'); } },
] as const);

export type CodeDeJour = ReturnType<typeof JOURS>[number]['code'];

export interface Pause {
  readonly debut: string;
  readonly fin: string;
}

export interface Plage {
  readonly debut: string;
  readonly fin: string;
  readonly finLeLendemain: boolean;
  readonly pauses: readonly Pause[];
}

export interface QuartDeVersion {
  readonly jour: CodeDeJour;
  readonly libelleJour: string;
  readonly plage: Plage;
}

export interface Secteur {
  readonly code: string;
  readonly libelle: string;
  readonly actif: boolean;
}

export interface VersionDHoraire {
  readonly identifiant: string;
  readonly version: number;
  readonly dateEffet: string;
  readonly auteur: string;
  readonly consigneA: string;
  readonly statut: 'EN_VIGUEUR' | 'A_VENIR' | 'REMPLACEE';
  readonly libelleStatut: string;
  readonly quarts: readonly QuartDeVersion[];
  readonly secteurs: readonly Secteur[];
}

export interface ExceptionDHoraire {
  readonly identifiant: string;
  readonly date: string;
  readonly plages: readonly Plage[];
  readonly motif: string;
  readonly auteur: string;
  readonly annulee: boolean;
  readonly motifAnnulation: string | null;
}

export interface Absence {
  readonly identifiant: string;
  readonly intervenant: string;
  readonly type: Choix;
  readonly debut: string;
  readonly fin: string;
  /** La période en heures locales de l'établissement, déjà mise en forme par le serveur. */
  readonly periode: string;
  readonly motif: string | null;
  readonly declareePar: string;
  readonly annulee: boolean;
  readonly motifAnnulation: string | null;
}

export interface Periode {
  readonly debut: string;
  readonly fin: string;
}

export interface AbsenceDuJour {
  readonly type: string;
  readonly debut: string;
  readonly fin: string;
}

/** Statut d'un jour, toujours accompagné de son libellé : l'information ne tient pas à une couleur. */
export type StatutDuJour = 'DISPONIBLE' | 'PARTIEL' | 'ABSENT' | 'AUCUN_QUART';

export interface Jour {
  readonly date: string;
  readonly libelle: string;
  readonly statut: StatutDuJour;
  readonly libelleStatut: string;
  readonly disponibles: readonly Periode[];
  readonly absences: readonly AbsenceDuJour[];
}

export interface PortDAttache {
  readonly code: string;
  readonly libelle: string;
  readonly codeTerritoire: string;
}

export interface Horaire {
  readonly intervenant: string;
  readonly portDAttache: PortDAttache | null;
  readonly fuseau: string;
  readonly semaine: string;
  readonly heuresPrevues: string;
  readonly heuresDisponibles: string;
  readonly jours: readonly Jour[];
  readonly versions: readonly VersionDHoraire[];
  readonly exceptions: readonly ExceptionDHoraire[];
  readonly absences: readonly Absence[];
}

export interface IntervenantGere {
  readonly identifiant: string;
  readonly equipes: readonly string[];
  readonly portDAttache: PortDAttache | null;
}

export interface EquipeVisible {
  readonly identifiant: string;
  readonly libelle: string;
}

export interface MembreDuJour {
  readonly intervenant: string;
  readonly statut: StatutDuJour;
  readonly libelleStatut: string;
  readonly disponibles: readonly Periode[];
  readonly absences: readonly AbsenceDuJour[];
}

export interface JourDEquipe {
  readonly date: string;
  readonly libelle: string;
  readonly disponibles: number;
  readonly membres: readonly MembreDuJour[];
}

export interface SemaineDEquipe {
  readonly equipe: EquipeVisible;
  readonly fuseau: string;
  readonly du: string;
  readonly au: string;
  readonly jours: readonly JourDEquipe[];
}

/** Un quart saisi : un jour, ses heures, et au plus une pause. */
export interface SaisieDeQuart {
  jour: CodeDeJour;
  debut: string;
  fin: string;
  debutPause: string;
  finPause: string;
}

export interface CommandeDHoraire {
  readonly dateEffet: string;
  readonly quarts: readonly {
    readonly jour: CodeDeJour;
    readonly debut: string;
    readonly fin: string;
    readonly pauses: readonly Pause[];
  }[];
  readonly secteurs: readonly string[];
}

export interface CommandeDAbsence {
  readonly type: string;
  readonly debut: string;
  readonly fin: string;
  readonly motif: string | null;
}

/**
 * Horaires, exceptions, absences et disponibilités des intervenants (critère 5.1 du Devis, ADR-0033).
 * Les heures circulent en heures locales de l'établissement (« 08:00 », « 2026-11-24T13:00 ») : c'est
 * le serveur qui les convertit à son fuseau, jamais le navigateur.
 */
@Injectable({ providedIn: 'root' })
export class ServiceHoraires {
  private readonly http = inject(HttpClient);

  monHoraire(semaine?: string): Promise<Horaire> {
    return firstValueFrom(this.http.get<Horaire>(urlApi('/api/horaires/mon-horaire'), { params: parametres(semaine) }));
  }

  declarerMonAbsence(commande: CommandeDAbsence): Promise<Absence> {
    return firstValueFrom(this.http.post<Absence>(urlApi('/api/horaires/mon-horaire/absences'), commande));
  }

  intervenants(): Promise<IntervenantGere[]> {
    return firstValueFrom(this.http.get<IntervenantGere[]>(urlApi('/api/horaires/intervenants')));
  }

  horaire(intervenant: string, semaine?: string): Promise<Horaire> {
    return firstValueFrom(
      this.http.get<Horaire>(urlApi(`/api/horaires/intervenants/${encodeURIComponent(intervenant)}`), {
        params: parametres(semaine),
      }),
    );
  }

  fixerLHoraire(intervenant: string, commande: CommandeDHoraire): Promise<VersionDHoraire> {
    return firstValueFrom(
      this.http.post<VersionDHoraire>(
        urlApi(`/api/horaires/intervenants/${encodeURIComponent(intervenant)}/versions`),
        commande,
      ),
    );
  }

  prevoirUneException(intervenant: string, date: string, plages: readonly Periode[], motif: string): Promise<ExceptionDHoraire> {
    return firstValueFrom(
      this.http.post<ExceptionDHoraire>(
        urlApi(`/api/horaires/intervenants/${encodeURIComponent(intervenant)}/exceptions`),
        { date, plages, motif: texteOuRien(motif) },
      ),
    );
  }

  declarer(intervenant: string, commande: CommandeDAbsence): Promise<Absence> {
    return firstValueFrom(
      this.http.post<Absence>(urlApi(`/api/horaires/intervenants/${encodeURIComponent(intervenant)}/absences`), commande),
    );
  }

  annulerUneException(exception: string, motif: string): Promise<ExceptionDHoraire> {
    return firstValueFrom(
      this.http.post<ExceptionDHoraire>(
        urlApi(`/api/horaires/exceptions/${encodeURIComponent(exception)}/annulation`),
        { motif: texteOuRien(motif) },
      ),
    );
  }

  annulerUneAbsence(absence: string, motif: string): Promise<Absence> {
    return firstValueFrom(
      this.http.post<Absence>(urlApi(`/api/horaires/absences/${encodeURIComponent(absence)}/annulation`), {
        motif: texteOuRien(motif),
      }),
    );
  }

  equipes(): Promise<EquipeVisible[]> {
    return firstValueFrom(this.http.get<EquipeVisible[]>(urlApi('/api/horaires/equipes')));
  }

  semaineDEquipe(equipe: string, semaine?: string): Promise<SemaineDEquipe> {
    return firstValueFrom(
      this.http.get<SemaineDEquipe>(urlApi(`/api/horaires/equipes/${encodeURIComponent(equipe)}/semaine`), {
        params: parametres(semaine),
      }),
    );
  }

  /** Les territoires actifs de l'établissement : les secteurs qu'un horaire peut desservir (ADR-0024). */
  async secteurs(): Promise<Territoire[]> {
    const territoires = await firstValueFrom(this.http.get<Territoire[]>(urlApi('/api/organisation/territoires')));
    return territoires.filter((territoire) => territoire.actif !== false);
  }

  /** Les types d'absence actifs, pour une déclaration nouvelle. */
  typesDAbsence(): Promise<Choix[]> {
    return firstValueFrom(this.http.get<Choix[]>(urlApi(`/api/referentiels/${TYPE_D_ABSENCE}`)));
  }
}

function parametres(semaine?: string): HttpParams {
  return semaine ? new HttpParams().set('semaine', semaine) : new HttpParams();
}

/** Un texte vide n'est pas un motif : il part comme « aucun », et le serveur dit s'il en fallait un. */
export function texteOuRien(texte: string | null | undefined): string | null {
  return texte && texte.trim() ? texte.trim() : null;
}

/** Le lundi d'une semaine décalé de tant de semaines, en date ISO, sans passer par un fuseau. */
export function decalerLaSemaine(lundi: string, semaines: number): string {
  const [annee, mois, jour] = lundi.split('-').map(Number);
  const date = new Date(Date.UTC(annee, mois - 1, jour + 7 * semaines));
  return date.toISOString().slice(0, 10);
}

/** La commande d'une version d'horaire à partir des quarts saisis : la pause seulement si complète. */
export function commandeDHoraire(dateEffet: string, quarts: readonly SaisieDeQuart[], secteurs: readonly string[]): CommandeDHoraire {
  return {
    dateEffet,
    quarts: quarts.map((quart) => ({
      jour: quart.jour,
      debut: quart.debut,
      fin: quart.fin,
      pauses: quart.debutPause && quart.finPause ? [{ debut: quart.debutPause, fin: quart.finPause }] : [],
    })),
    secteurs: [...secteurs],
  };
}

/** Une absence saisie en dates et heures locales; une journée entière va de minuit au minuit suivant. */
export function commandeDAbsence(
  type: string,
  journeeEntiere: boolean,
  saisie: { readonly du: string; readonly au: string; readonly debut: string; readonly fin: string },
  motif: string,
): CommandeDAbsence {
  if (journeeEntiere) {
    return { type, debut: `${saisie.du}T00:00`, fin: `${decalerDeJours(saisie.au, 1)}T00:00`, motif: texteOuRien(motif) };
  }
  return { type, debut: `${saisie.du}T${saisie.debut}`, fin: `${saisie.au}T${saisie.fin}`, motif: texteOuRien(motif) };
}

function decalerDeJours(date: string, jours: number): string {
  const [annee, mois, jour] = date.split('-').map(Number);
  return new Date(Date.UTC(annee, mois - 1, jour + jours)).toISOString().slice(0, 10);
}

/** Une plage en clair : « 08:00 – 16:00 », avec « (lendemain) » et ses pauses. */
export function plageEnClair(plage: Plage): string {
  const fin = plage.finLeLendemain ? `${plage.fin} (lendemain)` : plage.fin;
  const pauses = plage.pauses.map((pause) => `pause ${pause.debut} – ${pause.fin}`);
  return [`${plage.debut} – ${fin}`, ...pauses].join(', ');
}

/** Les heures disponibles d'un jour en clair, ou « aucune ». */
export function periodesEnClair(periodes: readonly Periode[]): string {
  return periodes.length === 0 ? 'aucune' : periodes.map((periode) => `${periode.debut} – ${periode.fin}`).join(', ');
}
