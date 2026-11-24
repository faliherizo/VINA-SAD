import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';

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

export interface VueRegle {
  readonly version: number;
  readonly enVigueurLe: string | null;
  readonly signatureRequise: boolean;
  readonly cosignataire: VueRole | null;
  readonly approbateur: VueRole | null;
  readonly publication: VuePublication | null;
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
  readonly role: VueRole;
}

export interface VueDuType {
  readonly code: string;
  readonly libelle: string;
  readonly enVigueur: VueRegle | null;
  readonly versions: readonly VueRegle[];
}

export interface VueDesRegles {
  readonly aujourdHui: string;
  readonly types: readonly VueDuType[];
  readonly roles: readonly VueRole[];
}

export interface NouvelleRegle {
  readonly type: string;
  readonly enVigueurLe: string;
  readonly signatureRequise: boolean;
  readonly roleCosignataire: string | null;
  readonly roleApprobateur: string | null;
  readonly motif: string;
}

/** Les états, dits en clair et sans couleur. */
export const ETATS_EN_CLAIR: Readonly<Record<EtatDeSignature, string>> = {
  NON_SIGNE: 'Non signé',
  A_SIGNER: 'À signer',
  EN_ATTENTE_DE_COSIGNATURE: 'Signé — cosignature attendue',
  EN_ATTENTE_D_APPROBATION: 'Signé — approbation attendue',
  SIGNE: 'Signé',
  REFUSE: 'Refusé — à corriger par ajout',
};

export const ETAPES_EN_CLAIR: Readonly<Record<EtapeDeSignature, string>> = {
  SIGNATURE: 'Signature',
  COSIGNATURE: 'Cosignature',
  APPROBATION: 'Approbation',
};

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

/** Ce que la règle exige, en une phrase. */
export function regleEnClair(regle: VueRegle | null): string {
  if (!regle) {
    return 'Aucune règle : la signature est possible, rien d’autre n’est attendu.';
  }
  const parties = [regle.signatureRequise ? 'Signature de l’auteur requise' : 'Signature facultative'];
  if (regle.cosignataire) {
    parties.push(`cosignature par le rôle « ${regle.cosignataire.libelle} »`);
  }
  if (regle.approbateur) {
    parties.push(`approbation par le rôle « ${regle.approbateur.libelle} »`);
  }
  return `${parties.join(', puis ')} (règle version ${regle.version}).`;
}
