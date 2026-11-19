import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { VueChamp } from '../exploitation/reglages-module';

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
export function provenance(valeur: ValeurResolue): string {
  switch (valeur.niveau) {
    case 'UNITE':
      return 'fixée pour l’unité';
    case 'TERRITOIRE':
      return `fixée pour le territoire ${valeur.codeSource}`;
    case 'ETABLISSEMENT':
      return 'valeur de l’établissement';
    default:
      return 'défaut du module';
  }
}

/** Les paramètres connus portent un nom lisible; un nouveau garde sa clé jusqu'à ce qu'on le nomme. */
const LIBELLES: Readonly<Record<string, string>> = {
  chargeDeCasCibleParIntervenant: 'Charge de cas cible par intervenant (0 : aucune cible)',
};

export function libelleDuParametre(cle: string): string {
  return LIBELLES[cle] ?? cle;
}
