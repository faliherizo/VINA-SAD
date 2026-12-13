import { HttpClient, HttpResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Page } from '../../partage/modeles-pagination';

/** Les deux modèles de licence du bordereau (items 5 à 10, ou 11 et 12). */
export type ModeleDeLicence = 'UTILISATEURS' | 'USAGERS';
export type TypeDeSuivi = 'COURT_TERME' | 'LONG_TERME';
export type FormatDExport = 'CSV' | 'PDF' | 'JSON';
export const FORMATS_D_EXPORT: readonly FormatDExport[] = ['CSV', 'PDF', 'JSON'];
export type SituationDuMois = 'PROVISOIRE' | 'CLOS' | 'SANS_CONTRAT' | 'SANS_GRILLE' | 'HORS_CONTRAT';

/**
 * Ce qu'un type de suivi donne pour le mois. Les montants arrivent en texte décimal exact (« 125.75 ») : aucun
 * calcul ne se fait ici, l'écran les montre tels quels. Le serveur omet les valeurs nulles.
 */
export interface FacturationDuType {
  readonly type: TypeDeSuivi;
  readonly facturables: number;
  readonly coutUnitaireAnnuel?: string | null;
  readonly montant?: string | null;
  readonly cumulUsagersMois: number;
  readonly volumeAnnuel?: number | null;
  readonly consommation?: number | null;
  readonly ecartAuProrata?: number | null;
  readonly alerte: boolean;
}

export interface EffectifsDuMois {
  readonly actifsAuDebut: number;
  readonly nouveaux: number;
  readonly termines: number;
  readonly actifsALaFin: number;
  readonly facturablesCourtTerme: number;
  readonly facturablesLongTerme: number;
  readonly basculesEnLongTerme: number;
}

export interface TotauxDuReleve {
  readonly etablissement: string;
  readonly mois: string;
  readonly modele: ModeleDeLicence;
  readonly anneeDuContrat: number;
  readonly versionDeLaGrille: number;
  readonly effectifs: EffectifsDuMois;
  readonly courtTerme: FacturationDuType;
  readonly longTerme: FacturationDuType;
  readonly montantTotal?: string | null;
}

export interface ClotureDuReleve {
  readonly empreinte: string;
  readonly closLe: string;
  readonly closPar: string;
  readonly versionDuSel: number;
  readonly integre: boolean;
}

export interface AvoirDuReleve {
  readonly numero: number;
  readonly montant: string;
  readonly motif: string;
  readonly emisLe: string;
  readonly emisPar: string;
}

/** Un relevé mensuel : des totaux seulement, jamais un usager. */
export interface ReleveMensuel {
  readonly totaux: TotauxDuReleve;
  readonly etat: 'PROVISOIRE' | 'CLOS';
  readonly cloture?: ClotureDuReleve | null;
  readonly avoirs: readonly AvoirDuReleve[];
  readonly totalDesAvoirs: string;
  readonly montantNet?: string | null;
}

export interface MoisClos {
  readonly mois: string;
  readonly montantTotal: string;
  readonly totalDesAvoirs: string;
  readonly montantNet: string;
  readonly facturablesCourtTerme: number;
  readonly facturablesLongTerme: number;
  readonly empreinte: string;
  readonly closLe: string;
}

/** Une ligne du détail, sous pseudonyme : l'établissement seul la reçoit. */
export interface LigneDuReleve {
  readonly pseudonyme: string;
  readonly type: TypeDeSuivi;
  readonly basculeEnLongTerme: boolean;
}

export interface PrixDeLaGrille {
  readonly item: number;
  readonly annee: number;
  readonly coutUnitaireAnnuel: string;
  readonly volume?: number | null;
}

export interface VersionDeGrille {
  readonly version: number;
  readonly modele: ModeleDeLicence;
  readonly seuilDAlerte: number;
  readonly saisieLe: string;
  readonly saisiePar: string;
  readonly prix: readonly PrixDeLaGrille[];
}

export interface GrillesDePrix {
  readonly etablissement: string;
  readonly enVigueur?: VersionDeGrille | null;
  readonly versions: readonly VersionDeGrille[];
}

export interface SaisieDeGrille {
  readonly modele: ModeleDeLicence;
  readonly seuilDAlerte: number;
  readonly prix: readonly PrixDeLaGrille[];
}

export interface LigneDuTableauDeBord {
  readonly etablissement: string;
  readonly nom: string;
  readonly situation: SituationDuMois;
  readonly modele?: ModeleDeLicence | null;
  readonly facturablesCourtTerme: number;
  readonly facturablesLongTerme: number;
  readonly montantTotal?: string | null;
  readonly montantNet?: string | null;
  readonly consommationCourtTerme?: number | null;
  readonly consommationLongTerme?: number | null;
  readonly alerte: boolean;
}

export interface TableauDeBordDeLaFacturation {
  readonly mois: string;
  readonly etablissements: readonly LigneDuTableauDeBord[];
  readonly montantTotal: string;
  readonly montantNet: string;
  readonly tendance: readonly { readonly mois: string; readonly montantNet: string }[];
}

