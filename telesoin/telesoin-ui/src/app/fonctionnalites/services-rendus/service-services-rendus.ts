import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_SERVICES_RENDUS } from './libelles-service-services-rendus';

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
  /** L'enveloppe du fournisseur, si la personne a signé sur place dans sa session (ADR-0209). */
  readonly enveloppe?: string | null;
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
  readonly signature?: {
    readonly signataire: string;
    readonly qualite: string;
    readonly trace: string | null;
    /** L'enveloppe signée sur place dans la session du fournisseur (ADR-0209); sans tracé. */
    readonly enveloppe?: string | null;
  };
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
  /** Addenda 3, Q19 (US-623) : les modes de réalisation actifs; absents d'un serveur antérieur. */
  readonly modesDeRealisation?: readonly Valeur[];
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
  /** Addenda 3, Q19 (US-623) : le mode de réalisation; nul s'il n'est pas précisé. */
  readonly modeDeRealisation?: Valeur | null;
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
  /** La signature sur place qu'offre l'établissement (ADR-0209), si la personne peut faire signer l'usager. */
  readonly signatureSurPlace?: OffreDeSignatureSurPlace | null;
}

/** Le fournisseur de signature retenu pour signer sur place, et l'origine de son interface intégrée (ADR-0209). */
export interface OffreDeSignatureSurPlace {
  readonly fournisseur: string;
  readonly origine: string;
}

/** La session du fournisseur à intégrer : l'enveloppe, l'adresse éphémère, l'origine et l'échéance (ADR-0209). */
export interface SessionSurPlace {
  readonly enveloppe: string;
  readonly adresse: string;
  readonly origine: string;
  readonly expireLe: string;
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
  /** Addenda 3, Q19 (US-623) : le mode de réalisation d'un service rendu; nul, il reste non précisé. */
  readonly modeDeRealisation?: string | null;
}

export const LIBELLES_DES_MECANISMES = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_SERVICES_RENDUS> = livre(LIBELLES_SERVICE_SERVICES_RENDUS)): Readonly<Record<Mecanisme, string>> => ({
  get PAR_L_INTERVENANT() { return traduire('ecran.service-services-rendus.confirmation-par-l-intervenant'); },
  get SAISIE_ADMINISTRATIVE() { return traduire('ecran.service-services-rendus.saisie-administrative-a-posteriori'); },
  get PAR_LE_PARTENAIRE() { return traduire('ecran.service-services-rendus.confirmation-par-le-partenaire'); },
  get SIGNATURE_DE_L_USAGER() { return traduire('ecran.service-services-rendus.signature-de-l-usager'); },
  get GEOLOCALISATION() { return traduire('ecran.service-services-rendus.confirmation-geolocalisee-sur-place'); },
  get APPEL_DE_CONFIRMATION() { return traduire('ecran.service-services-rendus.appel-de-confirmation-a-l-usager'); },
});

export const LIBELLES_DES_CONSTATS_DE_POSITION = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_SERVICES_RENDUS> = livre(LIBELLES_SERVICE_SERVICES_RENDUS)): Readonly<Record<ConstatDePosition, string>> => ({
  get DANS_LA_ZONE() { return traduire('ecran.service-services-rendus.dans-la-zone-du-lieu-de-la-prestation'); },
  get HORS_DE_LA_ZONE() { return traduire('ecran.service-services-rendus.hors-de-la-zone-du-lieu-de-la-prestation'); },
  get PERMISSION_REFUSEE() { return traduire('ecran.service-services-rendus.position-non-partagee-permission-refusee'); },
  get POSITION_INDISPONIBLE() { return traduire('ecran.service-services-rendus.position-indisponible-l-appareil-n-a-pas-pu'); },
  get PRECISION_INSUFFISANTE() { return traduire('ecran.service-services-rendus.position-trop-imprecise-pour-trancher'); },
  get LIEU_NON_LOCALISE() { return traduire('ecran.service-services-rendus.lieu-de-la-prestation-non-localise-rien-a-quoi'); },
});

export const LIBELLES_DES_SITUATIONS = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_SERVICES_RENDUS> = livre(LIBELLES_SERVICE_SERVICES_RENDUS)): Readonly<Record<Situation, string>> => ({
  get EN_VIGUEUR() { return traduire('ecran.service-services-rendus.en-vigueur'); },
  get REMPLACEE() { return traduire('ecran.service-services-rendus.remplacee-par-une-correction-approuvee'); },
  get EN_ATTENTE() { return traduire('ecran.service-services-rendus.correction-en-attente-d-approbation'); },
  get REFUSEE() { return traduire('ecran.service-services-rendus.correction-refusee'); },
});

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

  /**
   * Ouvre la session du fournisseur où l'usager, ou son représentant, signe sur place la confirmation telle qu'elle
   * sera envoyée (ADR-0209) : seule l'empreinte de son récapitulatif part chez le fournisseur.
   */
  ouvrirSignatureSurPlace(occurrence: string, constat: CommandeConstat): Promise<SessionSurPlace> {
    return firstValueFrom(this.http.post<SessionSurPlace>(`${urlOccurrence(occurrence)}/signature-sur-place`, constat));
  }

  /** Abandonne l'enveloppe que la personne n'a pas signée; la confirmation doit être la même. */
  annulerSignatureSurPlace(occurrence: string, enveloppe: string, constat: CommandeConstat): Promise<void> {
    return firstValueFrom(this.http.post<void>(
      `${urlOccurrence(occurrence)}/signature-sur-place/${encodeURIComponent(enveloppe)}/annulation`, constat));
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
export function refusEnClair(erreur: unknown, traduire: Traduction<keyof typeof LIBELLES_SERVICE_SERVICES_RENDUS> = livre(LIBELLES_SERVICE_SERVICES_RENDUS)): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail = erreur.error?.detail;
    if (typeof detail === 'string' && detail.trim()) {
      return detail;
    }
    if (erreur.status === 403) {
      return traduire('ecran.service-services-rendus.vous-n-avez-pas-la-permission-de-faire');
    }
    if (erreur.status === 404) {
      return traduire('ecran.service-services-rendus.cette-occurrence-ou-ce-service-rendu');
    }
  }
  return traduire('ecran.service-services-rendus.le-serveur-a-refuse-la-demande');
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
  /** Addenda 3, Q19 (US-623) : identifiant du mode de réalisation; vide, il reste non précisé. */
  modeDeRealisation: string;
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
    lieu: occurrence.lieu, taches: [], motif: '', precision: '', modeDeRealisation: '',
  };
}

/**
 * La commande envoyée au serveur : un service qui n'a pas eu lieu ne porte ni période, ni durée, ni lieu,
 * ni tâche, ni mode de réalisation — le serveur les refuserait.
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
    modeDeRealisation: rendu ? saisie.modeDeRealisation || null : null,
  };
}
