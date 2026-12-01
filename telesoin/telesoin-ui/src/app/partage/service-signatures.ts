import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { Traduction, livre } from '../noyau/libelles';
import { LIBELLES_SERVICE_SIGNATURES } from './libelles-service-signatures';

export type EtatDeSignature =
  | 'NON_SIGNE'
  | 'A_SIGNER'
  | 'EN_ATTENTE_DE_COSIGNATURE'
  | 'EN_ATTENTE_D_APPROBATION'
  | 'SIGNE'
  | 'REFUSE';
export type EtapeDeSignature = 'SIGNATURE' | 'COSIGNATURE' | 'APPROBATION';
export type ActionDeSignature = 'SIGNER' | 'COSIGNER' | 'APPROUVER';

export interface VueRole {
  readonly code: string;
  readonly libelle: string;
}

export interface VuePublication {
  readonly par: string;
  readonly le: string;
  readonly leLocal: string;
  readonly motif: string;
}

export type NatureDuGroupe = 'ROLE' | 'EQUIPE';
export type NatureDeLEtape = 'COSIGNATURE' | 'APPROBATION';

/** Le groupe à qui une étape du circuit est confiée (ADR-0173) : un rôle ou une équipe. */
export interface VueGroupe {
  readonly nature: NatureDuGroupe;
  readonly code: string;
  readonly libelle: string;
}

/** Une étape du circuit d'une règle, dans son ordre (ADR-0173). */
export interface VueEtape {
  readonly rang: number;
  readonly nature: NatureDeLEtape;
  readonly groupe: VueGroupe;
  readonly signaturesRequises: number;
}

export interface VueRegle {
  readonly version: number;
  readonly enVigueurLe: string | null;
  readonly signatureRequise: boolean;
  readonly cosignataire: VueRole | null;
  readonly approbateur: VueRole | null;
  readonly publication: VuePublication | null;
  /** La déclinaison (type de plan) de la règle; « * » pour tout le type, absente pour la règle figée d'un document. */
  readonly declinaison?: string | null;
  /** Le circuit de la règle (ADR-0173); absent d'un serveur antérieur à la matrice. */
  readonly etapes?: readonly VueEtape[];
}

export type EtatDeLEtape = 'FAITE' | 'OUVERTE' | 'A_VENIR' | 'INTERROMPUE';

/** Une étape du circuit d'un document : ce qu'elle attend, ce qu'elle a reçu, et son état. */
export interface VueEtapeDuCircuit extends VueEtape {
  readonly obtenues: number;
  readonly etat: EtatDeLEtape;
}

/** Le circuit de signatures d'un document (addenda 1 Q25, ADR-0173). */
export interface VueDuCircuit {
  readonly etapes: readonly VueEtapeDuCircuit[];
  /** Une version plus récente existe : le circuit de celle-ci est interrompu. */
  readonly remplace: boolean;
}

export interface VueActe {
  readonly etape: EtapeDeSignature;
  readonly issue: 'ACCORDEE' | 'REFUSEE';
  readonly identifiant: string;
  readonly nom: string;
  readonly qualite: VueRole;
  readonly profession: string | null;
  readonly le: string;
  readonly leLocal: string;
  readonly motif: string | null;
  /** Le rang de l'étape du circuit où l'acte a été fait : 0 pour la signature de l'auteur (ADR-0173). */
  readonly rang?: number;
}

/** L'état de signature d'un document clinique (critère 4.8, ADR-0041). */
export interface VueDuDocument {
  readonly type: string;
  readonly libelleDuType: string;
  readonly document: string;
  readonly titre: string;
  readonly auteur: string;
  readonly etat: EtatDeSignature;
  readonly empreinte: string | null;
  readonly integre: boolean | null;
  readonly regle: VueRegle | null;
  readonly actes: readonly VueActe[];
  readonly actions: readonly ActionDeSignature[];
  readonly fuseau: string;
  /** Ce que l'établissement exige de la signature personnelle (ADR-0126); absent si rien n'est exigé ni ouvert. */
  readonly signaturePersonnelle?: VueDeLaSignaturePersonnelle | null;
  /** Le circuit, étape par étape (ADR-0173); absent d'un serveur antérieur à la matrice. */
  readonly circuit?: VueDuCircuit | null;
}

