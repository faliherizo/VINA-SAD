import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export type Mecanisme =
  | 'PAR_L_INTERVENANT'
  | 'SAISIE_ADMINISTRATIVE'
  | 'PAR_LE_PARTENAIRE'
  | 'SIGNATURE_DE_L_USAGER'
  | 'GEOLOCALISATION'
  | 'APPEL_DE_CONFIRMATION';

/** Les mécanismes qui produisent une preuve (ADR-0103) : ils confirment, ils ne corrigent pas. */
export const MECANISMES_A_PREUVE: ReadonlySet<Mecanisme> = new Set<Mecanisme>([
  'SIGNATURE_DE_L_USAGER', 'GEOLOCALISATION', 'APPEL_DE_CONFIRMATION',
]);

export type ConstatDePosition =
  | 'DANS_LA_ZONE'
  | 'HORS_DE_LA_ZONE'
  | 'PERMISSION_REFUSEE'
  | 'POSITION_INDISPONIBLE'
  | 'PRECISION_INSUFFISANTE'
  | 'LIEU_NON_LOCALISE';

/** La signature de l'usager : qui, son tracé (absent s'il a tapé son nom), le récapitulatif signé, le sceau. */
export interface SignatureDeLUsager {
  readonly signataire: string;
  readonly qualite: 'USAGER' | 'REPRESENTANT';
  readonly trace: string | null;
  readonly recapitulatif: string;
  readonly empreinte: string;
  readonly fournisseur: string;
  readonly horodate: boolean;
  readonly scelleLe: string;
  readonly integre: boolean;
}

/** Le constat de position, sans coordonnées. */
export interface PositionALaConfirmation {
  readonly constat: ConstatDePosition;
  readonly distanceMetres: number | null;
  readonly toleranceMetres: number;
}

/** L'appel consigné; qui a appelé est l'auteur de la version. */
export interface AppelDeConfirmation {
  readonly appeleLe: string;
  readonly joint: boolean;
  readonly interlocuteur: string | null;
  readonly issue: string;
}

/** La preuve du mécanisme de la version (ADR-0103) : une seule partie est remplie. */
export interface Preuve {
  readonly signature: SignatureDeLUsager | null;
  readonly position: PositionALaConfirmation | null;
  readonly appel: AppelDeConfirmation | null;
}

/** La preuve envoyée avec la confirmation; seule la partie du mécanisme employé est lue. */
export interface CommandePreuve {
  readonly signature?: { readonly signataire: string; readonly qualite: string; readonly trace: string | null };
  readonly position?: {
    readonly latitude: number | null;
    readonly longitude: number | null;
    readonly precisionMetres: number | null;
    readonly indisponible: 'PERMISSION_REFUSEE' | 'POSITION_INDISPONIBLE' | null;
  };
  readonly appel?: {
    readonly appeleLe: string;
    readonly joint: boolean;
    readonly interlocuteur: string | null;
    readonly issue: string;
  };
}
export type Nature =
  | 'REALISE'
  | 'PARTIELLEMENT_REALISE'
  | 'NON_REALISE'
  | 'REFUSE'
  | 'ANNULE'
  | 'REPORTE'
  | 'REMPLACE';
export type Situation = 'EN_VIGUEUR' | 'REMPLACEE' | 'EN_ATTENTE' | 'REFUSEE';

export interface Valeur {
  readonly id: string;
  readonly libelle: string;
}

export interface StatutPropose extends Valeur {
  readonly nature: Nature | null;
}

export interface MotifPropose extends Valeur {
  readonly precisionExigee: boolean;
}

export interface ChoixDeSaisie {
  readonly statuts: readonly StatutPropose[];
  readonly motifs: readonly MotifPropose[];
  readonly taches: readonly Valeur[];
  readonly services: readonly Valeur[];
  readonly naturesAJustifier: readonly Nature[];
}

export interface Decision {
  readonly approuvee: boolean;
  readonly par: string;
  readonly le: string;
  readonly motif: string | null;
}

export interface Version {
  readonly numero: number;
  readonly situation: Situation;
  readonly statut: Valeur;
  readonly nature: Nature;
  readonly service: Valeur;
  readonly debut: string | null;
  readonly fin: string | null;
  readonly dureeMinutes: number | null;
  readonly lieu: string | null;
  readonly taches: readonly Valeur[];
  readonly motif: Valeur | null;
  readonly precision: string | null;
  readonly auteur: string;
  readonly le: string;
  readonly mecanisme: Mecanisme;
  readonly provenance: string | null;
  readonly motifDeCorrection: string | null;
  readonly decision: Decision | null;
  /** La preuve du mécanisme, s'il en produit une (ADR-0103). */
  readonly preuve?: Preuve | null;
}

export interface ServiceRendu {
  readonly identifiant: string;
  readonly occurrence: string;
  readonly versions: readonly Version[];
  readonly correctionEnAttente: number | null;
}

export interface Ecart {
  readonly nature: string;
  readonly libelle: string;
}

