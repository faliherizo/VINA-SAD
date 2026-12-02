import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { VueATraiter } from '../../partage/service-signatures';
import { Page } from '../../partage/modeles-pagination';
import { ChargeDeTravail } from '../charges/service-charges';
import { VueAnomalies } from '../planification/anomalies-de-planification';
import { Agenda, Occurrence } from '../planification/service-planification';
import { SuiviDesInterventions } from '../services-rendus/service-suivi-des-interventions';
import { CompteursTaches, VueTache } from '../taches/service-taches';

/** Un brouillon en cours de la personne, tous usagers confondus (US-573, Q-E01-1) : de quoi le nommer et le rouvrir. */
export interface BrouillonATerminer {
  readonly identifiant: string;
  readonly nature: 'NOTE' | 'FORMULAIRE';
  readonly usager: string;
  readonly nomDeLUsager: string;
  /** Le gabarit de la note ou le titre du formulaire; omis pour une note libre. */
  readonly libelle?: string | null;
  readonly modifieA: string;
}

/** La période du tableau de coordination : bornes incluses, au jour civil (« AAAA-MM-JJ »). */
export interface Periode {
  readonly du: string;
  readonly au: string;
}

/** Les périodes que propose le tableau de coordination; le serveur borne toute période à 92 jours. */
export type ChoixDePeriode = 'semaine' | 'mois';

/** Les tâches montrées par la carte « Mes tâches » : la carte résume, l'écran des tâches détaille. */
export const TACHES_MONTREES = 5;

/** Les interventions d'un état montrées sous le décompte : le suivi des interventions détaille. */
export const INTERVENTIONS_MONTREES = 10;

/** Les occurrences du jour, sans les annulées, de la plus tôt à la plus tard. */
export function occurrencesDuJour(agenda: Agenda): readonly Occurrence[] {
  return agenda.jours
    .flatMap((jour) => jour.occurrences)
    .filter((occurrence) => occurrence.statut !== 'ANNULEE')
    .sort((une, autre) => une.debutLocal.localeCompare(autre.debutLocal));
}

/** Les tâches ouvertes, de l'échéance la plus proche à la plus lointaine; les tâches en retard d'abord. */
export function tachesEnOrdre(taches: readonly VueTache[]): readonly VueTache[] {
  return [...taches].sort(
    (une, autre) => Number(autre.enRetard) - Number(une.enRetard) || une.echeance.localeCompare(autre.echeance),
  );
}

/**
 * Les bornes d'une période autour d'un jour (« AAAA-MM-JJ ») : la semaine du lundi au dimanche, ou le mois civil.
 * Le calcul se fait en dates civiles, sans fuseau : un jour n'a pas d'heure.
 */
export function bornesDe(choix: ChoixDePeriode, jour: string): Periode {
  const [annee, mois, quantieme] = jour.split('-').map(Number);
  const date = new Date(Date.UTC(annee, mois - 1, quantieme));
  if (choix === 'mois') {
    return { du: civil(new Date(Date.UTC(annee, mois - 1, 1))), au: civil(new Date(Date.UTC(annee, mois, 0))) };
  }
  const decalage = (date.getUTCDay() + 6) % 7;
  const lundi = new Date(Date.UTC(annee, mois - 1, quantieme - decalage));
  return { du: civil(lundi), au: civil(new Date(Date.UTC(annee, mois - 1, quantieme - decalage + 6))) };
}

function civil(date: Date): string {
  return date.toISOString().slice(0, 10);
}

/** Des minutes en heures lisibles : « 7 h 30 », « 0 h », « −1 h 15 » pour un écart négatif. */
export function enHeures(minutes: number): string {
  const signe = minutes < 0 ? '−' : '';
  const absolues = Math.abs(Math.round(minutes));
  const reste = absolues % 60;
  return `${signe}${Math.floor(absolues / 60)} h${reste ? ` ${String(reste).padStart(2, '0')}` : ''}`;
}

