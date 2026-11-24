import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export type ObjetConserve = 'DOSSIER_DE_L_USAGER' | 'JOURNAL_D_UTILISATION' | 'PIECES_JOINTES';
export type SituationDeLEpuration = 'EN_ATTENTE' | 'APPROUVEE' | 'REFUSEE';
export type IssueDEpuration = 'DETRUIT' | 'EPARGNE' | 'ECHEC';

/** Une version d'une règle du calendrier de conservation, telle que consignée. */
export interface VueRegle {
  readonly identifiant: string;
  readonly version: number;
  readonly dureeMois: number | null;
  readonly permanente: boolean;
  readonly dureeEnClair: string;
  readonly pointDeDepart: string;
  readonly pointDeDepartEnClair: string;
  readonly enVigueurLe: string;
  readonly referenceDApprobation: string;
  readonly consigneePar: string;
  readonly consigneeA: string;
}

/** Une catégorie du référentiel, sa règle en vigueur et l'historique de ses versions. */
export interface CategorieDeConservation {
  readonly identifiant: string;
  readonly libelle: string;
  readonly active: boolean;
  readonly objet: ObjetConserve | null;
  readonly objetEnClair: string;
  readonly pointsDeDepartAdmis: readonly string[];
  readonly enVigueur: VueRegle | null;
  readonly versions: readonly VueRegle[];
  /** Code de la catégorie de pièce jointe visée, pour les pièces jointes seulement (ADR-0091). */
  readonly categorieDePiece?: string | null;
}

export interface PointDeDepart {
  readonly code: string;
  readonly libelle: string;
}

export interface CalendrierDeConservation {
  readonly categories: readonly CategorieDeConservation[];
  readonly pointsDeDepart: readonly PointDeDepart[];
  readonly fuseau: string;
  readonly aujourdhui: string;
}

export interface NouvelleRegle {
  readonly categorie: string;
  readonly dureeMois: number | null;
  readonly permanente: boolean;
  readonly pointDeDepart: string;
  readonly enVigueurLe: string;
  readonly referenceDApprobation: string;
}

export interface ActeDeGel {
  readonly motif: string;
  readonly autorite: string;
  readonly par: string;
  readonly a: string;
}

export interface VueGel {
  readonly identifiant: string;
  readonly portee: 'USAGER' | 'CATEGORIE';
  readonly usager: string | null;
  readonly categorie: string | null;
  readonly categorieLibelle: string | null;
  readonly actif: boolean;
  readonly motif: string;
  readonly autorite: string;
  readonly posePar: string;
  readonly poseA: string;
  readonly levee: ActeDeGel | null;
}

export interface NouveauGel {
  readonly usager: string | null;
  readonly categorie: string | null;
  readonly motif: string;
  readonly autorite: string;
}

export interface MotifEtAutorite {
  readonly motif: string;
  readonly autorite: string;
}

export interface ResumeDEpuration {
  readonly identifiant: string;
  readonly proposeePar: string;
  readonly proposeeA: string;
  readonly elements: number;
  readonly situation: SituationDeLEpuration;
  readonly situationEnClair: string;
  readonly decideePar: string | null;
  readonly decideeA: string | null;
  readonly detruits: number;
  readonly epargnes: number;
  readonly echecs: number;
}

export interface ElementDEpuration {
  readonly rang: number;
  readonly objet: ObjetConserve;
  readonly objetEnClair: string;
  readonly usager: string | null;
  readonly echeance: string;
  readonly volume: number;
  readonly fondement: string;
  /** Catégorie de pièce jointe visée, pour les pièces jointes seulement (ADR-0091). */
  readonly categorieDePiece?: string | null;
}

export interface ResultatDEpuration {
  readonly rang: number;
  readonly issue: IssueDEpuration;
  readonly issueEnClair: string;
  readonly detail: string;
  readonly instruction: string | null;
  readonly volume: number | null;
  /** Éléments effacés un à un — les pièces jointes, par leur identifiant (ADR-0091). */
  readonly effaces?: readonly string[];
}

export interface RapportDEpuration {
  readonly executeePar: string;
  readonly debut: string;
  readonly fin: string;
  readonly detruits: number;
  readonly epargnes: number;
  readonly echecs: number;
  readonly resultats: readonly ResultatDEpuration[];
}

export interface DecisionDEpuration {
  readonly approuvee: boolean;
  readonly par: string;
  readonly a: string;
  readonly motif: string | null;
}

