import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ValeurDeReferentiel } from '../../partage/selection-referentiel';
import { DemandeDeRemise, InvitationRemise } from './service-portail-de-l-usager';

/** Le référentiel des qualités du représentant (US-646, ADR-0263). */
export const REFERENTIEL_DES_QUALITES = 'qualite-du-representant';

/** Où en est une représentation, au jour de l'établissement. */
export type EtatDeLaRepresentation =
  | 'EN_ATTENTE_DE_L_ACTIVATION'
  | 'EN_VIGUEUR'
  | 'A_REVISER'
  | 'REVUE_ECHUE'
  | 'TERMINEE';

/** Pourquoi une représentation a pris fin. */
export type MotifDeFinDeRepresentation = 'RETRAIT_PAR_L_EQUIPE' | 'ECHEANCE_DE_REVUE_DEPASSEE' | 'SEUIL_D_AGE_ATTEINT';

/** Une inaptitude consignée à la fiche; levée si `leveePar` n'est pas nul. */
export interface InaptitudeConsignee {
  readonly identifiant: string;
  readonly constateeLe: string;
  readonly precision: string;
  readonly consigneePar: string;
  readonly consigneeLe: string;
  readonly leveePar: string | null;
  readonly leveeLe: string | null;
}

/** Un représentant de l'usager : sa qualité (valeur du référentiel), sa pièce, son échéance de revue. */
export interface Representant {
  readonly identifiant: string;
  readonly nom: string;
  readonly qualite: string;
  readonly compte: string | null;
  readonly piece: { readonly nature: string; readonly reference: string } | null;
  readonly echeanceDeRevue: string;
  readonly etat: EtatDeLaRepresentation;
  readonly gestes: {
    readonly designePar: string;
    readonly designeLe: string;
    readonly revuePar: string | null;
    readonly revueLe: string | null;
    readonly finPar: string | null;
    readonly finLe: string | null;
  };
  readonly motifDeFin: MotifDeFinDeRepresentation | null;
}

/** La carte : l'âge et le seuil, l'inaptitude, les représentants et ce que l'établissement retient (DYN-05). */
export interface VueRepresentation {
  readonly age: number;
  readonly seuil: number;
  readonly sousLeSeuil: boolean;
  readonly inaptitude: InaptitudeConsignee | null;
  readonly inaptitudesLevees: readonly InaptitudeConsignee[];
  readonly representants: readonly Representant[];
  readonly echeanceProposee: string;
  readonly regles: {
    readonly delaiDeRevueEnMois: number;
    readonly preavisDeRevueEnJours: number;
    readonly accesDuParentApresLeSeuil: boolean;
    readonly retraitALEcheance: boolean;
  };
}

/** Le titre du représentant : la qualité, la pièce, l'échéance de revue (nulle : celle que l'établissement propose). */
export interface TitreDuRepresentant {
  readonly qualite: string;
  readonly natureDeLaPiece: string | null;
  readonly referenceDeLaPiece: string | null;
  readonly echeanceDeRevue: string | null;
}

/** La représentation en attente, et l'invitation remise — le code montré une seule fois. */
export interface InvitationDuRepresentant {
  readonly representation: string;
  readonly invitation: InvitationRemise;
}

/**
 * La représentation de l'usager vue du personnel (US-646, ADR-0263) : l'inaptitude consignée et levée, le
 * représentant désigné par son compte ou invité, sa revue et sa fin. Aucun état n'est gardé ici : surtout pas un code.
 */
@Injectable({ providedIn: 'root' })
export class ServiceRepresentationDeLUsager {
  private readonly http = inject(HttpClient);

  lire(usager: string): Promise<VueRepresentation> {
    return firstValueFrom(this.http.get<VueRepresentation>(this.adresse(usager, 'representation')));
  }

  /** Les qualités de l'établissement, actives ou non : une représentation ancienne garde le nom de la sienne. */
  qualites(): Promise<readonly ValeurDeReferentiel[]> {
    return firstValueFrom(this.http.get<ValeurDeReferentiel[]>(
      urlApi(`/api/referentiels/${encodeURIComponent(REFERENTIEL_DES_QUALITES)}`)));
  }

  consignerLInaptitude(usager: string, constateeLe: string, precision: string): Promise<{ inaptitude: string }> {
    return firstValueFrom(this.http.post<{ inaptitude: string }>(this.adresse(usager, 'representation/inaptitude'),
      { constateeLe, precision: precision.trim() }));
  }

  leverLInaptitude(usager: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(this.adresse(usager, 'representation/inaptitude/levee'), null));
  }

  designer(usager: string, compte: string, titre: TitreDuRepresentant):
    Promise<{ representation: string; consentement: string }> {
    return firstValueFrom(this.http.post<{ representation: string; consentement: string }>(
      this.adresse(usager, 'representation/representants'), { compte: compte.trim(), titre }));
  }

  inviter(usager: string, nom: string, titre: TitreDuRepresentant, remise: DemandeDeRemise):
    Promise<InvitationDuRepresentant> {
    return firstValueFrom(this.http.post<InvitationDuRepresentant>(this.adresse(usager, 'representation/representants/invitations'),
      { nom: nom.trim(), titre, ...remise }));
  }

  reviser(usager: string, representation: string, titre: TitreDuRepresentant): Promise<void> {
    return firstValueFrom(this.http.post<void>(
      this.adresse(usager, `representation/representants/${encodeURIComponent(representation)}/revue`), titre));
  }

  mettreFin(usager: string, representation: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(
      this.adresse(usager, `representation/representants/${encodeURIComponent(representation)}/fin`), null));
  }

  private adresse(usager: string, suite: string): string {
    return urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/${suite}`);
  }
}