/**
 * Lectures de l'accueil par rôle (US-573, maquette E01; ADR-0181, note 6) : « Ma journée » et le tableau de
 * coordination.
 *
 * <p>Toutes passent par des adresses existantes, sauf « mes brouillons » (Q-E01-1), seul ajout d'API de l'écran.
 * Aucune n'annonce son échec : chaque carte dit elle-même qu'elle n'a pu être lue, avec le motif du serveur, et
 * une carte en panne ne couvre pas l'écran de messages d'erreur pour un résumé.
 */
@Injectable({ providedIn: 'root' })
export class ServiceDeLAccueil {
  private readonly http = inject(HttpClient);

  /** Son agenda du jour. */
  async interventionsDuJour(jour: string): Promise<readonly Occurrence[]> {
    const agenda = await this.lire<Agenda>('/api/planification/agenda', new HttpParams().set('vue', 'JOUR').set('jour', jour));
    return occurrencesDuJour(agenda);
  }

  /** Ses tâches ouvertes — à faire et en cours —, lues au serveur par état plutôt que filtrées sur une page. */
  async mesTaches(moi: string): Promise<readonly VueTache[]> {
    const parEtat = (etat: string) =>
      this.lire<Page<VueTache>>('/api/taches', new HttpParams().set('assigneA', moi).set('etat', etat).set('taille', TACHES_MONTREES));
    const [aFaire, enCours] = await Promise.all([parEtat('A_FAIRE'), parEtat('EN_COURS')]);
    return tachesEnOrdre([...aFaire.elements, ...enCours.elements]).slice(0, TACHES_MONTREES);
  }

  compteursDesTaches(): Promise<CompteursTaches> {
    return this.lire<CompteursTaches>('/api/taches/compteurs');
  }

  aDecider(): Promise<readonly VueATraiter[]> {
    return this.lire<VueATraiter[]>('/api/signatures/a-traiter');
  }

  mesBrouillons(): Promise<readonly BrouillonATerminer[]> {
    return this.lire<BrouillonATerminer[]>('/api/interventions/brouillons/miens');
  }

  /** Ouvre une tâche ponctuelle (Devis 5.7); un refus remonte à l'appelant, qui le dit dans le formulaire. */
  async ouvrirUneTache(usager: string, libelle: string, echeance: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi('/api/taches'), { usager, libelle, echeance }, { context: sansAnnonce() }),
    );
  }

  chargeDeTravail(periode: Periode, equipe: string | null): Promise<ChargeDeTravail> {
    return this.lire<ChargeDeTravail>('/api/charges/travail', avecLEquipe(periode, equipe));
  }

  suivi(periode: Periode, equipe: string | null, etat: string | null = null): Promise<SuiviDesInterventions> {
    const params = avecLEquipe(periode, equipe);
    return this.lire<SuiviDesInterventions>('/api/services-rendus/suivi-des-interventions', etat ? params.set('etat', etat) : params);
  }

  anomalies(equipe: string): Promise<VueAnomalies> {
    return this.lire<VueAnomalies>(`/api/planification/equipes/${encodeURIComponent(equipe)}/anomalies`);
  }

  compteursDesDemandes(): Promise<Readonly<Record<string, number>>> {
    return this.lire<Record<string, number>>('/api/demandes/compteurs');
  }

  private lire<T>(adresse: string, params = new HttpParams()): Promise<T> {
    return firstValueFrom(this.http.get<T>(urlApi(adresse), { params, context: sansAnnonce() }));
  }
}

function sansAnnonce(): HttpContext {
  return new HttpContext().set(SANS_ANNONCE, true);
}

function avecLEquipe(periode: Periode, equipe: string | null): HttpParams {
  const params = new HttpParams().set('du', periode.du).set('au', periode.au);
  return equipe ? params.set('equipe', equipe) : params;
}
