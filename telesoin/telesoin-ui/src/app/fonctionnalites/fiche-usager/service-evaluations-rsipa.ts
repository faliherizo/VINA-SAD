import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

/** D'où vient une évaluation versée. */
export interface ProvenanceRsipa {
  readonly source: string;
  readonly nomDuFichier: string;
  readonly empreinteDuFichier: string;
  readonly ligne: number;
  readonly versionDuFormat: number;
  readonly importePar: string;
  readonly importeLe: string;
}

/** Une évaluation du RSIPA versée au dossier, telle que le RSIPA l'a calculée. */
export interface EvaluationRsipa {
  readonly identifiant: string;
  readonly evalueeLe: string;
  readonly profil: number;
  readonly score?: number | null;
  readonly type?: string | null;
  readonly numero?: string | null;
  readonly sommaire?: string | null;
  readonly provenance: ProvenanceRsipa;
}

/** Les évaluations de l'usager, la plus récemment évaluée d'abord. */
export interface EvaluationsRsipa {
  readonly usager: string;
  readonly evaluations: readonly EvaluationRsipa[];
}

/** Les évaluations du RSIPA versées au dossier, avec leur provenance (addenda 1, Q13; ADR-0177). */
@Injectable({ providedIn: 'root' })
export class ServiceEvaluationsRsipa {
  private readonly http = inject(HttpClient);

  lire(usager: string): Promise<EvaluationsRsipa> {
    return firstValueFrom(this.http.get<EvaluationsRsipa>(
      urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/evaluations-rsipa`)));
  }
}