/** Un fichier exporté : son contenu et le nom que le serveur propose. */
export interface FichierExporte {
  readonly contenu: Blob;
  readonly nom: string;
}

const EXPLOITATION = '/api/exploitation/facturation-des-usagers';
const ETABLISSEMENT = '/api/facturation-des-usagers/releves';

/**
 * Facturation des usagers court et long terme (US-630, ADR-0250). L'exploitation de la plateforme reçoit des totaux;
 * l'établissement, ses relevés et leur détail sous pseudonyme. Deux familles d'adresses, deux publics.
 */
@Injectable({ providedIn: 'root' })
export class ServiceFacturationDesUsagers {
  private readonly http = inject(HttpClient);

  tableauDeBord(mois: string): Promise<TableauDeBordDeLaFacturation> {
    return firstValueFrom(this.http.get<TableauDeBordDeLaFacturation>(urlApi('/api/exploitation/facturation-des-usagers/tableau-de-bord'),
      { params: { mois } }));
  }

  grille(code: string): Promise<GrillesDePrix> {
    return firstValueFrom(this.http.get<GrillesDePrix>(urlApi(`${EXPLOITATION}/etablissements/${code}/grille`)));
  }

  definirLaGrille(code: string, saisie: SaisieDeGrille): Promise<GrillesDePrix> {
    return firstValueFrom(this.http.put<GrillesDePrix>(urlApi(`${EXPLOITATION}/etablissements/${code}/grille`),
      saisie));
  }

  releveDeLExploitation(code: string, mois: string): Promise<ReleveMensuel> {
    return firstValueFrom(this.http.get<ReleveMensuel>(urlApi(`${EXPLOITATION}/etablissements/${code}/releves/${mois}`)));
  }

  historiqueDeLExploitation(code: string): Promise<readonly MoisClos[]> {
    return firstValueFrom(this.http.get<MoisClos[]>(urlApi(`${EXPLOITATION}/etablissements/${code}/releves`)));
  }

  clore(code: string, mois: string): Promise<ReleveMensuel> {
    return firstValueFrom(this.http.post<ReleveMensuel>(
      urlApi(`${EXPLOITATION}/etablissements/${code}/releves/${mois}/cloture`), {}));
  }

  emettreUnAvoir(code: string, mois: string, montant: string, motif: string): Promise<ReleveMensuel> {
    return firstValueFrom(this.http.post<ReleveMensuel>(
      urlApi(`${EXPLOITATION}/etablissements/${code}/releves/${mois}/avoirs`), { montant, motif }));
  }

  exporterPourLExploitation(code: string, mois: string, format: FormatDExport): Promise<FichierExporte> {
    return this.telecharger(`${EXPLOITATION}/etablissements/${code}/releves/${mois}/export`, format);
  }

  releve(mois: string): Promise<ReleveMensuel> {
    return firstValueFrom(this.http.get<ReleveMensuel>(urlApi(`${ETABLISSEMENT}/${mois}`)));
  }

  lignes(mois: string, page: number, taille: number): Promise<Page<LigneDuReleve>> {
    return firstValueFrom(this.http.get<Page<LigneDuReleve>>(urlApi(`${ETABLISSEMENT}/${mois}/lignes`),
      { params: { page, taille } }));
  }

  historique(): Promise<readonly MoisClos[]> {
    return firstValueFrom(this.http.get<MoisClos[]>(urlApi(ETABLISSEMENT)));
  }

  exporter(mois: string, format: FormatDExport): Promise<FichierExporte> {
    return this.telecharger(`${ETABLISSEMENT}/${mois}/export`, format);
  }

  private async telecharger(adresse: string, format: FormatDExport): Promise<FichierExporte> {
    const reponse: HttpResponse<Blob> = await firstValueFrom(this.http.get(urlApi(adresse),
      { params: { format }, responseType: 'blob', observe: 'response' }));
    return { contenu: reponse.body ?? new Blob(), nom: nomDuFichier(reponse.headers.get('Content-Disposition'), format) };
  }
}

/** Le nom que le serveur propose (« attachment; filename="…" »), sinon un nom générique. */
export function nomDuFichier(disposition: string | null, format: FormatDExport): string {
  const trouve = disposition?.match(/filename="([^"]+)"/);
  return trouve ? trouve[1] : `releve.${format.toLowerCase()}`;
}

/** Le mois précédent le jour donné, AAAA-MM : le premier mois qui peut se clore. */
export function moisPrecedent(aujourdHui: Date): string {
  const mois = new Date(aujourdHui.getFullYear(), aujourdHui.getMonth() - 1, 1);
  return `${mois.getFullYear()}-${String(mois.getMonth() + 1).padStart(2, '0')}`;
}

/** Enregistre un fichier reçu sous son nom. */
export function enregistrer(fichier: FichierExporte): void {
  const url = URL.createObjectURL(fichier.contenu);
  try {
    const lien = document.createElement('a');
    lien.href = url;
    lien.download = fichier.nom;
    lien.click();
  } finally {
    URL.revokeObjectURL(url);
  }
}
