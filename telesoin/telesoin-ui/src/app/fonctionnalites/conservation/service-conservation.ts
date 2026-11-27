import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_CONSERVATION } from './libelles-service-conservation';
import { regionDuDocument } from '../../noyau/formats-regionaux';

export type ObjetConserve = 'DOSSIER_DE_L_USAGER' | 'JOURNAL_D_UTILISATION' | 'PIECES_JOINTES';
export type SituationDeLEpuration = 'EN_ATTENTE' | 'APPROUVEE' | 'REFUSEE';
export type IssueDEpuration = 'DETRUIT' | 'ARCHIVE' | 'EPARGNE' | 'ECHEC';
/** Ce que dit une version du calendrier à l'échéance (ADR-0092). */
export type ActionALEcheance = 'DETRUIRE' | 'ARCHIVER';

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
  /** Détruire ou archiver à l'échéance (ADR-0092). */
  readonly aLEcheance?: ActionALEcheance;
  readonly aLEcheanceEnClair?: string;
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
  /** La règle fixée de la catégorie conserve ses pièces contre la destruction du dossier (critère 3.7, ADR-0138). */
  readonly lEmporteSurLeDossier?: boolean;
}

/** Les réglages d'archivage de l'établissement, paramètres du module « conservation » (critère 3.8, ADR-0138). */
export interface ReglagesDArchivage {
  readonly dureeMois: number | null;
  readonly permanente: boolean;
  readonly dureeEnClair: string;
  readonly lieu: string | null;
  readonly lieuEnClair: string;
  readonly destination: string | null;
  readonly completes: boolean;
  /** Ce qui manque pour archiver, en clair; vide si l'archivage est admis. */
  readonly manques: readonly string[];
}

/** La durée et le lieu de conservation d'une archive scellée (ADR-0138). */
export interface ConservationDeLArchive {
  readonly dureeMois: number | null;
  readonly conserverJusquAu: string | null;
  readonly lieu: string;
  readonly lieuEnClair: string;
  readonly destination: string | null;
  readonly enClair: string;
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
  /** Détruire, archiver (ADR-0092). */
  readonly actionsALEcheance?: readonly { readonly code: ActionALEcheance; readonly libelle: string }[];
  /** Durée et lieu de l'archive (ADR-0138). */
  readonly archivage?: ReglagesDArchivage;
}

export interface NouvelleRegle {
  readonly categorie: string;
  readonly dureeMois: number | null;
  readonly permanente: boolean;
  readonly pointDeDepart: string;
  readonly enVigueurLe: string;
  readonly referenceDApprobation: string;
  /** Vide : détruire, comme avant l'archivage (ADR-0092). */
  readonly aLEcheance?: ActionALEcheance;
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
  /** Dossiers archivés (ADR-0092). */
  readonly archives?: number;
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
  /** Détruire, ou archiver le dossier (ADR-0092). */
  readonly aLEcheance?: ActionALEcheance;
  readonly aLEcheanceEnClair?: string;
}

/** Le paquet d'archive scellé d'un dossier (ADR-0092). */
export interface PaquetScelle {
  readonly identifiant: string;
  readonly nomDuFichier: string;
  readonly format: string;
  readonly taille: number;
  readonly empreinte: string;
  readonly chiffre: boolean;
}

/** Un dossier archivé, en conservation semi-active (ADR-0092). */
export interface VueArchive {
  readonly usager: string;
  readonly nomAffichage: string | null;
  readonly archiveLe: string;
  readonly archivePar: string;
  readonly epuration: string;
  readonly nomDuFichier: string;
  readonly format: string;
  readonly formatEnClair: string;
  readonly taille: number;
  readonly empreinte: string;
  readonly chiffrePour: string | null;
  /** Durée et lieu de l'archive (ADR-0138); absents d'une archive scellée avant leur réglage. */
  readonly conservation?: ConservationDeLArchive | null;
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
  /** Le paquet d'archive d'un dossier archivé (ADR-0092). */
  readonly paquet?: PaquetScelle | null;
}

