import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { VueChamp } from '../exploitation/reglages-module';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_PARAMETRES_LOCAUX } from './libelles-service-parametres-locaux';

/** Ce qui vaut en un lieu, et d'où cela vient (ADR-0024). */
export interface ValeurResolue {
  readonly cle: string;
  readonly valeur: string;
  readonly niveau: 'UNITE' | 'TERRITOIRE' | 'ETABLISSEMENT' | 'DEFAUT';
  readonly codeSource: string;
}

/** Une surcharge à l'historique; sans valeur, c'est un retour à la valeur héritée. */
export interface Surcharge {
  readonly cle: string;
  readonly valeur?: string;
  readonly effectifDu: string;
  readonly auteur: string;
  readonly saisieA: string;
}

export interface Lieu {
  readonly niveau: 'TERRITOIRE' | 'UNITE';
  readonly code: string;
  readonly libelle: string;
  readonly actif: boolean;
  readonly valeurs: readonly ValeurResolue[];
  readonly historique: readonly Surcharge[];
  readonly unites: readonly Lieu[];
}

export interface ModuleLocal {
  readonly module: string;
  readonly champs: readonly VueChamp[];
  readonly etablissement: readonly ValeurResolue[];
  readonly territoires: readonly Lieu[];
}

/**
 * Paramètres par territoire et par unité administrative (critère 1.3 du Devis, ADR-0024).
 *
 * <p>Seuls les paramètres que les modules déclarent surchargeables par lieu y figurent : les autres
 * valent pour tout l'établissement, et les régler ici ne changerait rien.
 */
@Injectable({ providedIn: 'root' })
export class ServiceParametresLocaux {
  private readonly http = inject(HttpClient);

  charger(): Promise<ModuleLocal[]> {
    return firstValueFrom(this.http.get<ModuleLocal[]>(urlApi('/api/organisation/parametres-locaux')));
  }

  /** Une valeur vide rend le lieu à la valeur héritée; sans date, à partir d'aujourd'hui. */
  async surcharger(
    module: string,
    cle: string,
    lieu: Pick<Lieu, 'niveau' | 'code'>,
    valeur: string,
    effectifDu: string,
  ): Promise<void> {
    await firstValueFrom(
      this.http.put(
        urlApi(`/api/organisation/parametres-locaux/${encodeURIComponent(module)}/${encodeURIComponent(cle)}`),
        { niveau: lieu.niveau, code: lieu.code, valeur: valeur || null, effectifDu: effectifDu || null },
      ),
    );
  }
}

/** La provenance d'une valeur, en clair. */
export function provenance(valeur: ValeurResolue, traduire: Traduction<keyof typeof LIBELLES_SERVICE_PARAMETRES_LOCAUX> = livre(LIBELLES_SERVICE_PARAMETRES_LOCAUX)): string {
  switch (valeur.niveau) {
    case 'UNITE':
      return traduire('ecran.service-parametres-locaux.fixee-pour-l-unite');
    case 'TERRITOIRE':
      return traduire('ecran.service-parametres-locaux.fixee-pour-le-territoire', { codeSource: valeur.codeSource });
    case 'ETABLISSEMENT':
      return traduire('ecran.service-parametres-locaux.valeur-de-l-etablissement');
    default:
      return traduire('ecran.service-parametres-locaux.defaut-du-module');
  }
}

/** Les paramètres connus portent un nom lisible; un nouveau garde sa clé jusqu'à ce qu'on le nomme. */
const LIBELLES = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_PARAMETRES_LOCAUX> = livre(LIBELLES_SERVICE_PARAMETRES_LOCAUX)): Readonly<Record<string, string>> => ({
  get chargeDeCasCibleParIntervenant() { return traduire('ecran.service-parametres-locaux.charge-de-cas-cible-par-intervenant-0-aucune'); },
});

export function libelleDuParametre(cle: string, traduire: Traduction<keyof typeof LIBELLES_SERVICE_PARAMETRES_LOCAUX> = livre(LIBELLES_SERVICE_PARAMETRES_LOCAUX)): string {
  return LIBELLES(traduire)[cle] ?? cle;
}
