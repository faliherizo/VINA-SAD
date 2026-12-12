import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Choix } from '../organisation/service-organisation';
import type { Suggestion } from '../../partage/champ-autocompletion';
import { ConsigneSignalee } from '../../partage/consignes-signalees';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_PLANIFICATION } from './libelles-service-planification';
import type { VueAnomalies } from './anomalies-de-planification';

/** Référentiels de la planification (ADR-0040), administrés à l'écran Référentiels. */
export const MODE_D_INTERVENTION = 'mode-d-intervention';
export const PRIORITE_D_INTERVENTION = 'priorite-d-intervention';
export const COMPETENCE = 'competence';
export const SERVICE_OFFERT = 'service-offert';

export type Etendue = 'JOUR' | 'SEMAINE';
export type Statut = 'PREVUE' | 'DEPLACEE' | 'ANNULEE';

export interface ChoixAffiche {
  readonly id: string;
  readonly code: string | null;
  readonly libelle: string;
}

export interface Participant {
  readonly intervenant: string;
  readonly motifDAcceptation: string | null;
  readonly avertissementsAcceptes: readonly string[];
}

export interface Occurrence {
  readonly identifiant: string;
  readonly intervention: string;
  readonly jour: string;
  readonly debut: string;
  readonly fin: string;
  readonly debutLocal: string;
  readonly dureeMinutes: number;
  readonly mode: ChoixAffiche;
  readonly service: ChoixAffiche;
  readonly priorite: ChoixAffiche;
  readonly lieu: string;
  readonly usager: { readonly identifiant: string; readonly nom: string } | null;
  readonly equipe: ChoixAffiche;
  readonly participants: readonly Participant[];
  readonly competencesRequises: readonly string[];
  /** Toujours accompagné de son libellé : l'information ne tient pas à une couleur. */
  readonly statut: Statut;
  readonly libelleStatut: string;
  readonly motifAnnulation: string | null;
  readonly recurrence: string;
  /** Consignes de sécurité en vigueur de l'usager (critère 3.5, ADR-0051); absentes d'une ancienne réponse. */
  readonly consignes?: readonly ConsigneSignalee[];
}

export interface JourDAgenda {
  readonly date: string;
  readonly libelle: string;
  readonly occurrences: readonly Occurrence[];
}

export interface Agenda {
  readonly portee: string;
  readonly vue: Etendue;
  readonly du: string;
  readonly au: string;
  readonly fuseau: string;
  readonly jours: readonly JourDAgenda[];
}

export interface EquipeDePlanification {
  readonly identifiant: string;
  readonly libelle: string;
  readonly membres: readonly string[];
}

export interface Conflit {
  readonly intervenant: string;
  readonly nature: string;
  readonly gravite: 'AVERTISSEMENT' | 'BLOCAGE';
  readonly libelle: string;
  readonly detail: string;
}

/**
 * Un déplacement consigné de l'occurrence (critères 5.3 et 5.5, ADR-0184) : périodes en heure locale de
 * l'établissement, auteur, instant, motif et conflits acceptés — levés par dérogation si l'un bloquait (US-585).
 */
export interface DeplacementConsigne {
  readonly quitte: string;
  readonly nouvelle: string;
  readonly par: string;
  readonly le: string;
  readonly motif: string | null;
  readonly derogation: boolean;
  readonly conflits: readonly Conflit[];
}

export interface Assignation {
  readonly occurrences: readonly Occurrence[];
  readonly avertissementsAcceptes: readonly Conflit[];
}

export interface Intervention {
  readonly identifiant: string;
  readonly recurrence: string;
  readonly regleRfc5545: string | null;
  readonly occurrences: readonly Occurrence[];
}

export interface Competence {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
  readonly attribueePar: string;
  readonly attribueeA: string;
  /** Dernier jour de validité (US-582), ou rien : sans échéance. */
  readonly valideJusquau?: string | null;
  readonly echue?: boolean;
}

