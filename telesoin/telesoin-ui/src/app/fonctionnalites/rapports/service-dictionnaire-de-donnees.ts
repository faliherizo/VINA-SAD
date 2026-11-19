import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export interface ColonneDecrite {
  readonly nom: string;
  readonly type: string;
  readonly obligatoire: boolean;
  readonly signification: string;
}

export interface TableDecrite {
  readonly nom: string;
  readonly fichier: string;
  readonly portee: string;
  readonly signification: string;
  readonly colonnes: readonly ColonneDecrite[];
}

export interface Exclusion {
  readonly objet: string;
  readonly motif: string;
}

/** Le dictionnaire de données de l'établissement (critère 11.3, FONC-T07). */
export interface DictionnaireDeDonnees {
  readonly versionDuSchema: string;
  readonly tables: readonly TableDecrite[];
  readonly exclusions: readonly Exclusion[];
}

/**
 * Les tables dont le nom, la signification ou l'une des colonnes contient le terme, sans égard à la
 * casse ni aux accents. Un terme vide les garde toutes.
 */
export function filtrerLesTables(tables: readonly TableDecrite[], terme: string): readonly TableDecrite[] {
  const cherche = normaliser(terme);
  if (!cherche) {
    return tables;
  }
  return tables.filter(
    (table) =>
      normaliser(`${table.nom} ${table.signification}`).includes(cherche) ||
      table.colonnes.some((colonne) => normaliser(`${colonne.nom} ${colonne.signification}`).includes(cherche)),
  );
}

function normaliser(texte: string): string {
  return texte.normalize('NFD').replace(/\p{Diacritic}/gu, '').toLowerCase().trim();
}

/**
 * Lecture du dictionnaire de données (critère 11.3 du Devis, ADR-0034) : le même que celui de l'export
 * complet, consultable sans produire de paquet, et téléchargeable en CSV.
 */
@Injectable({ providedIn: 'root' })
export class ServiceDictionnaireDeDonnees {
  private readonly http = inject(HttpClient);

  lire(): Promise<DictionnaireDeDonnees> {
    return firstValueFrom(this.http.get<DictionnaireDeDonnees>(urlApi('/api/rapports/dictionnaire-de-donnees')));
  }

  adresseCsv(): string {
    return urlApi('/api/rapports/dictionnaire-de-donnees/csv');
  }
}
