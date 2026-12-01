import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Choix } from '../organisation/service-organisation';
import { texteOuNul } from './service-fiche-usager';

/** Référentiel des milieux de vie (ReferentielsDeLaFiche.milieuDeVie, ADR-0172). */
export const MILIEU_DE_VIE = 'milieu-de-vie';

/** Une ressource du répertoire des partenaires qui peut héberger l'usager. */
export interface RessourceDuMilieu {
  readonly identifiant: string;
  readonly nom: string;
  readonly adresse?: string | null;
}

/** Une période de l'historique : un milieu déclaré, depuis un jour, jusqu'à la veille du suivant. */
export interface PeriodeDeMilieu {
  readonly identifiant: string;
  readonly type: Choix;
  readonly ressource?: RessourceDuMilieu | null;
  readonly precision?: string | null;
  readonly adresse: string;
  readonly milieu: string;
  readonly depuis: string;
  readonly jusquAu?: string | null;
  readonly enVigueur: boolean;
  readonly remplacee: boolean;
  readonly declarePar: string;
  readonly declareLe: string;
}

/** Le milieu de vie de l'usager aujourd'hui, l'historique, et les ressources qu'on peut nommer. */
export interface MilieuxDeVie {
  readonly usager: string;
  readonly enVigueur?: PeriodeDeMilieu | null;
  readonly periodes: readonly PeriodeDeMilieu[];
  readonly ressources: readonly RessourceDuMilieu[];
}

/** Le formulaire de déclaration; un texte vide vaut « aucun ». */
export interface SaisieMilieu {
  type: string;
  ressource: string;
  precision: string;
  adresse: string;
  depuis: string;
}

/**
 * Milieu de vie au dossier (addenda 1, Q15; ADR-0172) : le lire avec son historique, en déclarer un nouveau depuis un
 * jour. Sous les droits de la fiche usager.
 */
@Injectable({ providedIn: 'root' })
export class ServiceMilieuDeVie {
  private readonly http = inject(HttpClient);

  lire(usager: string): Promise<MilieuxDeVie> {
    return firstValueFrom(this.http.get<MilieuxDeVie>(urlApi(this.adresse(usager))));
  }

  declarer(usager: string, saisie: SaisieMilieu): Promise<MilieuxDeVie> {
    return firstValueFrom(this.http.post<MilieuxDeVie>(urlApi(this.adresse(usager)), {
      type: texteOuNul(saisie.type),
      ressource: texteOuNul(saisie.ressource),
      precision: texteOuNul(saisie.precision),
      adresse: texteOuNul(saisie.adresse),
      depuis: texteOuNul(saisie.depuis),
    }));
  }

  /** Les milieux que l'établissement propose aujourd'hui. */
  types(): Promise<Choix[]> {
    return firstValueFrom(this.http.get<Choix[]>(urlApi(`/api/referentiels/${MILIEU_DE_VIE}`)));
  }

  private adresse(usager: string): string {
    return `/api/registre-usagers/${encodeURIComponent(usager)}/milieux-de-vie`;
  }
}
