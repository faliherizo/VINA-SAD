import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ARRIERE_PLAN } from '../../noyau/session';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_SOUTIEN } from './libelles-service-soutien';
import { regionDuDocument } from '../../noyau/formats-regionaux';

export type PorteeDuSoutien = 'CONFIGURATION' | 'JOURNAL';
export type SituationDeLAcces = 'EN_ATTENTE' | 'EN_COURS' | 'REFUSE' | 'REVOQUE' | 'EXPIRE';

export interface VuePortee {
  readonly code: PorteeDuSoutien;
  readonly libelle: string;
}

export interface VueDecision {
  readonly nature: 'APPROBATION' | 'REFUS' | 'REVOCATION';
  readonly par: string;
  readonly motif: string | null;
  readonly le: string;
}

/** Un accès de soutien (Devis 16.7, ADR-0037) : demande, situation, bornes et décisions. */
export interface AccesDeSoutien {
  readonly identifiant: string;
  readonly etablissement: string;
  readonly demandeur: string;
  readonly motif: string;
  readonly referenceDuBillet: string;
  readonly portees: readonly VuePortee[];
  readonly heuresDemandees: number;
  readonly demandeLe: string;
  readonly situation: SituationDeLAcces;
  readonly situationEnClair: string;
  readonly debut: string | null;
  readonly fin: string | null;
  /** Échéance à l'heure de l'établissement, sans fuseau (« 2026-11-19T12:00:00 »). */
  readonly echeanceLocale: string | null;
  readonly fuseau: string;
  readonly decisions: readonly VueDecision[];
}

export interface ActeDuSoutien {
  readonly identifiant: string;
  readonly portee: PorteeDuSoutien;
  readonly libelle: string;
  readonly auteur: string;
  readonly survenuLe: string;
}

export interface NouvelleDemande {
  readonly motif: string;
  readonly referenceDuBillet: string;
  readonly portees: readonly PorteeDuSoutien[];
  readonly heures: number;
}

export interface ParametresLus {
  readonly module: string;
  readonly valeurs: Readonly<Record<string, string>>;
}

export interface EntreeLue {
  readonly survenuA: string;
  readonly auteur: string;
  readonly roles: readonly string[];
  readonly acte: string;
  readonly libelleActe: string;
  readonly reussi: boolean;
  readonly dureeMillisecondes: number;
}

export interface PageDeJournal {
  readonly elements: readonly EntreeLue[];
  readonly numeroPage: number;
  readonly taillePage: number;
  readonly total: number;
}

/** Les deux portées offertes, dans l'ordre de l'écran. */
export const PORTEES = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_SOUTIEN> = livre(LIBELLES_SERVICE_SOUTIEN)): readonly VuePortee[] => ([
  { code: 'CONFIGURATION', get libelle() { return traduire('ecran.service-soutien.parametres-en-vigueur-de-l-etablissement'); } },
  { code: 'JOURNAL', get libelle() { return traduire('ecran.service-soutien.journal-d-utilisation-sans-l-usager-concerne'); } },
]);

const ADMINISTRATION = '/api/administration/soutien/acces';

/** Adresses de l'accès de soutien : côté établissement et côté exploitation. */
@Injectable({ providedIn: 'root' })
export class ServiceSoutien {
  private readonly http = inject(HttpClient);

  acces(): Promise<AccesDeSoutien[]> {
    return firstValueFrom(this.http.get<AccesDeSoutien[]>(urlApi(ADMINISTRATION)));
  }

  /** Lu par le bandeau à chaque ouverture : ne compte pas comme activité de la session (ADR-0025). */
  enCours(): Promise<AccesDeSoutien[]> {
    return firstValueFrom(
      this.http.get<AccesDeSoutien[]>(urlApi(`${ADMINISTRATION}/en-cours`), {
        headers: ARRIERE_PLAN,
      }),
    );
  }

  actes(acces: string): Promise<ActeDuSoutien[]> {
    return firstValueFrom(this.http.get<ActeDuSoutien[]>(urlApi(`${ADMINISTRATION}/${encodeURIComponent(acces)}/actes`)));
  }

  approuver(acces: string, heures: number | null): Promise<AccesDeSoutien> {
    return firstValueFrom(
      this.http.post<AccesDeSoutien>(urlApi(`${ADMINISTRATION}/${encodeURIComponent(acces)}/approbation`), { heures }),
    );
  }

  refuser(acces: string, motif: string): Promise<AccesDeSoutien> {
    return firstValueFrom(
      this.http.post<AccesDeSoutien>(urlApi(`${ADMINISTRATION}/${encodeURIComponent(acces)}/refus`), { motif }),
    );
  }

  revoquer(acces: string, motif: string): Promise<AccesDeSoutien> {
    return firstValueFrom(
      this.http.post<AccesDeSoutien>(urlApi(`${ADMINISTRATION}/${encodeURIComponent(acces)}/revocation`), { motif }),
    );
  }

  demandes(): Promise<AccesDeSoutien[]> {
    return firstValueFrom(this.http.get<AccesDeSoutien[]>(urlApi('/api/exploitation/soutien')));
  }

  demander(etablissement: string, demande: NouvelleDemande): Promise<AccesDeSoutien> {
    return firstValueFrom(
      this.http.post<AccesDeSoutien>(
        urlApi(`/api/exploitation/etablissements/${encodeURIComponent(etablissement)}/soutien`),
        demande,
      ),
    );
  }

  configuration(etablissement: string, acces: string): Promise<ParametresLus[]> {
    return firstValueFrom(this.http.get<ParametresLus[]>(urlApi(`${sousLAcces(etablissement, acces)}/configuration`)));
  }

  journal(etablissement: string, acces: string, page = 0): Promise<PageDeJournal> {
    return firstValueFrom(
      this.http.get<PageDeJournal>(urlApi(`${sousLAcces(etablissement, acces)}/journal`), {
        params: new HttpParams().set('page', page),
      }),
    );
  }
}

function sousLAcces(etablissement: string, acces: string): string {
  return `/api/exploitation/etablissements/${encodeURIComponent(etablissement)}/soutien/${encodeURIComponent(acces)}`;
}

/** L'échéance dite à l'heure de l'établissement, avec son fuseau : « 19 novembre 2026, 12 h 00 (America/Toronto) ». */
export function echeanceEnClair(acces: AccesDeSoutien, traduire: Traduction<keyof typeof LIBELLES_SERVICE_SOUTIEN> = livre(LIBELLES_SERVICE_SOUTIEN)): string {
  if (!acces.echeanceLocale) {
    return traduire('ecran.service-soutien.aucune-echeance-tant-que-l-etablissement');
  }
  const [jour, heure] = acces.echeanceLocale.split('T');
  const [annee, mois, quantieme] = (jour ?? '').split('-').map(Number);
  const [heures, minutes] = (heure ?? '').split(':');
  const date = new Date(Date.UTC(annee ?? 1970, (mois ?? 1) - 1, quantieme ?? 1));
  const enLettres = new Intl.DateTimeFormat(regionDuDocument(), { day: 'numeric', month: 'long', year: 'numeric', timeZone: 'UTC' })
    .format(date);
  return traduire('ecran.service-soutien.h-heure-de-l-etablissement', { enLettres, heures, minutes, fuseau: acces.fuseau });
}

/** Ce que l'accès permet de lire, en une phrase. */
export function porteesEnClair(acces: AccesDeSoutien): string {
  return acces.portees.map((portee) => portee.libelle).join(' · ');
}
