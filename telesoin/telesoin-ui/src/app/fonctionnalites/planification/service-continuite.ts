import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Assignation, ChoixAffiche, Conflit, Occurrence } from './service-planification';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_CONTINUITE } from './libelles-service-continuite';

/** Référentiels de la continuité (ADR-0044), administrés à l'écran Référentiels. */
export const MOTIF_DE_TRANSFERT = 'motif-de-transfert';
export const MOTIF_DE_SUSPENSION = 'motif-de-suspension';

export interface OccurrenceARemplacer {
  readonly occurrence: Occurrence;
  /** L'intervenant est absent, hors horaire ou en pause à ce moment : à confier à quelqu'un d'autre. */
  readonly indisponible: boolean;
}

export interface Remplacant {
  readonly intervenant: string;
  /** Faux si un conflit bloquant l'écarte; la décision reste humaine. */
  readonly proposable: boolean;
  readonly conflits: readonly Conflit[];
  /** Le territoire du remplaçant est celui de l'intervention (US-598). */
  readonly memeTerritoire: boolean;
  /** Trajet estimé jusqu'au lieu de l'intervention, en minutes; absent si l'information n'est pas disponible. */
  readonly trajetMinutes?: number;
}

export interface Reprise {
  readonly le: string;
  readonly note: string | null;
  readonly par: string;
  readonly enregistreeA: string;
}

export interface Suspension {
  readonly identifiant: string;
  readonly usager: string;
  readonly motif: ChoixAffiche;
  readonly precision: string | null;
  readonly du: string;
  readonly au: string | null;
  readonly services: readonly ChoixAffiche[];
  readonly par: string;
  readonly le: string;
  readonly enCours: boolean;
  readonly reprise: Reprise | null;
  readonly nombreSuspendues: number;
  readonly nombreReprises: number;
  readonly occurrences: readonly Occurrence[];
}

export interface ElementDeCharge {
  readonly nature: string;
  readonly libelleNature: string;
  readonly identifiant: string;
  readonly usager: string | null;
  readonly libelle: string;
  readonly transferable: boolean;
  /** Pourquoi l'élément reste en place, ou rien s'il passe. */
  readonly empechement: string | null;
  readonly avertissements: readonly Conflit[];
}

export interface ApercuDeTransfert {
  readonly sortant: string;
  readonly entrant: string;
  readonly usager: string | null;
  readonly dateDEffet: string;
  readonly enBloc: boolean;
  readonly elements: readonly ElementDeCharge[];
  readonly transferables: number;
  readonly laissesEnPlace: number;
  readonly avertissements: number;
  /** Ce que le transfert ne peut pas déplacer pour la personne, dit pour que rien ne paraisse oublié. */
  readonly naturesNonOffertes: readonly string[];
  /** Dernier jour d'un transfert temporaire (US-584), ou rien sans terme. */
  readonly jusquAu: string | null;
  /**
   * Vrai si une occurrence est bloquée et que la personne peut y déroger avec un motif (US-585) : le serveur seul en
   * décide; l'écran n'offre la dérogation que dans ce cas.
   */
  readonly derogeable: boolean;
}

export interface Transfert {
  readonly identifiant: string;
  readonly sortant: string;
  readonly entrant: string;
  readonly usager: string | null;
  readonly dateDEffet: string;
  readonly enBloc: boolean;
  readonly motif: ChoixAffiche;
  readonly precision: string | null;
  readonly motifDAcceptation: string | null;
  readonly par: string;
  readonly le: string;
  readonly transferes: number;
  readonly laissesEnPlace: number;
  readonly elements: readonly ElementDeCharge[];
  /** Dernier jour d'un transfert temporaire (US-584), ou rien sans terme. */
  readonly jusquAu: string | null;
  /** Le transfert temporaire que celui-ci rend, ou rien. */
  readonly retourDe: string | null;
  /** Vrai si ce transfert temporaire a déjà été rendu. */
  readonly rendu: boolean;
}