export interface VueEpuration {
  readonly identifiant: string;
  readonly proposeePar: string;
  readonly proposeeA: string;
  readonly situation: SituationDeLEpuration;
  readonly situationEnClair: string;
  readonly elements: readonly ElementDEpuration[];
  readonly decision: DecisionDEpuration | null;
  readonly rapport: RapportDEpuration | null;
}

/**
 * Conservation, gel et épuration (critère 16.19 du Devis, ADR-0036) : le calendrier de conservation
 * par catégorie, les gels qui suspendent toute épuration, et les épurations proposées, approuvées ou
 * refusées avec leur rapport d'exécution.
 */
@Injectable({ providedIn: 'root' })
export class ServiceConservation {
  private readonly http = inject(HttpClient);

  calendrier(): Promise<CalendrierDeConservation> {
    return firstValueFrom(this.http.get<CalendrierDeConservation>(urlApi('/api/conservation/calendrier')));
  }

  async consignerUneRegle(regle: NouvelleRegle): Promise<void> {
    await firstValueFrom(this.http.post(urlApi('/api/conservation/calendrier'), regle));
  }

  gels(): Promise<VueGel[]> {
    return firstValueFrom(this.http.get<VueGel[]>(urlApi('/api/conservation/gels')));
  }

  async poserUnGel(gel: NouveauGel): Promise<void> {
    await firstValueFrom(this.http.post(urlApi('/api/conservation/gels'), gel));
  }

  async leverUnGel(gel: string, levee: MotifEtAutorite): Promise<void> {
    await firstValueFrom(this.http.post(urlApi(`/api/conservation/gels/${encodeURIComponent(gel)}/levee`), levee));
  }

  epurations(): Promise<ResumeDEpuration[]> {
    return firstValueFrom(this.http.get<ResumeDEpuration[]>(urlApi('/api/conservation/epurations')));
  }

  proposer(): Promise<VueEpuration> {
    return firstValueFrom(this.http.post<VueEpuration>(urlApi('/api/conservation/epurations'), null));
  }

  epuration(identifiant: string): Promise<VueEpuration> {
    return firstValueFrom(
      this.http.get<VueEpuration>(urlApi(`/api/conservation/epurations/${encodeURIComponent(identifiant)}`)),
    );
  }

  approuver(identifiant: string, motif: string | null): Promise<VueEpuration> {
    return firstValueFrom(
      this.http.post<VueEpuration>(
        urlApi(`/api/conservation/epurations/${encodeURIComponent(identifiant)}/approbation`),
        { motif },
      ),
    );
  }

  refuser(identifiant: string, motif: string): Promise<VueEpuration> {
    return firstValueFrom(
      this.http.post<VueEpuration>(
        urlApi(`/api/conservation/epurations/${encodeURIComponent(identifiant)}/refus`),
        { motif },
      ),
    );
  }
}

/** Ce que la règle en vigueur fait de la catégorie : sans règle, rien n'est détruit. */
export function effetDeLaRegle(categorie: CategorieDeConservation): string {
  const regle = categorie.enVigueur;
  if (!categorie.objet) {
    return 'Catégorie documentaire : la plateforme n’en épure rien.';
  }
  if (categorie.objet === 'PIECES_JOINTES' && !categorie.categorieDePiece) {
    return 'Aucune catégorie de pièce jointe n’est désignée (attribut du référentiel) : rien n’est épuré.';
  }
  if (!regle || ((regle.dureeMois ?? null) === null && !regle.permanente)) {
    return 'Durée à fixer par l’établissement : rien n’est détruit tant qu’elle ne l’est pas.';
  }
  if (regle.permanente) {
    return 'Conservation permanente : rien n’est détruit.';
  }
  if (categorie.objet === 'PIECES_JOINTES') {
    return `Pièces « ${categorie.categorieDePiece} » épurables ${regle.dureeEnClair} après leur dépôt, sur approbation `
      + 'seulement; le reste du dossier n’est pas touché.';
  }
  return `Épurable ${regle.dureeEnClair} après ${regle.pointDeDepartEnClair.toLowerCase()}, sur approbation seulement.`;
}

/** Le bilan d'une épuration en une phrase : la couleur ne le dit jamais seule. */
export function bilanEnClair(resume: { detruits: number; epargnes: number; echecs: number }): string {
  return `${resume.detruits} détruit(s), ${resume.epargnes} épargné(s), ${resume.echecs} échec(s)`;
}
