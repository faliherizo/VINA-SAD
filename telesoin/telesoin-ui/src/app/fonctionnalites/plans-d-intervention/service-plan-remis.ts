import { HttpClient, HttpErrorResponse, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { CodeDeLangue } from '../../noyau/langues';
import { libellesDeLEcran } from '../../noyau/libelles';
import { RefusDuServeur } from '../../noyau/refus-du-serveur';
import { LIBELLES_SERVICE_PLAN_REMIS } from './libelles-service-plan-remis';

/** Le plan produit pour être remis à l'usager : le nom du fichier, sans le nom de l'usager, et son contenu. */
export interface PlanRemis {
  readonly nom: string;
  readonly contenu: Blob;
}

/** Une remise refusée ou en panne, dite en clair à la personne. */
export class RemiseImpossible extends Error {}

/**
 * Le plan d'intervention remis à l'usager (addenda 1, Q19; ADR-0179) : un PDF/A-2b, qui se lit à l'écran et
 * s'imprime tel quel, dans la version et la langue choisies.
 */
@Injectable({ providedIn: 'root' })
export class ServicePlanRemis {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_PLAN_REMIS);
  private readonly http = inject(HttpClient);
  private readonly refus = inject(RefusDuServeur);

  async remettre(usager: string, plan: string, version: number, langue: CodeDeLangue): Promise<PlanRemis> {
    let reponse: HttpResponse<Blob>;
    try {
      reponse = await firstValueFrom(
        this.http.get(
          urlApi(`/api/plans-d-intervention/usagers/${encodeURIComponent(usager)}/${encodeURIComponent(plan)}/remise`),
          { params: { version, langue }, responseType: 'blob', observe: 'response' },
        ),
      );
    } catch (erreur) {
      throw new RemiseImpossible(await this.messageDe(erreur));
    }
    const disposition = reponse.headers.get('Content-Disposition') ?? '';
    return {
      nom: /filename="([^"]+)"/.exec(disposition)?.[1] ?? `plan-d-intervention-v${version}.pdf`,
      contenu: reponse.body!,
    };
  }

  /** Remet le document au navigateur, qui l'enregistre sous son nom : on l'ouvre, on l'imprime ou on l'envoie. */
  enregistrer(remis: PlanRemis): void {
    const url = URL.createObjectURL(remis.contenu);
    try {
      const lien = document.createElement('a');
      lien.href = url;
      lien.download = remis.nom;
      lien.click();
    } finally {
      URL.revokeObjectURL(url);
    }
  }

  /** Ce que la personne doit savoir d'un échec; le refus rédigé par le serveur (reçu en Blob) passe en premier. */
  private async messageDe(erreur: unknown): Promise<string> {
    if (!(erreur instanceof HttpErrorResponse)) {
      return this.t('ecran.service-plan-remis.la-remise-a-echoue');
    }
    if (erreur.status === 0) return this.t('ecran.service-plan-remis.service-injoignable');
    if (erreur.status === 403) return this.t('ecran.service-plan-remis.permission');
    if (erreur.status === 404) return this.t('ecran.service-plan-remis.introuvable');
    const probleme = await detailDu(erreur.error);
    // Reçu en Blob, le refus échappe à l'intercepteur : on le déclare, avec sa langue (ADR-0121).
    if (probleme !== null) this.refus.recevoir(probleme.detail, probleme.langue);
    return probleme?.detail ?? this.t('ecran.service-plan-remis.la-remise-a-echoue');
  }
}

async function detailDu(corps: unknown): Promise<{ detail: string; langue: unknown } | null> {
  if (!(corps instanceof Blob)) {
    return null;
  }
  try {
    const probleme = JSON.parse(await corps.text()) as { detail?: unknown; langue?: unknown };
    return typeof probleme.detail === 'string' && probleme.detail.trim() !== ''
      ? { detail: probleme.detail, langue: probleme.langue }
      : null;
  } catch {
    return null;
  }
}