/** La dernière signature personnelle de la personne sur ce document, et son état chez le fournisseur. */
export interface VueDeLaSignatureOuverte {
  readonly enveloppe: string;
  readonly etape: EtapeDeSignature;
  readonly etat: 'EN_COURS' | 'SIGNEE' | 'CONCLUE' | 'REFUSEE' | 'EXPIREE' | 'ANNULEE';
  readonly ouverteLe: string;
  readonly ouverteLeLocal: string;
}

/** La signature personnelle chez le fournisseur (VinaSign, ADR-0126). */
export interface VueDeLaSignaturePersonnelle {
  readonly exigee: boolean;
  readonly fournisseur: string | null;
  readonly niveau: string | null;
  /** L'origine de l'interface du fournisseur : la seule qu'on intègre, la seule qu'on écoute. */
  readonly origine: string | null;
  readonly derniere: VueDeLaSignatureOuverte | null;
}

/** La session ouverte chez le fournisseur : l'adresse à intégrer (éphémère, à usage unique). */
export interface VueDeLaSession {
  readonly enveloppe: string;
  readonly etape: EtapeDeSignature;
  readonly adresse: string;
  readonly origine: string;
  readonly expireLe: string;
}

/** La preuve d'un acte signé en personne chez le fournisseur (ADR-0126). */
export interface VueDeLaPreuvePersonnelle {
  readonly fournisseur: string;
  readonly enveloppe: string;
  readonly niveau: string;
  readonly methodes: readonly string[];
  readonly authentifieeA: string;
  readonly authentifieeALocal: string;
  readonly signeeLe: string;
  readonly signeeLeLocal: string;
}

/** Le sceau d'un acte accordé, vérifié contre l'empreinte du contenu relu (ADR-0093). */
export interface VueDuSceau {
  readonly etape: EtapeDeSignature;
  readonly nom: string;
  /** Absent pour un acte consigné avant les sceaux électroniques. */
  readonly fournisseur: string | null;
  readonly scelleLe: string | null;
  readonly scelleLeLocal: string | null;
  readonly horodate: boolean;
  readonly valide: boolean;
  readonly signataire: string | null;
  readonly horodatage: string | null;
  readonly horodatageLocal: string | null;
  readonly niveau: string | null;
  /** Absente pour un acte scellé directement (ADR-0093). */
  readonly personnelle?: VueDeLaPreuvePersonnelle | null;
}

/** La vérification de la signature d'un document (critère 4.8, ADR-0093). */
export interface VueDeLaVerification {
  readonly empreinteSignee: string;
  readonly empreinteRecalculee: string;
  readonly contenuIntegre: boolean;
  readonly sceaux: readonly VueDuSceau[];
  readonly fuseau: string;
}

export interface VueATraiter {
  readonly usager: string;
  readonly nomDeLUsager: string;
  readonly type: string;
  readonly libelleDuType: string;
  readonly document: string;
  readonly titre: string;
  readonly auteur: string;
  readonly signeLe: string;
  readonly signeLeLocal: string;
  readonly etape: 'COSIGNATURE' | 'APPROBATION';
  /** Le groupe (rôle ou équipe) de l'étape ouverte. */
  readonly role: VueRole;
  /** Le rang de l'étape ouverte dans le circuit (ADR-0173). */
  readonly rang?: number;
}

/** Une déclinaison d'un type de document (un type de plan) et les versions de sa règle propre (ADR-0173). */
export interface VueDeLaDeclinaison {
  readonly code: string;
  readonly libelle: string;
  readonly active: boolean;
  readonly enVigueur: VueRegle | null;
  readonly versions: readonly VueRegle[];
}

export interface VueDuType {
  readonly code: string;
  readonly libelle: string;
  readonly enVigueur: VueRegle | null;
  readonly versions: readonly VueRegle[];
  readonly declinaisons?: readonly VueDeLaDeclinaison[];
}