/** Une occurrence prévue, ce qui en a été confirmé, et ce que la personne peut y faire (ADR-0043). */
export interface OccurrenceARendre {
  readonly occurrence: string;
  readonly jour: string;
  readonly debut: string;
  readonly fin: string;
  readonly usager: string | null;
  readonly equipe: string;
  readonly service: Valeur;
  readonly lieu: string;
  readonly dureeMinutes: number;
  readonly annulee: boolean;
  readonly intervenants: readonly string[];
  readonly mecanismes: readonly Mecanisme[];
  readonly peutProposer: boolean;
  readonly peutApprouver: boolean;
  readonly serviceRendu: ServiceRendu | null;
  readonly ecarts: readonly Ecart[];
  readonly choix: ChoixDeSaisie;
}

export interface CorrectionAApprouver {
  readonly serviceRendu: string;
  readonly occurrence: string;
  readonly jour: string;
  readonly usager: string | null;
  readonly equipe: string;
  readonly enVigueur: Version;
  readonly proposee: Version;
  readonly peutDecider: boolean;
}

export interface LigneDEcart {
  readonly occurrence: string;
  readonly jour: string;
  readonly debut: string;
  readonly usager: string | null;
  readonly equipe: string;
  readonly service: Valeur;
  readonly intervenants: readonly string[];
  readonly statut: string | null;
  readonly ecarts: readonly Ecart[];
  /** Les lignes de factures de prestataires qui facturent cette occurrence (critère 7.4, ADR-0071). */
  readonly facturees?: readonly LigneFacturee[];
}

/** Une ligne d'une facture de prestataire, et ses écarts en clair (vide si elle concorde). */
export interface LigneFacturee {
  readonly facture: string;
  readonly prestataire: string;
  readonly rang: number;
  readonly ecarts: readonly string[];
}

/** Une ligne facturée pour un usager de la file, sans occurrence qu'elle facture. */
export interface LigneFactureeSansOccurrence extends LigneFacturee {
  readonly jour: string;
  readonly usager: string;
  readonly service: string;
}

export interface FileDesEcarts {
  readonly du: string;
  readonly au: string;
  readonly equipe: string | null;
  readonly equipes: readonly Valeur[];
  readonly occurrencesRapprochees: number;
  readonly lignes: readonly LigneDEcart[];
  readonly factureesSansOccurrence?: readonly LigneFactureeSansOccurrence[];
}

/** Ce qu'on affirme d'un service; heures locales de l'établissement (« 2026-11-24T09:00 »). */
export interface CommandeConstat {
  readonly mode: Mecanisme;
  readonly provenance: string | null;
  readonly statut: string;
  readonly service: string | null;
  readonly debut: string | null;
  readonly fin: string | null;
  readonly dureeMinutes: number | null;
  readonly lieu: string | null;
  readonly taches: readonly string[];
  readonly motif: string | null;
  readonly precision: string | null;
  /** La preuve du mécanisme employé (ADR-0103). */
  readonly preuve?: CommandePreuve | null;
}

export const LIBELLES_DES_MECANISMES: Readonly<Record<Mecanisme, string>> = {
  PAR_L_INTERVENANT: 'Confirmation par l’intervenant',
  SAISIE_ADMINISTRATIVE: 'Saisie administrative a posteriori',
  PAR_LE_PARTENAIRE: 'Confirmation par le partenaire',
  SIGNATURE_DE_L_USAGER: 'Signature de l’usager',
  GEOLOCALISATION: 'Confirmation géolocalisée sur place',
  APPEL_DE_CONFIRMATION: 'Appel de confirmation à l’usager',
};

export const LIBELLES_DES_CONSTATS_DE_POSITION: Readonly<Record<ConstatDePosition, string>> = {
  DANS_LA_ZONE: 'Dans la zone du lieu de la prestation',
  HORS_DE_LA_ZONE: 'Hors de la zone du lieu de la prestation',
  PERMISSION_REFUSEE: 'Position non partagée : permission refusée à l’appareil',
  POSITION_INDISPONIBLE: 'Position indisponible : l’appareil n’a pas pu la relever',
  PRECISION_INSUFFISANTE: 'Position trop imprécise pour trancher',
  LIEU_NON_LOCALISE: 'Lieu de la prestation non localisé : rien à quoi comparer',
};

export const LIBELLES_DES_SITUATIONS: Readonly<Record<Situation, string>> = {
  EN_VIGUEUR: 'En vigueur',
  REMPLACEE: 'Remplacée par une correction approuvée',
  EN_ATTENTE: 'Correction en attente d’approbation',
  REFUSEE: 'Correction refusée',
};

/**
 * Services rendus, corrections et rapprochement (critères 7.1 à 7.6 du Devis, ADR-0043). Les heures
 * circulent en heures locales de l'établissement : c'est le serveur qui les convertit à son fuseau.
 */
@Injectable({ providedIn: 'root' })
export class ServiceServicesRendus {
  private readonly http = inject(HttpClient);

  occurrence(occurrence: string): Promise<OccurrenceARendre> {
    return firstValueFrom(this.http.get<OccurrenceARendre>(urlOccurrence(occurrence)));
  }