/** Ce que la continuité propose pour une absence, selon le seuil de son type (US-584, ADR-0186). */
export type VoieDeContinuite = 'TRANSFERT_TEMPORAIRE' | 'REAFFECTATION_A_L_OCCURRENCE';

export interface PropositionDeContinuite {
  readonly absence: string;
  readonly intervenant: string;
  readonly type: ChoixAffiche;
  readonly du: string;
  readonly au: string;
  readonly jours: number;
  readonly seuil: number;
  readonly voie: VoieDeContinuite;
  /** Jours à réaffecter une intervention à la fois — le jour en cours compris —, ou rien. */
  readonly reaffecterDu: string | null;
  readonly reaffecterAu: string | null;
  /** Jours que couvrirait le transfert temporaire proposé, ou rien. */
  readonly transfererDu: string | null;
  readonly transfererAu: string | null;
}

export interface CommandeRetour {
  readonly motif: string;
  readonly precision: string | null;
  readonly motifDAcceptation: string | null;
  /** Lever les conflits bloquants avec le motif donné (US-585); jamais vrai sans le geste exprès. */
  readonly derogation: boolean;
}

export interface CommandeRemplacement {
  readonly sortant: string;
  readonly entrant: string;
  readonly motif: string;
  readonly precision: string | null;
  readonly toutesLesOccurrencesAVenir: boolean;
  readonly motifDAcceptation: string | null;
  /** Lever les conflits bloquants du remplaçant avec le motif donné (US-585); jamais vrai sans le geste exprès. */
  readonly derogation: boolean;
}

export interface CommandeSuspension {
  readonly motif: string;
  readonly precision: string | null;
  readonly du: string;
  readonly au: string | null;
  /** Vide : tous les services de l'usager. */
  readonly services: readonly string[];
}

export interface CommandeTransfert {
  readonly sortant: string;
  readonly entrant: string;
  /** Rien : le transfert en bloc de toute la charge de l'intervenant. */
  readonly usager: string | null;
  readonly dateDEffet: string;
  readonly motif: string;
  readonly precision: string | null;
  readonly motifDAcceptation: string | null;
  /** Dernier jour d'un transfert temporaire; rien pour un transfert sans terme. */
  readonly jusquAu: string | null;
  /** Faire passer les occurrences bloquées en levant leurs conflits avec le motif donné (US-585). */
  readonly derogation: boolean;
}

/**
 * Continuité des suivis (critères 2.7, 5.5, 5.11 et 5.12 du Devis, ADR-0044) : remplacer un intervenant
 * sur ses interventions à venir, suspendre puis reprendre les services d'un usager, transférer une charge
 * après en avoir vu l'aperçu. Chaque geste est motivé et s'ajoute à l'historique; rien ne s'efface.
 */
@Injectable({ providedIn: 'root' })
export class ServiceContinuite {
  private readonly http = inject(HttpClient);

  aRemplacer(intervenant: string, du: string | null, au: string | null): Promise<OccurrenceARemplacer[]> {
    let params = new HttpParams();
    params = du ? params.set('du', du) : params;
    params = au ? params.set('au', au) : params;
    return firstValueFrom(this.http.get<OccurrenceARemplacer[]>(
      urlApi(`/api/planification/intervenants/${encodeURIComponent(intervenant)}/occurrences-a-remplacer`),
      { params },
    ));
  }

  remplacants(occurrence: string, sortant: string): Promise<Remplacant[]> {
    return firstValueFrom(this.http.get<Remplacant[]>(
      urlApi(`/api/planification/occurrences/${encodeURIComponent(occurrence)}/remplacants`),
      { params: new HttpParams().set('sortant', sortant) },
    ));
  }

  remplacer(occurrence: string, commande: CommandeRemplacement): Promise<Assignation> {
    return firstValueFrom(this.http.post<Assignation>(
      urlApi(`/api/planification/occurrences/${encodeURIComponent(occurrence)}/remplacement`), commande,
    ));
  }

