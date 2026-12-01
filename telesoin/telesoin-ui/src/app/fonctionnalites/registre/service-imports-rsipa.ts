import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

/** Les renseignements qu'un format du RSIPA sait lire (ChampRsipa, ADR-0177). */
export type ChampRsipa =
  | 'NAM' | 'IDENTIFIANT_SOURCE' | 'NOM' | 'DATE_EVALUATION' | 'PROFIL_ISO_SMAF' | 'SCORE_SMAF'
  | 'TYPE_EVALUATION' | 'NUMERO_EVALUATION' | 'SOMMAIRE_OEMC';
export type EncodageRsipa = 'UTF_8' | 'WINDOWS_1252' | 'ISO_8859_1';
export type SeparateurRsipa = 'POINT_VIRGULE' | 'VIRGULE' | 'TABULATION' | 'BARRE_VERTICALE';
export type EcritureDesDatesRsipa = 'AAAA_MM_JJ' | 'JJ_MM_AAAA';

/** Ce qu'il advient d'une ligne du fichier (IssueRsipa.Nature). */
export type IssueRsipa = 'A_VERSER' | 'DEJA_VERSEE' | 'AMBIGUE' | 'REJETEE';

/** Pourquoi une ligne est rejetée ou ambiguë (MotifRsipa). */
export type MotifRsipa =
  | 'IDENTIFIANT_ABSENT' | 'NAM_INVALIDE' | 'IDENTIFIANT_SOURCE_INVALIDE' | 'DATE_ABSENTE' | 'DATE_ILLISIBLE'
  | 'DATE_FUTURE' | 'PROFIL_ABSENT' | 'PROFIL_INVALIDE' | 'SCORE_INVALIDE' | 'TEXTE_TROP_LONG' | 'FORMULE_DE_TABLEUR'
  | 'LIGNE_ILLISIBLE' | 'LIGNE_EN_DOUBLE' | 'USAGER_INCONNU' | 'IDENTIFIANTS_DISCORDANTS' | 'NOM_DISCORDANT';

/** Une version du format, telle que le serveur la rend. */
export interface VersionDuFormat {
  readonly version: number;
  readonly gabarit: boolean;
  readonly encodage: EncodageRsipa;
  readonly separateur: SeparateurRsipa;
  readonly dates: EcritureDesDatesRsipa;
  readonly systemeSource: string;
  readonly colonnes: Readonly<Partial<Record<ChampRsipa, string>>>;
  readonly motif?: string | null;
  readonly declarePar?: string | null;
  readonly declareLe?: string | null;
}

/** Le format en vigueur, ses versions décrites (la plus récente d'abord) et les renseignements lisibles. */
export interface FormatRsipa {
  readonly enVigueur: VersionDuFormat;
  readonly versions: readonly VersionDuFormat[];
  readonly champs: readonly { readonly champ: ChampRsipa; readonly obligatoire: boolean }[];
}

/** Une version à décrire; une colonne laissée vide n'est pas lue. */
export interface SaisieDeFormat {
  encodage: EncodageRsipa;
  separateur: SeparateurRsipa;
  dates: EcritureDesDatesRsipa;
  systemeSource: string;
  colonnes: Partial<Record<ChampRsipa, string>>;
  motif: string;
}

/** Un usager de l'établissement, reconnaissable. */
export interface UsagerApparie {
  readonly identifiant: string;
  readonly nom: string;
  readonly prenom: string;
  readonly naissance: string;
}

/** Une ligne du compte rendu. */
export interface LigneDuRapport {
  readonly numero: number;
  readonly issue: IssueRsipa;
  readonly motif?: MotifRsipa | null;
  readonly usager?: UsagerApparie | null;
  readonly candidats: readonly UsagerApparie[];
  readonly evaluation?: { readonly evalueeLe: string; readonly profil: number; readonly score?: number | null;
    readonly type?: string | null } | null;
  readonly versee: boolean;
}

/** Le compte rendu d'un essai à blanc ou d'un versement (RapportDImportRsipa). */
export interface RapportRsipa {
  readonly nomDuFichier: string;
  readonly empreinteDuFichier: string;
  readonly versionDuFormat: number;
  readonly comptes: { readonly lignes: number; readonly aVerser: number; readonly dejaVersees: number;
    readonly ambigues: number; readonly rejetees: number; readonly versees: number };
  readonly lignes: readonly LigneDuRapport[];
}

/** Le fichier choisi : son nom et ses octets en base64, que le serveur décode selon le format en vigueur. */
export interface FichierChoisi {
  readonly nom: string;
  readonly contenu: string;
}

/** 2 Mio, comme le serveur : au-delà, le fichier n'est pas même lu. */
export const TAILLE_MAXIMALE_RSIPA = 2 * 1024 * 1024;

/** Les octets du fichier, tels quels, en base64 : l'encodage se déclare au format, il ne se devine pas ici. */
export async function enBase64(fichier: File): Promise<string> {
  const octets = new Uint8Array(await fichier.arrayBuffer());
  let binaire = '';
  for (let debut = 0; debut < octets.length; debut += 0x8000) {
    binaire += String.fromCharCode(...octets.subarray(debut, debut + 0x8000));
  }
  return btoa(binaire);
}

const ADRESSE = '/api/registre-usagers/rsipa';

/**
 * Import des évaluations du RSIPA d'un fichier CSV (addenda 1, Q13; ADR-0177) : le format de l'établissement, l'essai
 * à blanc et le versement, avec les décisions prises sur les lignes ambiguës.
 */
@Injectable({ providedIn: 'root' })
export class ServiceImportsRsipa {
  private readonly http = inject(HttpClient);

  format(): Promise<FormatRsipa> {
    return firstValueFrom(this.http.get<FormatRsipa>(urlApi(`${ADRESSE}/format`)));
  }

  decrire(saisie: SaisieDeFormat): Promise<FormatRsipa> {
    const colonnes = Object.fromEntries(Object.entries(saisie.colonnes)
      .map(([champ, nom]) => [champ, (nom ?? '').trim()]).filter(([, nom]) => nom !== ''));
    return firstValueFrom(this.http.post<FormatRsipa>(urlApi(`${ADRESSE}/format`), {
      ...saisie, systemeSource: saisie.systemeSource.trim(), motif: saisie.motif.trim(), colonnes,
    }));
  }

  essayer(fichier: FichierChoisi): Promise<RapportRsipa> {
    return firstValueFrom(this.http.post<RapportRsipa>(urlApi(`${ADRESSE}/essais`), fichier));
  }

  /** Verse le même fichier; une ligne ambiguë sans usager choisi n'est pas versée. */
  verser(fichier: FichierChoisi, decisions: ReadonlyMap<number, string>): Promise<RapportRsipa> {
    return firstValueFrom(this.http.post<RapportRsipa>(urlApi(`${ADRESSE}/versements`), {
      ...fichier,
      decisions: [...decisions.entries()].filter(([, usager]) => usager !== '')
        .map(([ligne, usager]) => ({ ligne, usager })),
    }));
  }
}
