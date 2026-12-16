import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export type Statut = 'TRAITE' | 'EN_ERREUR' | 'REJETE';

export interface VueFlux {
  readonly code: string;
  readonly direction: string;
  readonly sources: readonly string[];
  readonly recus: number;
  readonly traites: number;
  readonly enErreur: number;
  readonly rejetes: number;
  readonly doublons: number;
  readonly reprises: number;
  readonly delaiMoyenMs: number | null;
  readonly delaiMaximalMs: number | null;
  readonly dernierRecu: string | null;
}

export interface VueAlerte {
  readonly flux: string;
  readonly nature: 'ERREURS' | 'REJETS' | 'SILENCE';
  readonly texte: string;
}

export interface VueTableau {
  readonly du: string;
  readonly au: string;
  readonly flux: readonly VueFlux[];
  readonly alertes: readonly VueAlerte[];
}

export interface VueMessage {
  readonly identifiant: string;
  readonly flux: string;
  readonly source: string;
  readonly type: string;
  readonly identifiantDeMessage: string;
  readonly version: string;
  readonly recuLe: string;
  readonly statut: string;
  readonly libelleStatut: string;
  readonly accuse: string;
  readonly codeDErreur: string | null;
  readonly description: string;
  readonly doublons: number;
  readonly reprises: number;
  readonly delaiMs: number | null;
  readonly peutEtreRepris: boolean;
}

export interface VueTraitement {
  readonly statut: string;
  readonly libelleStatut: string;
  readonly accuse: string;
  readonly codeDErreur: string | null;
  readonly libelleDErreur: string | null;
  readonly segment: string;
  readonly description: string;
  readonly par: string;
  readonly le: string;
}

export interface VueDetail {
  readonly message: VueMessage;
  readonly traitements: readonly VueTraitement[];
}

export interface VueChangement {
  readonly identifiant: string;
  readonly usager: string;
  readonly nomUsager: string;
  readonly nature: string;
  readonly libelleNature: string;
  readonly proposeUneSuspension: boolean;
  readonly survenue: string;
  readonly source: string;
  readonly signaleLe: string;
  readonly aDecider: boolean;
  readonly issue: string | null;
  readonly suspension: string | null;
  readonly motif: string | null;
  readonly decidePar: string | null;
  readonly decideLe: string | null;
  readonly annulation: VueAnnulation | null;
}

/** L'annulation par la source (A11, A13), et la prise en acte de l'équipe s'il en est une (US-465). */
export interface VueAnnulation {
  readonly source: string;
  readonly le: string;
  readonly motif: string | null;
  readonly par: string | null;
  readonly priseLe: string | null;
}

export interface CommandeSuspension {
  readonly motif: string;
  readonly precision: string | null;
  readonly du: string;
  readonly au: string | null;
  readonly services: readonly string[];
}

/** Un fait reçu d'I-CLSC tel que l'équipe le voit (critère 19.8, ADR-0112). */
export interface VueFaitICLSC {
  readonly identifiant: string;
  readonly usager: string;
  readonly nomUsager: string;
  readonly nature: string;
  readonly libelleNature: string;
  readonly identifiantICLSC: string;
  readonly objet: string;
  readonly survenu: string;
  readonly codeDeService: string;
  readonly detail: string;
  readonly recuLe: string;
  readonly aDecider: boolean;
  readonly issue: string | null;
  readonly motif: string | null;
  readonly decidePar: string | null;
  readonly decideLe: string | null;
}

/** Suivi des interfaces HL7 v2 et changements de situation reçus (critères 19.12 et 5.4, ADR-0063). */
@Injectable({ providedIn: 'root' })
export class ServiceInterfaces {
  private readonly http = inject(HttpClient);

  tableau(jours: number): Promise<VueTableau> {
    return firstValueFrom(this.http.get<VueTableau>(urlApi('/api/interfaces/suivi'),
      { params: new HttpParams().set('jours', jours) }));
  }

  messages(jours: number, flux: string, statut: Statut | ''): Promise<VueMessage[]> {
    let params = new HttpParams().set('jours', jours);
    params = flux ? params.set('flux', flux) : params;
    params = statut ? params.set('statut', statut) : params;
    return firstValueFrom(this.http.get<VueMessage[]>(urlApi('/api/interfaces/messages'), { params }));
  }

  detail(message: string): Promise<VueDetail> {
    return firstValueFrom(this.http.get<VueDetail>(urlApi(`/api/interfaces/messages/${encodeURIComponent(message)}`)));
  }

  /** Le contenu du message, qui nomme des usagers : sa lecture est journalisée. */
  contenu(message: string): Promise<{ identifiant: string; segments: string[] }> {
    return firstValueFrom(this.http.get<{ identifiant: string; segments: string[] }>(
      urlApi(`/api/interfaces/messages/${encodeURIComponent(message)}/contenu`)));
  }

  reprendre(message: string): Promise<VueDetail> {
    return firstValueFrom(this.http.post<VueDetail>(
      urlApi(`/api/interfaces/messages/${encodeURIComponent(message)}/reprise`), {}));
  }

  changements(aDecider: boolean): Promise<VueChangement[]> {
    return firstValueFrom(this.http.get<VueChangement[]>(urlApi('/api/interfaces/changements-de-situation'),
      { params: new HttpParams().set('aDecider', aDecider) }));
  }

  suspendre(changement: string, commande: CommandeSuspension): Promise<VueChangement> {
    return firstValueFrom(this.http.post<VueChangement>(
      urlApi(`/api/interfaces/changements-de-situation/${encodeURIComponent(changement)}/suspension`), commande));
  }

  faitsICLSC(aDecider: boolean): Promise<VueFaitICLSC[]> {
    return firstValueFrom(this.http.get<VueFaitICLSC[]>(urlApi('/api/interfaces/iclsc/faits'),
      { params: new HttpParams().set('aDecider', aDecider) }));
  }

  accepterFaitICLSC(fait: string, motif: string | null): Promise<VueFaitICLSC> {
    return firstValueFrom(this.http.post<VueFaitICLSC>(
      urlApi(`/api/interfaces/iclsc/faits/${encodeURIComponent(fait)}/acceptation`), { motif }));
  }

  ecarterFaitICLSC(fait: string, motif: string): Promise<VueFaitICLSC> {
    return firstValueFrom(this.http.post<VueFaitICLSC>(
      urlApi(`/api/interfaces/iclsc/faits/${encodeURIComponent(fait)}/ecart`), { motif }));
  }

  /** Prendre acte de l'annulation par la source : rien n'est repris d'office. */
  prendreActe(changement: string, motif: string): Promise<VueChangement> {
    return firstValueFrom(this.http.post<VueChangement>(
      urlApi(`/api/interfaces/changements-de-situation/${encodeURIComponent(changement)}/prise-en-acte`), { motif }));
  }

  ecarter(changement: string, motif: string): Promise<VueChangement> {
    return firstValueFrom(this.http.post<VueChangement>(
      urlApi(`/api/interfaces/changements-de-situation/${encodeURIComponent(changement)}/ecart`), { motif }));
  }
}

/** Un délai en clair : « 850 ms », « 12 s », « 3 min », ou « — » s'il est inconnu. */
export function delaiEnClair(millisecondes: number | null | undefined): string {
  if (millisecondes === null || millisecondes === undefined) {
    return '—';
  }
  if (millisecondes < 1000) {
    return `${millisecondes} ms`;
  }
  const secondes = Math.round(millisecondes / 1000);
  return secondes < 120 ? `${secondes} s` : `${Math.round(secondes / 60)} min`;
}
