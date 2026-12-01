import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Choix } from '../organisation/service-organisation';
import { VueRapport } from './service-rapports';

/** Les deux rapports qui lisent les indicateurs des cibles de Santé Québec (ADR-0175). */
export const RAPPORT_DES_USAGERS = 'usagers_en_attente_premier_service';
export const RAPPORT_DE_LA_DUREE = 'duree_attente_premier_service';

/** La période de l'attente écoulée lue au suivi : les trente jours qui finissent à la date choisie. */
export const JOURS_DE_L_ATTENTE_ECOULEE = 30;

/** Un indicateur qu'une cible peut viser, son unité et les statistiques qu'il admet. */
export interface IndicateurCiblable {
  readonly code: string;
  readonly unite: string;
  readonly statistiques: readonly string[];
  readonly rapport: string;
}

/** Une version de cible, telle que l'établissement l'a déclarée; sans valeur, la cible est à fixer. */
export interface VersionDeCible {
  readonly identifiant: string;
  readonly indicateur: string;
  readonly unite: string;
  readonly statistique: string;
  readonly niveau: string;
  readonly regroupement?: Choix | null;
  readonly valeur?: number | null;
  readonly du: string;
  readonly au?: string | null;
  readonly source?: string | null;
  readonly etat: string;
  readonly declareePar: string;
  readonly declareeLe: string;
}

/** Les cibles de l'établissement, et, pour qui peut en déclarer, les regroupements qu'une cible peut viser. */
export interface CiblesDIndicateurs {
  readonly aujourdHui: string;
  readonly indicateurs: readonly IndicateurCiblable[];
  readonly regroupements: Readonly<Record<string, readonly Choix[]>>;
  readonly versions: readonly VersionDeCible[];
  readonly peutDeclarer: boolean;
}

/** Le formulaire de déclaration; un texte vide vaut « aucun ». */
export interface SaisieDeCible {
  indicateur: string;
  statistique: string;
  niveau: string;
  regroupement: string;
  /** Un champ de nombre rend un nombre, ou rien s'il est vide. */
  cible: string | number | null;
  du: string;
  au: string;
  source: string;
}

/** Une ligne d'indicateur à la date : ses colonnes nommées, telles que le rapport les rend. */
export type LigneDIndicateur = Readonly<Record<string, string>>;

/** Le suivi de l'établissement à une date : une ligne par indicateur, absente si le rapport n'en rend pas. */
export interface SuiviALaDate {
  readonly usagers?: LigneDIndicateur;
  readonly enCours?: LigneDIndicateur;
  readonly ecoulee?: LigneDIndicateur;
}

function texteOuNul(valeur: string | number | null): string | null {
  const texte = String(valeur ?? '').trim();
  return texte === '' ? null : texte;
}

/** Les lignes d'un rapport, chacune lue par le nom de ses colonnes. */
export function lignesNommees(rapport: VueRapport): LigneDIndicateur[] {
  return rapport.lignes.map((ligne) =>
    Object.fromEntries(rapport.colonnes.map((colonne, rang) => [colonne, ligne[rang] ?? ''])),
  );
}

/** La fin du jour choisi, en heure locale : le suivi compte tout ce jour-là. */
export function finDuJour(jour: string): Date {
  const fin = new Date(`${jour}T00:00:00`);
  fin.setDate(fin.getDate() + 1);
  return fin;
}

/**
 * Cibles de Santé Québec applicables au SAD (addenda 1, Q33; ADR-0175) : les lire, en déclarer une version, et suivre
 * les deux indicateurs de l'établissement à une date, par les rapports mêmes du catalogue.
 */
@Injectable({ providedIn: 'root' })
export class ServiceCiblesDIndicateurs {
  private readonly http = inject(HttpClient);

  lire(): Promise<CiblesDIndicateurs> {
    return firstValueFrom(this.http.get<CiblesDIndicateurs>(urlApi('/api/rapports/cibles')));
  }

  declarer(saisie: SaisieDeCible): Promise<CiblesDIndicateurs> {
    return firstValueFrom(this.http.post<CiblesDIndicateurs>(urlApi('/api/rapports/cibles'), {
      indicateur: saisie.indicateur,
      statistique: saisie.statistique,
      niveau: saisie.niveau,
      valeur: saisie.niveau === 'ETABLISSEMENT' ? null : texteOuNul(saisie.regroupement),
      cible: texteOuNul(saisie.cible),
      du: texteOuNul(saisie.du),
      au: texteOuNul(saisie.au),
      source: texteOuNul(saisie.source),
    }));
  }

  /** Les lignes de l'établissement des deux rapports, pour la période qui finit avec le jour choisi. */
  async suivre(jour: string): Promise<SuiviALaDate> {
    const fin = finDuJour(jour);
    const debut = new Date(fin.getTime());
    debut.setDate(debut.getDate() - JOURS_DE_L_ATTENTE_ECOULEE);
    const parametres = new HttpParams().set('debut', debut.toISOString()).set('fin', fin.toISOString())
      .set('filtre', 'niveau:EGAL:ETABLISSEMENT');
    const [usagers, durees] = await Promise.all([
      firstValueFrom(this.http.get<VueRapport>(urlApi(`/api/rapports/${RAPPORT_DES_USAGERS}`), { params: parametres })),
      firstValueFrom(this.http.get<VueRapport>(urlApi(`/api/rapports/${RAPPORT_DE_LA_DUREE}`), { params: parametres })),
    ]);
    const duree = lignesNommees(durees);
    return {
      usagers: lignesNommees(usagers)[0],
      enCours: duree.find((ligne) => ligne['attente'] === 'EN_COURS'),
      ecoulee: duree.find((ligne) => ligne['attente'] === 'ECOULEE'),
    };
  }
}
