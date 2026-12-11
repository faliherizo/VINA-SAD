import { HttpClient, HttpContext } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Traduction, livre } from '../../noyau/libelles';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { FiltreSaisi, Nature, Partage, VueDuCatalogue } from '../rapports/service-constructeur-de-rapports';
import { LIBELLES_SERVICE_TABLEAUX_DE_BORD } from './libelles-service-tableaux-de-bord';

export type TypeDeGraphique = 'BARRES' | 'LIGNES' | 'ANNEAU' | 'INDICATEUR';
export type Agregat = 'COMPTE' | 'SOMME' | 'MOYENNE' | 'MINIMUM' | 'MAXIMUM';
export type Granularite = 'VALEUR' | 'JOUR' | 'MOIS' | 'ANNEE';

export const TYPES: readonly TypeDeGraphique[] = ['BARRES', 'LIGNES', 'ANNEAU', 'INDICATEUR'];
export const AGREGATS: readonly Agregat[] = ['COMPTE', 'SOMME', 'MOYENNE', 'MINIMUM', 'MAXIMUM'];
export const GRANULARITES: readonly Granularite[] = ['VALEUR', 'JOUR', 'MOIS', 'ANNEE'];

/** Ce qu'une tuile demande au serveur (critère 11.3, ADR-0139); le regroupement est absent pour un indicateur. */
export interface SaisieDeGraphique {
  readonly vue: string;
  readonly type: TypeDeGraphique;
  readonly mesure: { readonly agregat: Agregat; readonly colonne: string | null };
  readonly regroupement: { readonly colonne: string; readonly granularite: Granularite } | null;
  readonly filtres: readonly FiltreSaisi[];
}

export interface Tuile {
  readonly titre: string;
  readonly graphique: SaisieDeGraphique;
}

/** Un point : l'étiquette de son groupe (vide si la colonne n'a pas de valeur), sa valeur, la part « autres ». */
export interface Point {
  readonly etiquette: string;
  readonly vide: boolean;
  readonly valeur: number | null;
  readonly autres: boolean;
}

export interface Graphique {
  readonly type: TypeDeGraphique;
  readonly points: readonly Point[];
  readonly tronque: boolean;
}

/** US-618 (critère 11.2) : les lignes pseudonymisées de la vue qui composent un point; {@code suite} s'il en reste. */
export interface DetailDUnPoint {
  readonly entetes: readonly string[];
  readonly lignes: readonly (readonly string[])[];
  readonly suite: boolean;
}

export interface TableauEnregistre {
  readonly identifiant: string;
  readonly nom: string;
  readonly tuiles: readonly Tuile[];
  readonly partage: Partage;
  readonly mien: boolean;
  readonly modifieA: string;
}

type Cle = keyof typeof LIBELLES_SERVICE_TABLEAUX_DE_BORD;

export const LIBELLES_DES_TYPES = (traduire: Traduction<Cle> = livre(LIBELLES_SERVICE_TABLEAUX_DE_BORD)): Readonly<Record<TypeDeGraphique, string>> => ({
  get BARRES() { return traduire('ecran.service-tableaux-de-bord.barres'); },
  get LIGNES() { return traduire('ecran.service-tableaux-de-bord.lignes'); },
  get ANNEAU() { return traduire('ecran.service-tableaux-de-bord.anneau'); },
  get INDICATEUR() { return traduire('ecran.service-tableaux-de-bord.indicateur'); },
});

export const LIBELLES_DES_AGREGATS = (traduire: Traduction<Cle> = livre(LIBELLES_SERVICE_TABLEAUX_DE_BORD)): Readonly<Record<Agregat, string>> => ({
  get COMPTE() { return traduire('ecran.service-tableaux-de-bord.compte'); },
  get SOMME() { return traduire('ecran.service-tableaux-de-bord.somme'); },
  get MOYENNE() { return traduire('ecran.service-tableaux-de-bord.moyenne'); },
  get MINIMUM() { return traduire('ecran.service-tableaux-de-bord.minimum'); },
  get MAXIMUM() { return traduire('ecran.service-tableaux-de-bord.maximum'); },
});