/** Une ligne du relevé des échéances (US-582) : `jours` est négatif si la compétence est échue. */
export interface Echeance {
  readonly intervenant: string;
  readonly competence: string;
  readonly code: string;
  readonly libelle: string;
  readonly valideJusquau: string;
  readonly etat: 'ECHUE' | 'A_ECHOIR';
  readonly jours: number;
}

export interface ReleveDesEcheances {
  readonly aujourdHui: string;
  readonly horizon: number;
  readonly echeances: readonly Echeance[];
}

export interface CompetencesDeLIntervenant {
  readonly intervenant: string;
  readonly competences: readonly Competence[];
}

export interface UsagerTrouve {
  readonly identifiant: string;
  readonly nomAffichage: string;
}

/** Un usager proposé par le registre : ce qui le distingue d'un homonyme, sans plus. */
interface UsagerSuggere extends UsagerTrouve {
  readonly dateDeNaissance: string | null;
  readonly numeroDeDossier: string | null;
}

export interface CommandeDeRecurrence {
  readonly frequence: 'QUOTIDIENNE' | 'HEBDOMADAIRE';
  readonly intervalle: number;
  readonly jours: readonly string[];
  readonly jusquAu: string | null;
  readonly nombre: number | null;
}

export interface CommandeDIntervention {
  readonly equipe: string;
  readonly usager: string | null;
  readonly service: string;
  readonly mode: string;
  readonly priorite: string;
  readonly lieu: string;
  readonly dureeMinutes: number;
  readonly fenetreDebut: string;
  readonly fenetreFin: string;
  readonly premierJour: string;
  readonly recurrence: CommandeDeRecurrence | null;
  readonly competences: readonly string[];
  readonly demande: null;
  readonly plan: null;
}

/**
 * Le lieu d'intervention par défaut d'un usager à un jour : l'adresse de son milieu de vie (addenda 1, Q15;
 * ADR-0172); vide s'il n'en a pas de déclaré ce jour-là.
 */
export interface LieuParDefaut {
  readonly usager: string;
  readonly jour: string;
  readonly milieu?: string | null;
  readonly adresse?: string | null;
  readonly depuis?: string | null;
}

/**
 * Le refus d'une assignation en conflit : 409 s'il ne faut qu'un motif, 422 si un conflit bloque. `derogeable` : la
 * personne peut lever le blocage par une dérogation motivée (US-585); le serveur seul en décide.
 */
export interface RefusDAssignation {
  readonly bloquee: boolean;
  readonly derogeable: boolean;
  readonly conflits: readonly Conflit[];
}

/**
 * Planification des interventions et agenda unifié (critères 5.2, 5.3 et 5.8 du Devis, ADR-0040). Les
 * heures circulent en heures locales de l'établissement : c'est le serveur qui les convertit à son
 * fuseau, jamais le navigateur.
 */
@Injectable({ providedIn: 'root' })
export class ServicePlanification {
  private readonly http = inject(HttpClient);

  /** Son agenda, ou celui d'un intervenant de ses équipes. */
  agenda(vue: Etendue, jour?: string, intervenant?: string): Promise<Agenda> {
    let params = new HttpParams().set('vue', vue);
    params = jour ? params.set('jour', jour) : params;
    params = intervenant ? params.set('intervenant', intervenant) : params;
    return firstValueFrom(this.http.get<Agenda>(urlApi('/api/planification/agenda'), { params }));
  }

  agendaDeLEquipe(equipe: string, vue: Etendue, jour?: string): Promise<Agenda> {
    let params = new HttpParams().set('vue', vue);
    params = jour ? params.set('jour', jour) : params;
    return firstValueFrom(
      this.http.get<Agenda>(urlApi(`/api/planification/equipes/${encodeURIComponent(equipe)}/agenda`), { params }),
    );
  }