export interface RapportDEpuration {
  readonly executeePar: string;
  readonly debut: string;
  readonly fin: string;
  readonly detruits: number;
  readonly archives?: number;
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

  /** Les dossiers archivés (ADR-0092). */
  archives(): Promise<VueArchive[]> {
    return firstValueFrom(this.http.get<VueArchive[]>(urlApi('/api/conservation/archives')));
  }

  /** Le paquet d'archive du dossier, tel qu'il a été scellé; sa relecture est journalisée. */
  paquet(usager: string): Promise<Blob> {
    return firstValueFrom(
      this.http.get(urlApi(`/api/conservation/archives/${encodeURIComponent(usager)}/paquet`), {
        responseType: 'blob',
      }),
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
export function effetDeLaRegle(categorie: CategorieDeConservation, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CONSERVATION> = livre(LIBELLES_SERVICE_CONSERVATION)): string {
  const regle = categorie.enVigueur;
  if (!categorie.objet) {
    return traduire('ecran.service-conservation.categorie-documentaire-la-plateforme');
  }
  if (categorie.objet === 'PIECES_JOINTES' && !categorie.categorieDePiece) {
    return traduire('ecran.service-conservation.aucune-categorie-de-piece-jointe');
  }
  if (!regle || ((regle.dureeMois ?? null) === null && !regle.permanente)) {
    return traduire('ecran.service-conservation.duree-a-fixer-par-l-etablissement-rien');
  }
  if (regle.permanente) {
    return traduire('ecran.service-conservation.conservation-permanente-rien-n-est-detruit');
  }
  if (categorie.objet === 'PIECES_JOINTES') {
    return traduire('ecran.service-conservation.pieces-epurables-apres-leur-depot', { categorieDePiece: categorie.categorieDePiece, dureeEnClair: regle.dureeEnClair });
  }
  if (regle.aLEcheance === 'ARCHIVER') {
    return traduire('ecran.service-conservation.archive-apres-sur-approbation-seulement', { dureeEnClair: regle.dureeEnClair, pointDeDepartEnClair: regle.pointDeDepartEnClair.toLowerCase() });
  }
  return traduire('ecran.service-conservation.epurable-apres-sur-approbation-seulement', { dureeEnClair: regle.dureeEnClair, pointDeDepartEnClair: regle.pointDeDepartEnClair.toLowerCase() });
}

/** Le bilan d'une épuration en une phrase : la couleur ne le dit jamais seule. Les archivés, s'il y en a (ADR-0092). */
export function bilanEnClair(resume: { detruits: number; archives?: number; epargnes: number; echecs: number }, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CONSERVATION> = livre(LIBELLES_SERVICE_CONSERVATION)): string {
  const archives = resume.archives ? (traduire('ecran.service-conservation.archive', { archives: resume.archives }) + ' ') : '';
  return traduire('ecran.service-conservation.detruit-s-epargne-s-echec', { detruits: resume.detruits, archives, epargnes: resume.epargnes, echecs: resume.echecs });
}

/** Une taille de paquet lisible : « 12,3 Ko », ou « 12.3 KB » en anglais (ADR-0121). */
export function tailleEnClair(octets: number): string {
  const region = regionDuDocument();
  const [o, ko, mo] = region === 'en-CA' ? ['B', 'KB', 'MB'] : ['o', 'Ko', 'Mo'];
  const decimale = new Intl.NumberFormat(region, { minimumFractionDigits: 1, maximumFractionDigits: 1 });
  if (octets < 1024) {
    return `${octets} ${o}`;
  }
  if (octets < 1024 * 1024) {
    return `${decimale.format(octets / 1024)} ${ko}`;
  }
  return `${decimale.format(octets / (1024 * 1024))} ${mo}`;
}
