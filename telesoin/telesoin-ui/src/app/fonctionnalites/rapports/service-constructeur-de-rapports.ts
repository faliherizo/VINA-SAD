import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_CONSTRUCTEUR_DE_RAPPORTS } from './libelles-service-constructeur-de-rapports';

export type Nature = 'TEXTE' | 'NOMBRE' | 'DATE' | 'INSTANT' | 'BOOLEEN';
export type Comparaison = 'CONTIENT' | 'EGAL' | 'AU_MOINS' | 'AU_PLUS';
export type Partage = 'PERSONNELLE' | 'ETABLISSEMENT';

export interface ColonneDuCatalogue {
  readonly nom: string;
  readonly nature: Nature;
  readonly description: string;
  readonly comparaisons: readonly Comparaison[];
}

export interface VueDuCatalogue {
  readonly nom: string;
  readonly description: string;
  readonly colonnes: readonly ColonneDuCatalogue[];
}

/** Le dictionnaire des vues analytiques : la liste blanche du constructeur (critère 11.3, ADR-0098). */
export interface CatalogueAnalytique {
  readonly vues: readonly VueDuCatalogue[];
}

export interface FiltreSaisi {
  readonly colonne: string;
  readonly operateur: Comparaison;
  readonly valeur: string;
}

export interface Definition {
  readonly vue: string;
  readonly colonnes: readonly string[];
  readonly filtres: readonly FiltreSaisi[];
  readonly compter: boolean;
}

export interface Apercu {
  readonly entetes: readonly string[];
  readonly lignes: readonly (readonly string[])[];
  readonly suite: boolean;
}

export interface RapportEnregistre {
  readonly identifiant: string;
  readonly nom: string;
  readonly definition: Definition;
  readonly partage: Partage;
  readonly mien: boolean;
  readonly modifieA: string;
}

export const LIBELLES_DES_COMPARAISONS = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_CONSTRUCTEUR_DE_RAPPORTS> = livre(LIBELLES_SERVICE_CONSTRUCTEUR_DE_RAPPORTS)): Readonly<Record<Comparaison, string>> => ({
  CONTIENT: 'contient',
  get EGAL() { return traduire('ecran.service-constructeur-de-rapports.egal'); },
  get AU_MOINS() { return traduire('ecran.service-constructeur-de-rapports.au-moins'); },
  get AU_PLUS() { return traduire('ecran.service-constructeur-de-rapports.au-plus'); },
});

/** Une définition complète : une vue, au moins une colonne, chaque filtre avec sa valeur. */
export function definitionComplete(definition: Definition): boolean {
  return (
    definition.vue !== '' &&
    definition.colonnes.length > 0 &&
    definition.filtres.every((filtre) => filtre.colonne !== '' && filtre.valeur.trim() !== '')
  );
}

/**
 * Le constructeur de rapports sur les vues analytiques (critère 11.3 du Devis, ADR-0098) : catalogue, aperçu, export
 * CSV et rapports enregistrés. Chaque adresse est écrite entière au point d'appel.
 */
@Injectable({ providedIn: 'root' })
export class ServiceConstructeurDeRapports {
  private readonly http = inject(HttpClient);

  catalogue(): Promise<CatalogueAnalytique> {
    return firstValueFrom(this.http.get<CatalogueAnalytique>(urlApi('/api/rapports/analytique/catalogue')));
  }

  apercu(definition: Definition): Promise<Apercu> {
    return firstValueFrom(this.http.post<Apercu>(urlApi('/api/rapports/analytique/apercu'), definition));
  }

  exporter(definition: Definition): Promise<Blob> {
    return firstValueFrom(
      this.http.post(urlApi('/api/rapports/analytique/csv'), definition, { responseType: 'blob' }),
    );
  }

  enregistres(): Promise<RapportEnregistre[]> {
    return firstValueFrom(this.http.get<RapportEnregistre[]>(urlApi('/api/rapports/analytique/enregistres')));
  }

  enregistrer(nom: string, definition: Definition, partage: Partage): Promise<RapportEnregistre> {
    return firstValueFrom(
      this.http.post<RapportEnregistre>(urlApi('/api/rapports/analytique/enregistres'), { nom, definition, partage }),
    );
  }

  modifier(identifiant: string, nom: string, definition: Definition, partage: Partage): Promise<RapportEnregistre> {
    return firstValueFrom(
      this.http.put<RapportEnregistre>(
        urlApi(`/api/rapports/analytique/enregistres/${encodeURIComponent(identifiant)}`),
        { nom, definition, partage },
      ),
    );
  }

  supprimer(identifiant: string): Promise<void> {
    return firstValueFrom(
      this.http.delete<void>(urlApi(`/api/rapports/analytique/enregistres/${encodeURIComponent(identifiant)}`)),
    );
  }
}