  /**
   * Une occurrence par son identifiant, telle que l'agenda la montre (US-575, Q-E01-2) : l'agenda s'ouvre sur elle
   * depuis son adresse. Introuvable (404) hors de la portée de la personne.
   */
  occurrence(identifiant: string): Promise<Occurrence> {
    return firstValueFrom(this.http.get<Occurrence>(
      urlApi(`/api/planification/occurrences/${encodeURIComponent(identifiant)}`),
    ));
  }

  /** Les déplacements consignés de l'occurrence, du plus ancien au plus récent, sous les droits de l'occurrence. */
  deplacements(identifiant: string): Promise<DeplacementConsigne[]> {
    return firstValueFrom(this.http.get<DeplacementConsigne[]>(
      urlApi(`/api/planification/occurrences/${encodeURIComponent(identifiant)}/deplacements`),
    ));
  }

  /** Les anomalies de planification d'une équipe sur les sept jours à venir (critère 6.7, ADR-0072). */
  anomalies(equipe: string): Promise<VueAnomalies> {
    return firstValueFrom(this.http.get<VueAnomalies>(
      urlApi(`/api/planification/equipes/${encodeURIComponent(equipe)}/anomalies`),
    ));
  }

  equipes(): Promise<EquipeDePlanification[]> {
    return firstValueFrom(this.http.get<EquipeDePlanification[]>(urlApi('/api/planification/equipes')));
  }

  planifier(commande: CommandeDIntervention): Promise<Intervention> {
    return firstValueFrom(this.http.post<Intervention>(urlApi('/api/planification/interventions'), commande));
  }

  /** Le lieu proposé pour une intervention auprès de cet usager, au jour dit. */
  lieuParDefaut(usager: string, jour?: string): Promise<LieuParDefaut> {
    const params = jour ? new HttpParams().set('jour', jour) : new HttpParams();
    return firstValueFrom(this.http.get<LieuParDefaut>(
      urlApi(`/api/planification/usagers/${encodeURIComponent(usager)}/lieu-par-defaut`), { params },
    ));
  }

  /** `derogation` : lever les conflits bloquants avec le motif donné (US-585); jamais vrai sans le geste exprès. */
  assigner(occurrence: string, intervenants: readonly string[], toutesLesOccurrencesAVenir: boolean,
           motifDAcceptation: string | null, derogation = false): Promise<Assignation> {
    return firstValueFrom(this.http.post<Assignation>(
      urlApi(`/api/planification/occurrences/${encodeURIComponent(occurrence)}/assignation`),
      { intervenants, toutesLesOccurrencesAVenir, motifDAcceptation, derogation },
    ));
  }

  deplacer(occurrence: string, debut: string, motifDAcceptation: string | null, derogation = false): Promise<Occurrence> {
    return firstValueFrom(this.http.post<Occurrence>(
      urlApi(`/api/planification/occurrences/${encodeURIComponent(occurrence)}/deplacement`),
      { debut, motifDAcceptation, derogation },
    ));
  }

  annuler(occurrence: string, motif: string): Promise<Occurrence> {
    return firstValueFrom(this.http.post<Occurrence>(
      urlApi(`/api/planification/occurrences/${encodeURIComponent(occurrence)}/annulation`), { motif },
    ));
  }

  competences(intervenant: string): Promise<CompetencesDeLIntervenant> {
    return firstValueFrom(this.http.get<CompetencesDeLIntervenant>(urlCompetences(intervenant)));
  }

  /** `valideJusquau` : dernier jour de validité, ou rien pour une compétence sans échéance (US-582). */
  attribuer(intervenant: string, competence: string, valideJusquau: string | null = null): Promise<CompetencesDeLIntervenant> {
    return firstValueFrom(this.http.post<CompetencesDeLIntervenant>(urlCompetences(intervenant),
      { competence, valideJusquau }));
  }

  /** Le relevé des échéances des compétences de sa portée; sans `jours`, l'horizon de l'établissement (US-582). */
  echeances(jours?: number): Promise<ReleveDesEcheances> {
    const params = jours ? new HttpParams().set('jours', jours) : new HttpParams();
    return firstValueFrom(this.http.get<ReleveDesEcheances>(urlApi('/api/planification/competences/echeances'),
      { params }));
  }