/** La matrice des signatures de l'établissement, et les rôles et équipes qu'une étape peut nommer. */
export interface VueDesRegles {
  readonly aujourdHui: string;
  readonly types: readonly VueDuType[];
  readonly roles: readonly VueRole[];
  readonly equipes?: readonly VueRole[];
}

/** Une étape du circuit à publier (ADR-0173). */
export interface NouvelleEtape {
  readonly nature: NatureDeLEtape;
  readonly groupe: NatureDuGroupe;
  readonly code: string;
  readonly signaturesRequises: number;
}

/**
 * Une version à publier. Avec `etapes`, le circuit (ADR-0173); sans, la forme d'avant la matrice
 * (`roleCosignataire`, `roleApprobateur`).
 */
export interface NouvelleRegle {
  readonly type: string;
  /** La déclinaison (type de plan) visée; absente ou « * » pour la règle générale du type. */
  readonly declinaison?: string | null;
  readonly enVigueurLe: string;
  readonly signatureRequise: boolean;
  readonly roleCosignataire?: string | null;
  readonly roleApprobateur?: string | null;
  readonly etapes?: readonly NouvelleEtape[];
  readonly motif: string;
}

/** Au plus autant d'étapes dans un circuit, et de signatures dans une étape (ADR-0173). */
export const AU_PLUS_D_ETAPES = 10;
export const AU_PLUS_DE_SIGNATURES = 10;

/** Les états, dits en clair et sans couleur. */
export const ETATS_EN_CLAIR = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_SIGNATURES> = livre(LIBELLES_SERVICE_SIGNATURES)): Readonly<Record<EtatDeSignature, string>> => ({
  get NON_SIGNE() { return traduire('ecran.service-signatures.non-signe'); },
  get A_SIGNER() { return traduire('ecran.service-signatures.a-signer'); },
  get EN_ATTENTE_DE_COSIGNATURE() { return traduire('ecran.service-signatures.signe-cosignature-attendue'); },
  get EN_ATTENTE_D_APPROBATION() { return traduire('ecran.service-signatures.signe-approbation-attendue'); },
  get SIGNE() { return traduire('ecran.service-signatures.signe'); },
  get REFUSE() { return traduire('ecran.service-signatures.refuse-a-corriger-par-ajout'); },
});

export const ETAPES_EN_CLAIR = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_SIGNATURES> = livre(LIBELLES_SERVICE_SIGNATURES)): Readonly<Record<EtapeDeSignature, string>> => ({
  get SIGNATURE() { return traduire('ecran.service-signatures.signature'); },
  get COSIGNATURE() { return traduire('ecran.service-signatures.cosignature'); },
  get APPROBATION() { return traduire('ecran.service-signatures.approbation'); },
});

/** Adresses de la signature des documents cliniques (ADR-0041). */
@Injectable({ providedIn: 'root' })
export class ServiceSignatures {
  private readonly http = inject(HttpClient);

  document(usager: string, type: string, document: string): Promise<VueDuDocument> {
    return firstValueFrom(this.http.get<VueDuDocument>(urlApi(adresse(usager, type, document))));
  }

  /** Signer, cosigner ou approuver : chaque acte exige de confirmer son identité (ADR-0025). */
  agir(usager: string, type: string, document: string, action: ActionDeSignature): Promise<VueDuDocument> {
    const suite = { SIGNER: 'signature', COSIGNER: 'cosignature', APPROUVER: 'approbation' }[action];
    return firstValueFrom(this.http.post<VueDuDocument>(urlApi(`${adresse(usager, type, document)}/${suite}`), {}));
  }

  refuser(usager: string, type: string, document: string, etape: 'COSIGNATURE' | 'APPROBATION',
          motif: string): Promise<VueDuDocument> {
    return firstValueFrom(
      this.http.post<VueDuDocument>(urlApi(`${adresse(usager, type, document)}/refus`), { etape, motif }),
    );
  }

  /** Recalcule l'empreinte et fait vérifier chaque sceau par son fournisseur (ADR-0093); simple lecture. */
  verifier(usager: string, type: string, document: string): Promise<VueDeLaVerification> {
    return firstValueFrom(this.http.get<VueDeLaVerification>(urlApi(`${adresse(usager, type, document)}/verification`)));
  }

