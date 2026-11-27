import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export type NatureDeSection = 'ELEMENTS' | 'REGISTRE';
export type NatureDeChamp = 'TEXTE' | 'DATE' | 'HEURE';

/** Un champ d'une section de gabarit, dans l'ordre du gabarit (ADR-0142). */
export interface ChampDuGabarit {
  readonly code: string;
  readonly libelle: string;
  readonly libelleAnglais?: string | null;
  readonly nature: NatureDeChamp;
  readonly obligatoire: boolean;
}

/** Une section d'un gabarit; `cloture` nomme la clôture d'une inscription, absente si elle ne se clôt pas. */
export interface SectionDuGabarit {
  readonly code: string;
  readonly libelle: string;
  readonly libelleAnglais?: string | null;
  readonly nature: NatureDeSection;
  readonly obligatoire: boolean;
  readonly cloture?: string | null;
  readonly clotureAnglais?: string | null;
  readonly champs: readonly ChampDuGabarit[];
}

/** Une version d'un gabarit de plan, telle que le serveur la rend. */
export interface GabaritDePlan {
  readonly code: string;
  readonly version: number;
  readonly libelle: string;
  readonly libelleAnglais?: string | null;
  readonly source?: string | null;
  readonly aConfirmer: boolean;
  readonly sections: readonly SectionDuGabarit[];
  readonly definiPar: string;
  readonly definiA: string;
}

/** Le gabarit qu'un type suit; `gabarit` et `version` absents pour un type en forme libre. */
export interface ActivationDeGabarit {
  readonly type: string;
  readonly libelleDuType: string;
  readonly gabarit?: string | null;
  readonly version?: number | null;
  readonly activePar: string;
  readonly activeA: string;
}

export interface GabaritsDePlan {
  readonly versions: readonly GabaritDePlan[];
  readonly activations: readonly ActivationDeGabarit[];
}

export interface ApercuDuGabarit {
  readonly gabarit: GabaritDePlan;
  readonly remplace?: number | null;
}

/** Une inscription en registre lue dans une version de plan. */
export interface InscriptionLue {
  readonly cle: string;
  readonly section: string;
  readonly numero: number;
  readonly inscriteLe: string;
  readonly initiales: string;
  readonly valeurs: Readonly<Record<string, string>>;
  readonly closeLe?: string | null;
  readonly closePar?: string | null;
}

/** Une inscription ajoutée ou close entre deux versions. */
export interface ChangementDInscription {
  readonly inscription: string;
  readonly section: string;
  readonly numero: number;
  readonly nature: 'INSCRITE' | 'CLOSE';
  readonly natureEnClair: string;
}

/**
 * Une inscription telle que le formulaire la tient; `cle` est vide pour une inscription nouvelle, que le serveur
 * numérote. Une inscription reprise d'une version précédente garde sa clé, son numéro et ses valeurs : seule sa
 * clôture peut s'ajouter.
 */
export interface InscriptionSaisie {
  cle: string;
  section: string;
  numero: number | null;
  inscriteLe: string;
  initiales: string;
  valeurs: Record<string, string>;
  closeLe: string;
  closePar: string;
  /** Vrai pour une inscription close dans une version antérieure : elle se relit, elle ne se rouvre pas. */
  readonly closeAvant: boolean;
}

/** Le libellé dans la langue servie; l'anglais absent, le français. */
export function selonLaLangue(langue: string, francais: string, anglais?: string | null): string {
  return langue.startsWith('en') && anglais ? anglais : francais;
}

/** Les inscriptions d'une version, prêtes à réviser : reprises telles quelles, closes ou non. */
export function inscriptionsAReviser(inscriptions: readonly InscriptionLue[] | undefined): InscriptionSaisie[] {
  return (inscriptions ?? []).map((lue) => ({
    cle: lue.cle,
    section: lue.section,
    numero: lue.numero,
    inscriteLe: lue.inscriteLe,
    initiales: lue.initiales,
    valeurs: { ...lue.valeurs },
    closeLe: lue.closeLe ?? '',
    closePar: lue.closePar ?? '',
    closeAvant: !!lue.closeLe,
  }));
}

/** Une inscription vierge dans cette rubrique, datée de ce jour. */
export function inscriptionVierge(section: string, jour: string): InscriptionSaisie {
  return { cle: '', section, numero: null, inscriteLe: jour, initiales: '', valeurs: {}, closeLe: '', closePar: '',
    closeAvant: false };
}

/** Les inscriptions telles que le serveur les attend : champs vides omis, clôture seulement si elle est datée. */
export function envoiDesInscriptions(inscriptions: readonly InscriptionSaisie[]): object[] {
  return inscriptions.map((inscription) => ({
    cle: inscription.cle || undefined,
    section: inscription.section,
    inscriteLe: inscription.inscriteLe,
    initiales: inscription.initiales.trim(),
    valeurs: Object.fromEntries(Object.entries(inscription.valeurs)
      .map(([champ, valeur]) => [champ, valeur.trim()] as const)
      .filter(([, valeur]) => valeur !== '')),
    closeLe: inscription.closeLe || undefined,
    closePar: inscription.closeLe ? inscription.closePar.trim() : undefined,
  }));
}

/**
 * Gabarits de plan (critère 4.2, ADR-0142) : l'administration — lire, aperçu, import, activation par type — et le
 * gabarit qu'un plan du type choisi suivra.
 */
@Injectable({ providedIn: 'root' })
export class ServiceGabaritsDePlan {
  private readonly http = inject(HttpClient);

  gabarits(): Promise<GabaritsDePlan> {
    return firstValueFrom(this.http.get<GabaritsDePlan>(urlApi('/api/plans-d-intervention/gabarits')));
  }

  /** Le fichier tel qu'il serait importé, vérifié par le serveur, sans rien enregistrer. */
  apercu(fichier: unknown): Promise<ApercuDuGabarit> {
    return firstValueFrom(this.http.post<ApercuDuGabarit>(urlApi('/api/plans-d-intervention/gabarits/apercu'),
      fichier));
  }

  importer(fichier: unknown): Promise<GabaritDePlan> {
    return firstValueFrom(this.http.post<GabaritDePlan>(urlApi('/api/plans-d-intervention/gabarits'), fichier));
  }

  /** Fait suivre une version à ce type; sans code, le type revient à sa forme libre. */
  activer(type: string, code: string | null, version: number | null): Promise<ActivationDeGabarit> {
    return firstValueFrom(this.http.put<ActivationDeGabarit>(
      urlApi(`/api/plans-d-intervention/gabarits/activations/${encodeURIComponent(type)}`),
      code ? { code, version } : {}));
  }

  /** Le gabarit que suivra un plan de ce type ouvert maintenant, ou `null`. */
  async applicable(type: string): Promise<GabaritDePlan | null> {
    const lu = await firstValueFrom(this.http.get<{ gabarit?: GabaritDePlan | null }>(
      urlApi(`/api/plans-d-intervention/types/${encodeURIComponent(type)}/gabarit`)));
    return lu.gabarit ?? null;
  }
}
