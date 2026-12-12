import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export type NatureDInvitation = 'USAGER' | 'PROCHE';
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

/** L'accès au portail autour d'une fiche : l'invitation de l'usager, celles des proches, les proches liés. */
export interface VuePortail {
  readonly invitationDeLUsager: InvitationAuPortail | null;
  readonly invitationsDeProches: readonly InvitationAuPortail[];
  readonly prochesLies: readonly ProcheLie[];
}

/**
 * L'invitation remise : le code de remise et le lien d'activation n'existent qu'ici, une seule fois. Le serveur n'en
 * garde que l'empreinte; l'écran ne les range nulle part ailleurs qu'en mémoire du composant (ADR-0244).
 */
export interface InvitationRemise {
  readonly invitation: InvitationAuPortail;
  readonly codeDeRemise: string;
  readonly lienDActivation: string;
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

  inviterLUsager(usager: string): Promise<InvitationRemise> {
    return this.inviter(usager, { nature: 'USAGER' });
  }

  inviterUnProche(usager: string, nomDuProche: string, portee: PorteeDuProche): Promise<InvitationRemise> {
    return this.inviter(usager, { nature: 'PROCHE', nomDuProche: nomDuProche.trim(), ...portee });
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
