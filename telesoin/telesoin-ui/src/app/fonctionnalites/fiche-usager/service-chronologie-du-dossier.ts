import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Page } from '../../partage/modeles-pagination';
import { LIGNES_PAR_PAGE } from '../../partage/pagination-locale';

/** Une rubrique du dossier que l'établissement offre aujourd'hui (ADR-0042). */
export interface RubriqueDuDossier {
  readonly code: string;
  readonly libelle: string;
}

/** Un service ou un acte réalisé cité au dossier : proposé en filtre et affiché sous l'élément. */
export interface ValeurCitee {
  readonly identifiant: string;
  readonly libelle: string;
}

export interface ComplementDElement {
  readonly nature: string;
  readonly texte: string;
  readonly auteur?: string | null;
  readonly consigneA: string;
}

/** Un élément de la chronologie : une note, une fiche, une version de plan, une demande… (critère 3.6). */
export interface ElementDeChronologie {
  readonly identifiant: string;
  readonly rubrique: string;
  readonly rubriqueLibelle: string;
  readonly titre: string;
  readonly detail?: string | null;
  readonly effetA: string;
  readonly consigneA: string;
  readonly auteur?: string | null;
  readonly equipe?: string | null;
  readonly signalements: readonly string[];
  readonly complements: readonly ComplementDElement[];
  readonly lieA?: string | null;
  readonly service?: ValeurCitee | null;
  readonly actes?: readonly ValeurCitee[];
}

/** Une ligne de l'historique : qui a modifié quoi, et quand (critère 3.4). */
export interface ModificationDuDossier {
  readonly identifiant: string;
  readonly rubrique: string;
  readonly rubriqueLibelle: string;
  readonly objet: string;
  readonly changements: readonly string[];
  readonly auteur: string;
  readonly consigneeA: string;
}

export interface ResultatDuDossier<T> {
  readonly page: Page<T>;
  readonly rubriques: readonly RubriqueDuDossier[];
  /** Les services et les actes que portent les éléments lisibles du dossier (chronologie seulement). */
  readonly services?: readonly ValeurCitee[];
  readonly actes?: readonly ValeurCitee[];
}

/** Les filtres tels que l'écran les tient; un filtre vide n'est pas envoyé. */
export interface FiltresDuDossier {
  rubriques: string[];
  du: string;
  au: string;
  auteur: string;
  equipe: string;
  texte: string;
  service: string;
  acte: string;
}

export interface EquipeDuFiltre {
  readonly identifiant: string;
  readonly libelle: string;
}

export function filtresVides(): FiltresDuDossier {
  return { rubriques: [], du: '', au: '', auteur: '', equipe: '', texte: '', service: '', acte: '' };
}

/** Le nombre de filtres réellement donnés, pour le dire sur le bouton qui les ouvre. */
export function nombreDeFiltres(filtres: FiltresDuDossier): number {
  const textes = [filtres.du, filtres.au, filtres.auteur, filtres.equipe, filtres.texte, filtres.service, filtres.acte].filter(
    (valeur) => valeur.trim() !== '',
  ).length;
  return textes + (filtres.rubriques.length > 0 ? 1 : 0);
}

/**
 * Les paramètres de la requête : rubriques répétées, puis chaque filtre donné, puis la page. L'équipe, le
 * service et l'acte ne valent que pour la chronologie : une modification de l'historique n'en porte pas.
 */
export function parametresDe(filtres: FiltresDuDossier, page: number, avecEquipe: boolean): HttpParams {
  let parametres = new HttpParams();
  for (const rubrique of filtres.rubriques) {
    parametres = parametres.append('rubriques', rubrique);
  }
  const donnes: [string, string][] = [
    ['du', filtres.du],
    ['au', filtres.au],
    ['auteur', filtres.auteur],
    ['texte', filtres.texte],
  ];
  if (avecEquipe) {
    donnes.push(['equipe', filtres.equipe], ['service', filtres.service], ['acte', filtres.acte]);
  }
  for (const [cle, valeur] of donnes) {
    if (valeur.trim() !== '') {
      parametres = parametres.set(cle, valeur.trim());
    }
  }
  return parametres.set('page', page).set('taille', LIGNES_PAR_PAGE);
}

/**
 * Chronologie unifiée et historique du dossier d'un usager (critères 3.4 et 3.6 du Devis, ADR-0042). Le
 * serveur lit chaque rubrique sous ses propres droits : l'écran ne filtre rien de plus que ce qu'on lui
 * demande.
 */
@Injectable({ providedIn: 'root' })
export class ServiceChronologieDuDossier {
  private readonly http = inject(HttpClient);

  chronologie(usager: string, filtres: FiltresDuDossier, page = 0): Promise<ResultatDuDossier<ElementDeChronologie>> {
    return firstValueFrom(
      this.http.get<ResultatDuDossier<ElementDeChronologie>>(
        urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/dossier/chronologie`),
        { params: parametresDe(filtres, page, true) },
      ),
    );
  }

  historique(usager: string, filtres: FiltresDuDossier, page = 0): Promise<ResultatDuDossier<ModificationDuDossier>> {
    return firstValueFrom(
      this.http.get<ResultatDuDossier<ModificationDuDossier>>(
        urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/dossier/historique`),
        { params: parametresDe(filtres, page, false) },
      ),
    );
  }

  /** Les équipes de l'établissement, pour le filtre; sans droit de les lire, aucune. */
  async equipes(): Promise<readonly EquipeDuFiltre[]> {
    try {
      return await firstValueFrom(this.http.get<EquipeDuFiltre[]>(urlApi('/api/organisation/equipes')));
    } catch {
      return [];
    }
  }
}
