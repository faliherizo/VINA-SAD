import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { Page } from '../../partage/modeles-pagination';
import { LIGNES_PAR_PAGE } from '../../partage/pagination-locale';
import { ElementDeChronologie } from '../fiche-usager/service-chronologie-du-dossier';

/** Un identifiant donné au dossier par un système source (ConsulterLaFusionDuDossier.VueIdentifiantSource). */
export interface IdentifiantSourceDuDossier {
  readonly systeme: string;
  readonly valeur: string;
}

/** Un dossier de la fusion, tel qu'il s'étiquette (ConsulterLaFusionDuDossier.VueDossierFusionne). */
export interface DossierFusionne {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly nam: string;
  readonly source: string;
  readonly libelleSource: string;
  readonly identifiantsSources: readonly IdentifiantSourceDuDossier[];
}

export type PresentationDesFusions = 'redirection' | 'vue-regroupee';

/** La fusion autour du dossier ouvert (ConsulterLaFusionDuDossier.VueFusion). */
export interface VueDeLaFusion {
  readonly presentation: PresentationDesFusions;
  readonly demande: string;
  readonly conserve: DossierFusionne;
  readonly demandeEstVerse: boolean;
  readonly verses: readonly DossierFusionne[];
}

/** Un élément de la vue regroupée, étiqueté de son dossier source (ConsulterLaFusionDuDossier.VueElementRegroupe). */
export interface ElementRegroupe {
  readonly dossierSource: DossierFusionne;
  readonly enLectureSeule: boolean;
  readonly element: ElementDeChronologie;
}

/** L'avis laissé par une redirection : le dossier ouvert, versé dans celui où l'on arrive. */
export interface AvisDeRedirection {
  readonly verse: DossierFusionne;
  readonly conserve: string;
}

/**
 * La fusion d'un dossier (critère 19.7, US-637, ADR-0243) : à l'ouverture, le dossier conservé et les versés; la vue
 * regroupée, page par page. L'avis d'une redirection survit au changement d'adresse qu'elle provoque.
 */
@Injectable({ providedIn: 'root' })
export class ServiceFusionDuDossier {
  private readonly http = inject(HttpClient);
  readonly avisDeRedirection = signal<AvisDeRedirection | null>(null);

  fusion(usager: string): Promise<VueDeLaFusion> {
    return this.lire<VueDeLaFusion>(`/api/registre-usagers/${encodeURIComponent(usager)}/fusion`);
  }

  vueRegroupee(usager: string, page: number): Promise<Page<ElementRegroupe>> {
    return this.lire<Page<ElementRegroupe>>(
      `/api/registre-usagers/${encodeURIComponent(usager)}/fusion/vue-regroupee`,
      new HttpParams().set('page', page).set('taille', LIGNES_PAR_PAGE),
    );
  }

  /** Une lecture qui ne s'annonce pas : un dossier jamais fusionné n'a rien à dire, ni en cas d'échec. */
  private lire<T>(adresse: string, params = new HttpParams()): Promise<T> {
    return firstValueFrom(
      this.http.get<T>(urlApi(adresse), { params, context: new HttpContext().set(SANS_ANNONCE, true) }),
    );
  }
}