  /**
   * Ouvre la signature personnelle chez le fournisseur (ADR-0126) : un acte de signature, qui exige de confirmer son
   * identité — c'est cette preuve que Télésoin atteste au fournisseur.
   */
  ouvrirSignaturePersonnelle(usager: string, type: string, document: string,
                             etape: EtapeDeSignature): Promise<VueDeLaSession> {
    return firstValueFrom(this.http.post<VueDeLaSession>(
      urlApi(`${adresse(usager, type, document)}/signature-personnelle`), { etape }));
  }

  /** Consigne l'acte signé chez le fournisseur : le serveur relit l'état chez lui. */
  conclureSignaturePersonnelle(usager: string, type: string, document: string,
                               enveloppe: string): Promise<VueDuDocument> {
    return firstValueFrom(this.http.post<VueDuDocument>(urlApi(
      `${adresse(usager, type, document)}/signature-personnelle/${encodeURIComponent(enveloppe)}/conclusion`), {}));
  }

  /** Abandonne une signature personnelle non signée (fenêtre fermée, refus, échec). */
  annulerSignaturePersonnelle(usager: string, type: string, document: string, enveloppe: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(urlApi(
      `${adresse(usager, type, document)}/signature-personnelle/${encodeURIComponent(enveloppe)}/annulation`), {}));
  }

  aTraiter(): Promise<VueATraiter[]> {
    return firstValueFrom(this.http.get<VueATraiter[]>(urlApi('/api/signatures/a-traiter')));
  }

  regles(): Promise<VueDesRegles> {
    return firstValueFrom(this.http.get<VueDesRegles>(urlApi('/api/signatures/regles')));
  }

  publier(regle: NouvelleRegle): Promise<VueDesRegles> {
    return firstValueFrom(this.http.post<VueDesRegles>(urlApi('/api/signatures/regles'), regle));
  }
}

function adresse(usager: string, type: string, document: string): string {
  return `/api/signatures/usagers/${encodeURIComponent(usager)}/documents/${encodeURIComponent(type)}/${encodeURIComponent(document)}`;
}

/** Une étape du circuit en clair : « 1. Cosignature — Supervision clinique ×2 ». */
export function etapeEnClair(etape: VueEtape, traduire: Traduction<keyof typeof LIBELLES_SERVICE_SIGNATURES> = livre(LIBELLES_SERVICE_SIGNATURES)): string {
  return traduire('ecran.service-signatures.etape-du-circuit', {
    rang: etape.rang, nature: ETAPES_EN_CLAIR(traduire)[etape.nature], groupe: etape.groupe.libelle,
    nombre: etape.signaturesRequises,
  });
}

/** Ce que la règle exige, en une phrase : la signature de l'auteur, puis son circuit, étape par étape. */
export function regleEnClair(regle: VueRegle | null, traduire: Traduction<keyof typeof LIBELLES_SERVICE_SIGNATURES> = livre(LIBELLES_SERVICE_SIGNATURES)): string {
  if (!regle) {
    return traduire('ecran.service-signatures.aucune-regle-la-signature-est-possible-rien');
  }
  const parties = [traduire(regle.signatureRequise ? 'ecran.service-signatures.signature-de-l-auteur-requise' : 'ecran.service-signatures.signature-facultative')];
  if (regle.etapes) {
    if (regle.etapes.length > 0) {
      parties.push(traduire('ecran.service-signatures.circuit', {
        etapes: regle.etapes.map((etape) => etapeEnClair(etape, traduire)).join('; '),
      }));
    }
  } else {
    // Serveur antérieur à la matrice (ADR-0173) : la cosignature et l'approbation seules.
    if (regle.cosignataire) {
      parties.push(traduire('ecran.service-signatures.cosignature-par-le-role', { cosignataire: regle.cosignataire.libelle }));
    }
    if (regle.approbateur) {
      parties.push(traduire('ecran.service-signatures.approbation-par-le-role', { approbateur: regle.approbateur.libelle }));
    }
  }
  return traduire('ecran.service-signatures.regle-version', { parties: parties.join(', puis '), version: regle.version });
}
