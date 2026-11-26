import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export type IssueDeLIndex = 'NOUVEAU' | 'IDENTIQUE' | 'DIVERGENT' | 'INCOMPLET';

export interface RechercheALIndex {
  readonly nam: string | null;
  readonly nom: string | null;
  readonly prenom: string | null;
  readonly dateDeNaissance: string | null;
}

export interface EcartAvecLIndex {
  readonly champ: string;
  readonly libelle: string;
  readonly dossierClinique: string | null;
  readonly local: string | null;
}

export interface PersonneDeLIndex {
  readonly identifiant: string | null;
  readonly nam: string | null;
  readonly nom: string;
  readonly prenom: string;
  readonly dateDeNaissance: string | null;
  readonly telephone: string | null;
  readonly issue: IssueDeLIndex;
  readonly ecarts: readonly EcartAvecLIndex[];
}

export interface ReponseDeLIndex {
  readonly personnes: readonly PersonneDeLIndex[];
  readonly illisibles: number;
  readonly limiteAtteinte: boolean;
}

/** L'index patient maître, interrogé à l'inscription (critère 19.9, ADR-0111). */
@Injectable({ providedIn: 'root' })
export class ServiceIndexPatient {
  private readonly http = inject(HttpClient);

  chercher(recherche: RechercheALIndex): Promise<ReponseDeLIndex> {
    return firstValueFrom(this.http.post<ReponseDeLIndex>(urlApi('/api/registre-usagers/index-patient/recherche'),
      recherche));
  }

  /** Retenir cette personne : la fiche se crée, ou reçoit l'identifiant de l'index. */
  retenir(identifiant: string): Promise<{ usager: string; creee: boolean }> {
    return firstValueFrom(this.http.post<{ usager: string; creee: boolean }>(
      urlApi('/api/registre-usagers/index-patient/retenue'), { identifiant }));
  }
}