  confirmer(occurrence: string, constat: CommandeConstat): Promise<OccurrenceARendre> {
    return firstValueFrom(this.http.post<OccurrenceARendre>(urlOccurrence(occurrence), constat));
  }

  proposer(service: string, constat: CommandeConstat, motif: string): Promise<OccurrenceARendre> {
    return firstValueFrom(this.http.post<OccurrenceARendre>(
      urlApi(`/api/services-rendus/${encodeURIComponent(service)}/corrections`), { constat, motif },
    ));
  }

  decider(service: string, numero: number, approuver: boolean, motif: string | null): Promise<OccurrenceARendre> {
    return firstValueFrom(this.http.post<OccurrenceARendre>(
      urlApi(`/api/services-rendus/${encodeURIComponent(service)}/corrections/${numero}/decision`),
      { approuver, motif },
    ));
  }

  corrections(): Promise<CorrectionAApprouver[]> {
    return firstValueFrom(this.http.get<CorrectionAApprouver[]>(urlApi('/api/services-rendus/corrections')));
  }

  ecarts(du?: string, au?: string, equipe?: string): Promise<FileDesEcarts> {
    let params = new HttpParams();
    params = du ? params.set('du', du) : params;
    params = au ? params.set('au', au) : params;
    params = equipe ? params.set('equipe', equipe) : params;
    return firstValueFrom(this.http.get<FileDesEcarts>(urlApi('/api/services-rendus/ecarts'), { params }));
  }
}

function urlOccurrence(occurrence: string): string {
  return urlApi(`/api/services-rendus/occurrences/${encodeURIComponent(occurrence)}`);
}

/** Vrai si la nature porte une réalisation : période, durée, lieu et tâches. */
export function aEteRendu(nature: Nature | null | undefined): boolean {
  return nature === 'REALISE' || nature === 'PARTIELLEMENT_REALISE';
}

/** Le refus du serveur en clair (« detail » d'un problem+json), ou un message de repli. */
export function refusEnClair(erreur: unknown): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail = erreur.error?.detail;
    if (typeof detail === 'string' && detail.trim()) {
      return detail;
    }
    if (erreur.status === 403) {
      return 'Vous n’avez pas la permission de faire ce geste.';
    }
    if (erreur.status === 404) {
      return 'Cette occurrence ou ce service rendu est introuvable.';
    }
  }
  return 'Le serveur a refusé la demande.';
}

/** « 2026-11-24T09:00:00 » → « 2026-11-24 09:00 »; rien → « — ». */
export function heureEnClair(local: string | null | undefined): string {
  return local ? local.slice(0, 16).replace('T', ' ') : '—';
}

/** Un texte vide n'est pas une valeur : il part comme « aucune ». */
export function texteOuRien(texte: string | null | undefined): string | null {
  return texte && texte.trim() ? texte.trim() : null;
}

/** La saisie du formulaire, telle que l'écran la tient. */
export interface SaisieDuConstat {
  mode: Mecanisme | '';
  provenance: string;
  statut: string;
  service: string;
  debut: string;
  fin: string;
  dureeMinutes: number | null;
  lieu: string;
  taches: string[];
  motif: string;
  precision: string;
}

/** Les mécanismes par lesquels on propose une correction : ceux sans preuve. */
export function mecanismesDeCorrection(mecanismes: readonly Mecanisme[]): Mecanisme[] {
  return mecanismes.filter((mecanisme) => !MECANISMES_A_PREUVE.has(mecanisme));
}

/** Une saisie vide, avec le service, la période et le lieu du planifié et le premier mécanisme offert. */
export function saisieInitiale(occurrence: OccurrenceARendre): SaisieDuConstat {
  return {
    mode: occurrence.mecanismes[0] ?? '', provenance: '', statut: '', service: occurrence.service.id,
    debut: occurrence.debut.slice(0, 16), fin: occurrence.fin.slice(0, 16), dureeMinutes: null,
    lieu: occurrence.lieu, taches: [], motif: '', precision: '',
  };
}

/**
 * La commande envoyée au serveur : un service qui n'a pas eu lieu ne porte ni période, ni durée, ni lieu,
 * ni tâche — le serveur les refuserait.
 */
export function commandeDepuis(saisie: SaisieDuConstat, nature: Nature | null): CommandeConstat {
  const rendu = aEteRendu(nature);
  const duree = saisie.dureeMinutes === null || `${saisie.dureeMinutes}` === '' ? null : Number(saisie.dureeMinutes);
  return {
    mode: saisie.mode as Mecanisme,
    provenance: saisie.mode === 'SAISIE_ADMINISTRATIVE' ? texteOuRien(saisie.provenance) : null,
    statut: saisie.statut,
    service: saisie.service || null,
    debut: rendu ? saisie.debut || null : null,
    fin: rendu ? saisie.fin || null : null,
    dureeMinutes: rendu ? duree : null,
    lieu: rendu ? texteOuRien(saisie.lieu) : null,
    taches: rendu ? [...saisie.taches] : [],
    motif: saisie.motif || null,
    precision: saisie.motif ? texteOuRien(saisie.precision) : null,
  };
}