  retirer(intervenant: string, competence: string): Promise<CompetencesDeLIntervenant> {
    return firstValueFrom(this.http.delete<CompetencesDeLIntervenant>(
      `${urlCompetences(intervenant)}/${encodeURIComponent(competence)}`,
    ));
  }

  referentiel(type: string): Promise<Choix[]> {
    return firstValueFrom(this.http.get<Choix[]>(urlApi(`/api/referentiels/${encodeURIComponent(type)}`)));
  }

  /** Les usagers du registre dont le nom commence ainsi. */
  /**
   * Les usagers du registre proposés au sélecteur de la planification (US-635, ADR-0239) : dès trois caractères du
   * nom, dix au plus, le seuil tenu aussi au serveur. La naissance distingue deux homonymes.
   */
  async suggererDesUsagers(saisie: string): Promise<readonly Suggestion[]> {
    const trouves = await firstValueFrom(this.http.get<readonly UsagerSuggere[]>(
      urlApi('/api/registre-usagers/recherche/suggestions'), { params: new HttpParams().set('saisie', saisie) },
    ));
    return trouves.map((usager) => ({
      valeur: usager.identifiant,
      libelle: usager.nomAffichage,
      details: [usager.dateDeNaissance, usager.numeroDeDossier].filter(Boolean).join(' · ') || undefined,
    }));
  }

  async rechercherDesUsagers(nom: string): Promise<UsagerTrouve[]> {
    const page = await firstValueFrom(this.http.get<{ elements: UsagerTrouve[] }>(
      urlApi('/api/registre-usagers/recherche'),
      { params: new HttpParams().set('nom', nom.trim()).set('page', 0).set('taille', 10) },
    ));
    return [...page.elements];
  }
}

/** Le même relevé en CSV, pour le tableur (US-582) : un lien, le navigateur le télécharge. */
export function adresseDesEcheancesEnCsv(jours: number): string {
  return `${urlApi('/api/planification/competences/echeances/csv')}?jours=${jours}`;
}

function urlCompetences(intervenant: string): string {
  return urlApi(`/api/planification/intervenants/${encodeURIComponent(intervenant)}/competences`);
}

/** Le refus de conflit que porte l'erreur, ou rien si c'est un autre refus. */
export function refusDAssignation(erreur: unknown): RefusDAssignation | null {
  if (!(erreur instanceof HttpErrorResponse) || (erreur.status !== 409 && erreur.status !== 422)) {
    return null;
  }
  const conflits = (erreur.error?.conflits ?? null) as Conflit[] | null;
  return conflits ? { bloquee: erreur.status === 422, derogeable: erreur.error?.derogeable === true, conflits } : null;
}

/** Le jour décalé d'un jour ou d'une semaine selon la vue; « 2026-11-24 » + 1 semaine = « 2026-12-01 ». */
export function decaler(jour: string, vue: Etendue, sens: number): string {
  const date = new Date(`${jour}T12:00:00Z`);
  date.setUTCDate(date.getUTCDate() + sens * (vue === 'SEMAINE' ? 7 : 1));
  return date.toISOString().slice(0, 10);
}

/** Les participants en clair : « inf.a, inf.b », ou « À assigner ». */
export function participantsEnClair(occurrence: Occurrence, traduire: Traduction<keyof typeof LIBELLES_SERVICE_PLANIFICATION> = livre(LIBELLES_SERVICE_PLANIFICATION)): string {
  return occurrence.participants.length === 0
    ? traduire('ecran.service-planification.a-assigner')
    : occurrence.participants.map((participant) => participant.intervenant).join(', ');
}

/** Un texte vide n'est pas un motif : il part comme « aucun ». */
export function texteOuRien(texte: string | null | undefined): string | null {
  return texte && texte.trim() ? texte.trim() : null;
}
