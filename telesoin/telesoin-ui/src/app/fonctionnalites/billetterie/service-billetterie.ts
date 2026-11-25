import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export type PrioriteDeSoutien = 'P1' | 'P2' | 'P3' | 'P4';
export type CategorieDeDemande = 'UTILISATION' | 'ANOMALIE' | 'INCIDENT' | 'SECURITE';
export type EtatDuBillet = 'OUVERT' | 'PRIS_EN_CHARGE' | 'RESOLU' | 'FERME';
export type RespectDuDelai = 'RESPECTEE' | 'DEPASSEE' | 'EN_COURS' | 'SANS_CIBLE';
export type NatureDuFait =
  | 'OUVERTURE'
  | 'QUALIFICATION'
  | 'PRISE_EN_CHARGE'
  | 'COMMENTAIRE'
  | 'RESOLUTION'
  | 'FERMETURE'
  | 'REOUVERTURE'
  | 'RATTACHEMENT_D_INCIDENT'
  | 'RETABLISSEMENT_D_INCIDENT';

/** Un délai : départ, échéance, geste et jugement (l'API omet les valeurs absentes). */
export interface EcheanceDuSoutien {
  readonly depuis?: string | null;
  readonly limite?: string | null;
  readonly atteinte?: string | null;
  readonly respect: RespectDuDelai;
  readonly delaiReelMinutes?: number | null;
}

export interface FaitDeLaDemande {
  readonly identifiant: string;
  readonly nature: NatureDuFait;
  readonly auteur: string;
  readonly survenuA: string;
  readonly texte: string;
  readonly interne: boolean;
  readonly priorite?: PrioriteDeSoutien | null;
}

/** Une demande de soutien numérotée, suivie jusqu'à sa fermeture (Devis 14.1, 14.2; ADR-0105). */
export interface DemandeDeSoutien {
  readonly identifiant: string;
  readonly numero: string;
  /** Absent pour une demande ouverte par la supervision. */
  readonly etablissement?: string | null;
  readonly demandeur: string;
  readonly categorie: CategorieDeDemande;
  readonly objet: string;
  readonly description: string;
  readonly graviteDeclaree: PrioriteDeSoutien;
  readonly priorite?: PrioriteDeSoutien | null;
  readonly etat: EtatDuBillet;
  readonly ouvertA: string;
  readonly priseEnCharge: EcheanceDuSoutien;
  readonly resolution: EcheanceDuSoutien;
  readonly incident?: {
    readonly empreinte: string;
    readonly alerte: string;
    readonly debutA: string;
    readonly retabliA?: string | null;
  } | null;
  readonly faits: readonly FaitDeLaDemande[];
}

export interface SaisieDeLaDemande {
  readonly categorie: CategorieDeDemande;
  readonly objet: string;
  readonly description: string;
  readonly graviteDeclaree: PrioriteDeSoutien;
}

export interface IndicateursDuSoutien {
  readonly respectes: number;
  readonly depasses: number;
  readonly enCours: number;
  readonly sansCible: number;
  readonly moyenMinutes?: number | null;
  readonly plusLongMinutes?: number | null;
}

/** Le soutien d'un mois au rapport d'exploitation (Devis 13.8; ADR-0105). */
export interface RapportDuSoutien {
  readonly mois: string;
  readonly fuseau: string;
  readonly calendrier: string;
  readonly demandes: number;
  readonly parPriorite: readonly { readonly priorite: PrioriteDeSoutien; readonly nombre: number }[];
  readonly nonQualifiees: number;
  readonly ouvertesParLaSupervision: number;
  readonly priseEnCharge: IndicateursDuSoutien;
  readonly resolution: IndicateursDuSoutien;
  readonly priseEnChargeGenerale: string;
  readonly cibles: readonly {
    readonly priorite: PrioriteDeSoutien;
    readonly definition: string;
    readonly reponse: string;
    readonly resolution: string;
  }[];
  readonly source: string;
}

