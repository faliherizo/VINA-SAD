import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

/**
 * Ce que désigne une règle : la catégorie d'information clinique — type de note, formulaire clinique
 * (ADR-0039), type de plan d'intervention ou paramètre mesuré (ADR-0056), volet du dossier de santé (US-452).
 */
export type NatureDeConsignation =
  | 'TYPE_DE_NOTE'
  | 'FICHE_DE_FORMULAIRE'
  | 'TYPE_DE_PLAN'
  | 'PARAMETRE_DE_MESURE'
  | 'PROBLEME_DE_SANTE'
  | 'ALLERGIE'
  | 'MEDICATION'
  | 'CONSULTATION'
  | 'ADMINISTRATION_DE_MEDICAMENT'
  | 'SUIVI_DE_LA_MEDICATION';

/** Ce qu'une règle peut désigner, tel que le catalogue de sa nature l'offre (ADR-0056). */
export interface ReferenceConsignable {
  readonly nature: NatureDeConsignation;
  readonly reference: string;
  readonly libelle: string;
  readonly actif: boolean;
}

/** Un champ d'exercice : une valeur du référentiel « profession ». */
export interface ChampDExercice {
  readonly identifiant: string;
  readonly code: string;
  readonly libelle: string;
  readonly actif: boolean;
}

export interface RegleDeConsignation {
  readonly nature: NatureDeConsignation;
  readonly reference: string;
  readonly champs: readonly ChampDExercice[];
  readonly motifDeCorrectionExige: boolean;
  readonly definiePar: string | null;
  readonly definieA: string | null;
}

export interface MouvementDExercice {
  readonly champ: ChampDExercice;
  readonly attribution: boolean;
  readonly par: string;
  readonly le: string;
}

export interface ChampsDuCompte {
  readonly compte: string;
  readonly champs: readonly ChampDExercice[];
  readonly mouvements: readonly MouvementDExercice[];
}

/** Une valeur proposée par un référentiel (types de note, professions). */
export interface OptionDeReferentiel {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
}

/**
 * Règles de consignation et champs d'exercice (Devis 4.1, 4.7; ADR-0039).
 *
 * <p>Les refus sont expliqués par l'intercepteur; chaque méthode le laisse remonter à l'écran, qui
 * garde alors sa saisie.
 */
@Injectable({ providedIn: 'root' })
export class ServiceReglesDeConsignation {
  private readonly http = inject(HttpClient);

  /** Les types de note et de plan, formulaires et paramètres qu'une règle peut désigner; vide si refusé. */
  async references(): Promise<ReferenceConsignable[]> {
    try {
      return await firstValueFrom(this.http.get<ReferenceConsignable[]>(urlApi('/api/consignation/references')));
    } catch {
      return [];
    }
  }

  regles(): Promise<RegleDeConsignation[]> {
    return firstValueFrom(this.http.get<RegleDeConsignation[]>(urlApi('/api/consignation/regles')));
  }

  definir(nature: NatureDeConsignation, reference: string, champs: readonly string[],
          motifDeCorrectionExige: boolean): Promise<RegleDeConsignation> {
    return firstValueFrom(this.http.put<RegleDeConsignation>(
      urlApi(`/api/consignation/regles/${nature}/${encodeURIComponent(reference)}`),
      { champs, motifDeCorrectionExige },
    ));
  }

  champsDe(compte: string): Promise<ChampsDuCompte> {
    return firstValueFrom(this.http.get<ChampsDuCompte>(this.adresseDesChamps(compte)));
  }

  attribuer(compte: string, champ: string): Promise<ChampsDuCompte> {
    return firstValueFrom(this.http.post<ChampsDuCompte>(
      `${this.adresseDesChamps(compte)}/${encodeURIComponent(champ)}`, {}));
  }

  retirer(compte: string, champ: string): Promise<ChampsDuCompte> {
    return firstValueFrom(this.http.post<ChampsDuCompte>(
      `${this.adresseDesChamps(compte)}/${encodeURIComponent(champ)}/retrait`, {}));
  }

  async options(referentiel: string): Promise<OptionDeReferentiel[]> {
    try {
      return await firstValueFrom(this.http.get<OptionDeReferentiel[]>(
        urlApi(`/api/referentiels/${encodeURIComponent(referentiel)}`)));
    } catch {
      return [];
    }
  }

  private adresseDesChamps(compte: string): string {
    return urlApi(`/api/consignation/comptes/${encodeURIComponent(compte)}/champs`);
  }
}