  suspendre(usager: string, commande: CommandeSuspension): Promise<Suspension> {
    return firstValueFrom(this.http.post<Suspension>(urlSuspensions(usager), commande));
  }

  suspensions(usager: string): Promise<Suspension[]> {
    return firstValueFrom(this.http.get<Suspension[]>(urlSuspensions(usager)));
  }

  reprendre(suspension: string, le: string, note: string | null): Promise<Suspension> {
    return firstValueFrom(this.http.post<Suspension>(
      urlApi(`/api/planification/suspensions/${encodeURIComponent(suspension)}/reprise`), { le, note },
    ));
  }

  /** L'aperçu d'un transfert : rien n'est écrit. */
  apercu(commande: CommandeTransfert): Promise<ApercuDeTransfert> {
    return firstValueFrom(this.http.post<ApercuDeTransfert>(urlApi('/api/planification/transferts/apercu'), commande));
  }

  transferer(commande: CommandeTransfert): Promise<Transfert> {
    return firstValueFrom(this.http.post<Transfert>(urlApi('/api/planification/transferts'), commande));
  }

  /** Rend un transfert temporaire à l'intervenant de retour (US-584). */
  rendre(transfert: string, commande: CommandeRetour): Promise<Transfert> {
    return firstValueFrom(this.http.post<Transfert>(
      urlApi(`/api/planification/transferts/${encodeURIComponent(transfert)}/retour`), commande,
    ));
  }

  /** Les absences en cours ou à venir d'un intervenant, chacune avec la voie que propose le seuil de son type. */
  propositions(intervenant: string): Promise<PropositionDeContinuite[]> {
    return firstValueFrom(this.http.get<PropositionDeContinuite[]>(
      urlApi(`/api/planification/intervenants/${encodeURIComponent(intervenant)}/propositions-de-continuite`),
    ));
  }

  /** Les transferts de l'établissement, ou ceux qui ont touché cet usager. */
  transferts(usager?: string): Promise<Transfert[]> {
    const params = usager ? new HttpParams().set('usager', usager) : new HttpParams();
    return firstValueFrom(this.http.get<Transfert[]>(urlApi('/api/planification/transferts'), { params }));
  }
}

function urlSuspensions(usager: string): string {
  return urlApi(`/api/planification/usagers/${encodeURIComponent(usager)}/suspensions`);
}

/** Le refus du serveur en clair (« detail » d'un problem+json), ou un message de repli. */
export function refusDeContinuite(erreur: unknown, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CONTINUITE> = livre(LIBELLES_SERVICE_CONTINUITE)): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail = erreur.error?.detail;
    if (typeof detail === 'string' && detail.trim()) {
      return detail;
    }
    if (erreur.status === 403) {
      return traduire('ecran.service-continuite.vous-n-avez-pas-la-permission-de-faire');
    }
    if (erreur.status === 404) {
      return traduire('ecran.service-continuite.cet-intervenant-cet-usager');
    }
  }
  return traduire('ecran.service-continuite.le-serveur-a-refuse-la-demande');
}

/** La période d'une suspension en clair : « du 2026-11-24 au 2026-11-30 », ou « à compter du … ». */
export function periodeEnClair(suspension: Suspension, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CONTINUITE> = livre(LIBELLES_SERVICE_CONTINUITE)): string {
  return suspension.au ? traduire('ecran.service-continuite.du', { du: suspension.du, au: suspension.au }) : traduire('ecran.service-continuite.a-compter-du-jusqu-a-la-reprise', { du: suspension.du });
}

/** Les avertissements que l'aperçu relève, à accepter avec un motif avant d'exécuter. */
export function avertissementsDeLApercu(apercu: ApercuDeTransfert): Conflit[] {
  return apercu.elements.filter((element) => element.transferable).flatMap((element) => element.avertissements);
}