/**
 * Billetterie du soutien (ADR-0105) : les demandes de l'établissement ({@code /api/soutien}) et la file du soutien de
 * la plateforme ({@code /api/exploitation/billetterie}). Chaque adresse est écrite entière à son point d'appel.
 */
@Injectable({ providedIn: 'root' })
export class ServiceBilletterie {
  private readonly http = inject(HttpClient);

  mesDemandes(): Promise<DemandeDeSoutien[]> {
    return firstValueFrom(this.http.get<DemandeDeSoutien[]>(urlApi('/api/soutien/demandes')));
  }

  demande(identifiant: string): Promise<DemandeDeSoutien> {
    return firstValueFrom(this.http.get<DemandeDeSoutien>(urlApi(`/api/soutien/demandes/${identifiant}`)));
  }

  ouvrir(saisie: SaisieDeLaDemande): Promise<DemandeDeSoutien> {
    return firstValueFrom(this.http.post<DemandeDeSoutien>(urlApi('/api/soutien/demandes'), saisie));
  }

  commenter(identifiant: string, texte: string): Promise<DemandeDeSoutien> {
    return firstValueFrom(
      this.http.post<DemandeDeSoutien>(urlApi(`/api/soutien/demandes/${identifiant}/commentaires`), { texte }),
    );
  }

  rouvrir(identifiant: string, texte: string): Promise<DemandeDeSoutien> {
    return firstValueFrom(
      this.http.post<DemandeDeSoutien>(urlApi(`/api/soutien/demandes/${identifiant}/reouverture`), { texte }),
    );
  }

  fermer(identifiant: string): Promise<DemandeDeSoutien> {
    return firstValueFrom(
      this.http.post<DemandeDeSoutien>(urlApi(`/api/soutien/demandes/${identifiant}/fermeture`), {}),
    );
  }

  file(): Promise<DemandeDeSoutien[]> {
    return firstValueFrom(this.http.get<DemandeDeSoutien[]>(urlApi('/api/exploitation/billetterie')));
  }

  demandeAuSoutien(identifiant: string): Promise<DemandeDeSoutien> {
    return firstValueFrom(
      this.http.get<DemandeDeSoutien>(urlApi(`/api/exploitation/billetterie/${identifiant}`)),
    );
  }

  qualifier(identifiant: string, priorite: PrioriteDeSoutien): Promise<DemandeDeSoutien> {
    return firstValueFrom(
      this.http.post<DemandeDeSoutien>(urlApi(`/api/exploitation/billetterie/${identifiant}/qualification`), {
        priorite,
      }),
    );
  }

  prendreEnCharge(identifiant: string): Promise<DemandeDeSoutien> {
    return firstValueFrom(
      this.http.post<DemandeDeSoutien>(urlApi(`/api/exploitation/billetterie/${identifiant}/prise-en-charge`), {}),
    );
  }

  commenterAuSoutien(identifiant: string, texte: string, interne: boolean): Promise<DemandeDeSoutien> {
    return firstValueFrom(
      this.http.post<DemandeDeSoutien>(urlApi(`/api/exploitation/billetterie/${identifiant}/commentaires`), {
        texte,
        interne,
      }),
    );
  }

  resoudre(identifiant: string, texte: string): Promise<DemandeDeSoutien> {
    return firstValueFrom(
      this.http.post<DemandeDeSoutien>(urlApi(`/api/exploitation/billetterie/${identifiant}/resolution`), {
        texte,
      }),
    );
  }

  fermerAuSoutien(identifiant: string): Promise<DemandeDeSoutien> {
    return firstValueFrom(
      this.http.post<DemandeDeSoutien>(urlApi(`/api/exploitation/billetterie/${identifiant}/fermeture`), {}),
    );
  }

  /** Le mois au format AAAA-MM, au calendrier du Québec. */
  rapport(mois: string): Promise<RapportDuSoutien> {
    return firstValueFrom(
      this.http.get<RapportDuSoutien>(urlApi('/api/exploitation/billetterie/rapport'), { params: { mois } }),
    );
  }
}