export const LIBELLES_DES_GRANULARITES = (traduire: Traduction<Cle> = livre(LIBELLES_SERVICE_TABLEAUX_DE_BORD)): Readonly<Record<Granularite, string>> => ({
  get VALEUR() { return traduire('ecran.service-tableaux-de-bord.par-valeur'); },
  get JOUR() { return traduire('ecran.service-tableaux-de-bord.par-jour'); },
  get MOIS() { return traduire('ecran.service-tableaux-de-bord.par-mois'); },
  get ANNEE() { return traduire('ecran.service-tableaux-de-bord.par-annee'); },
});

/** Une colonne datée se regroupe aussi par jour, mois ou année; les autres, par valeur seulement. */
export function estDatee(nature: Nature | undefined): boolean {
  return nature === 'DATE' || nature === 'INSTANT';
}

/** Les règles de forme que le domaine applique (ADR-0139), pour ne proposer que ce qu'il acceptera. */
export function graphiqueComplet(graphique: SaisieDeGraphique, vue: VueDuCatalogue | null): boolean {
  if (!vue || graphique.vue !== vue.nom) {
    return false;
  }
  const mesureOk = graphique.mesure.agregat === 'COMPTE' || !!graphique.mesure.colonne;
  const regroupementOk = graphique.type === 'INDICATEUR' ? graphique.regroupement === null
    : !!graphique.regroupement?.colonne;
  const anneauOk = graphique.type !== 'ANNEAU' || ['COMPTE', 'SOMME'].includes(graphique.mesure.agregat);
  const filtresOk = graphique.filtres.every((filtre) => filtre.colonne !== '' && filtre.valeur.trim() !== '');
  return mesureOk && regroupementOk && anneauOk && filtresOk;
}

/**
 * Les tableaux de bord graphiques sur les vues analytiques (critère 11.3 du Devis, ADR-0139) : graphique d'une
 * tuile, tableaux enregistrés. Le catalogue des vues est celui du constructeur de rapports. Chaque adresse est écrite
 * entière au point d'appel.
 */
@Injectable({ providedIn: 'root' })
export class ServiceTableauxDeBord {
  private readonly http = inject(HttpClient);

  /** Sans annonce : un refus s'affiche dans la tuile qui l'a reçu, non en message général (une tuile par refus). */
  graphique(saisie: SaisieDeGraphique): Promise<Graphique> {
    return firstValueFrom(this.http.post<Graphique>(urlApi('/api/rapports/analytique/graphique'), saisie,
      { context: new HttpContext().set(SANS_ANNONCE, true) }));
  }

  /** Le détail d'un point : sans annonce, le refus s'affiche sous la tuile, comme celui de son graphique. */
  detail(graphique: SaisieDeGraphique, point: Point): Promise<DetailDUnPoint> {
    return firstValueFrom(this.http.post<DetailDUnPoint>(urlApi('/api/rapports/analytique/graphique/detail'),
      { graphique, etiquette: point.etiquette, vide: point.vide, autres: point.autres },
      { context: new HttpContext().set(SANS_ANNONCE, true) }));
  }

  tableaux(): Promise<TableauEnregistre[]> {
    return firstValueFrom(this.http.get<TableauEnregistre[]>(urlApi('/api/rapports/analytique/tableaux-de-bord')));
  }

  enregistrer(nom: string, tuiles: readonly Tuile[], partage: Partage): Promise<TableauEnregistre> {
    return firstValueFrom(
      this.http.post<TableauEnregistre>(urlApi('/api/rapports/analytique/tableaux-de-bord'), { nom, tuiles, partage }),
    );
  }

  modifier(identifiant: string, nom: string, tuiles: readonly Tuile[], partage: Partage): Promise<TableauEnregistre> {
    return firstValueFrom(
      this.http.put<TableauEnregistre>(
        urlApi(`/api/rapports/analytique/tableaux-de-bord/${encodeURIComponent(identifiant)}`),
        { nom, tuiles, partage },
      ),
    );
  }

  supprimer(identifiant: string): Promise<void> {
    return firstValueFrom(
      this.http.delete<void>(urlApi(`/api/rapports/analytique/tableaux-de-bord/${encodeURIComponent(identifiant)}`)),
    );
  }
}
