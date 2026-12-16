import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export type NatureDInvitation = 'USAGER' | 'PROCHE';

/** Comment une part de l'invitation parvient à la personne invitée (US-644, ADR-0244). */
export type CanalDeRemise = 'COURRIEL' | 'TEXTO' | 'LETTRE' | 'EN_PERSONNE';

/** La langue des messages qui partent à distance. */
export type LangueDeRemise = 'fr-CA' | 'en-CA';

/**
 * La remise choisie par le personnel (US-644) : le canal du lien, celui du code, la langue des messages. Aucune
 * adresse ni aucun numéro : la remise à distance part aux coordonnées de la fiche.
 */
export interface DemandeDeRemise {
  readonly canalDuLien: CanalDeRemise;
  readonly canalDuCode: CanalDeRemise;
  readonly langue: LangueDeRemise;
}
export type EtatDInvitation = 'ACTIVE' | 'ECHUE' | 'REVOQUEE' | 'CONSOMMEE';

/** Une invitation au portail, sans aucun de ses secrets (VueInvitation, US-642, ADR-0244). */
export interface InvitationAuPortail {
  readonly identifiant: string;
  readonly nature: NatureDInvitation;
  readonly etat: EtatDInvitation;
  readonly emiseA: string;
  readonly echeance: string;
  readonly emisePar: string;
  readonly revoqueeA: string | null;
  readonly nomDuProche: string | null;
}

/** Ce qu'un proche lié peut faire au dossier : la portée du consentement de l'usager (ADR-0028). */
export interface PorteeDuProche {
  consultation: boolean;
  saisie: boolean;
  notifications: boolean;
}

/** Un proche aidant dont le compte est lié au dossier par un consentement actif de l'usager. */
export interface ProcheLie extends Readonly<PorteeDuProche> {
  readonly consentement: string;
  readonly identifiant: string;
  readonly nom: string;
  readonly accordeA: string;
}

/** Pourquoi le compte de l'usager est suspendu (US-645, US-646, US-647, ADR-0244). */
export type MotifDeSuspension = 'FIN_DU_SUIVI' | 'DECES' | 'FUSION_DE_DOSSIERS' | 'INAPTITUDE';

/** Le compte du portail de l'usager, vu du personnel (US-645) : jamais de secret, seulement son état. */
export interface CompteDuPortail {
  readonly identifiant: string;
  readonly actif: boolean;
  readonly secondFacteurConfigure: boolean;
  readonly questionsDefinies: boolean;
  readonly suspension: { readonly motif: MotifDeSuspension; readonly depuis: string } | null;
}

/** Comment l'identité de l'usager a été vérifiée avant de réinitialiser son second facteur (US-645). */
export type VerificationDIdentite = 'EN_PERSONNE' | 'QUESTIONS_VERIFIEES';

/** La réinitialisation demandée : la vérification faite, l'attestation de la pièce ou les réponses données. */
export interface DemandeDeReinitialisation {
  readonly verification: VerificationDIdentite;
  readonly pieceVerifiee: boolean;
  readonly reponses: readonly string[] | null;
}

/** L'accès au portail autour d'une fiche : l'invitation de l'usager, celles des proches, les proches liés. */
export interface VuePortail {
  /** Le compte ouvert de l'usager (US-645), nul s'il n'en a pas. */
  readonly compte?: CompteDuPortail | null;
  readonly invitationDeLUsager: InvitationAuPortail | null;
  readonly invitationsDeProches: readonly InvitationAuPortail[];
  readonly prochesLies: readonly ProcheLie[];
}

/**
 * L'invitation remise : le code de remise et le lien d'activation n'existent qu'ici, une seule fois. Le serveur n'en
 * garde que l'empreinte; l'écran ne les range nulle part ailleurs qu'en mémoire du composant (ADR-0244). Une part
 * partie à distance (US-644) n'est pas rendue : nulle.
 */
export interface InvitationRemise {
  readonly invitation: InvitationAuPortail;
  /** Absent de la réponse, ou nul, quand le code ou le lien est parti à distance : l'API tait les champs vides. */
  readonly codeDeRemise?: string | null;
  readonly lienDActivation?: string | null;
  readonly remise: { readonly lien: CanalDeRemise; readonly code: CanalDeRemise };
}

/**
 * Le portail de l'usager vu du personnel (US-642, ADR-0244) : inviter l'usager ou un nouveau proche, révoquer une
 * invitation, lier ou délier le compte d'un proche déjà ouvert. Aucun état n'est gardé ici : surtout pas un code.
 */
@Injectable({ providedIn: 'root' })
export class ServicePortailDeLUsager {
  private readonly http = inject(HttpClient);

  lire(usager: string): Promise<VuePortail> {
    return firstValueFrom(this.http.get<VuePortail>(
      urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/portail`)));
  }

  inviterLUsager(usager: string, remise: DemandeDeRemise): Promise<InvitationRemise> {
    return this.inviter(usager, { nature: 'USAGER', ...remise });
  }

  inviterUnProche(usager: string, nomDuProche: string, portee: PorteeDuProche,
    remise: DemandeDeRemise): Promise<InvitationRemise> {
    return this.inviter(usager, { nature: 'PROCHE', nomDuProche: nomDuProche.trim(), ...portee, ...remise });
  }

  /** Réémet l'invitation de l'usager (US-645) : la précédente est révoquée, une nouvelle part. */
  reemettre(usager: string, remise: DemandeDeRemise): Promise<InvitationRemise> {
    return firstValueFrom(this.http.post<InvitationRemise>(
      urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/portail/invitations/reemission`), remise));
  }

  /** Les énoncés des questions de récupération du compte, à poser à l'usager (US-645). */
  async questions(usager: string): Promise<readonly string[]> {
    const lues = await firstValueFrom(this.http.get<{ enonces: string[] }>(
      urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/portail/compte/questions`)));
    return lues.enonces;
  }

  /** Réinitialise le second facteur du compte de l'usager, après vérification de son identité (US-645). */
  reinitialiserLeSecondFacteur(usager: string, demande: DemandeDeReinitialisation): Promise<void> {
    return firstValueFrom(this.http.post<void>(urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}`
      + '/portail/compte/second-facteur/reinitialisation'), demande));
  }

  revoquer(usager: string, invitation: string): Promise<void> {
    return firstValueFrom(this.http.post<void>(urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}`
      + `/portail/invitations/${encodeURIComponent(invitation)}/revocation`), null));
  }

  lier(usager: string, identifiant: string, portee: PorteeDuProche): Promise<{ consentement: string }> {
    return firstValueFrom(this.http.post<{ consentement: string }>(
      urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/portail/proches`),
      { identifiant: identifiant.trim(), ...portee }));
  }

  delier(usager: string, consentement: string): Promise<void> {
    return firstValueFrom(this.http.delete<void>(urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}`
      + `/portail/proches/${encodeURIComponent(consentement)}`)));
  }

  private inviter(usager: string, corps: object): Promise<InvitationRemise> {
    return firstValueFrom(this.http.post<InvitationRemise>(
      urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/portail/invitations`), corps));
  }
}
