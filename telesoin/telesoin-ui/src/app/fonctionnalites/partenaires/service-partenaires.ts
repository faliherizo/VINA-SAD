import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

/** Une valeur nommée : référentiel, territoire, équipe ou partenaire. */
export interface Choix {
  readonly identifiant: string;
  readonly libelle: string;
}

export interface Responsable {
  readonly nom: string;
  readonly fonction: string | null;
  readonly telephone: string | null;
  readonly courriel: string | null;
}

export interface Fiche {
  readonly nom: string;
  readonly type: Choix;
  readonly adresse: string | null;
  readonly telephone: string | null;
  readonly courriel: string | null;
  readonly territoires: readonly Choix[];
  readonly services: readonly Choix[];
  readonly capacite: number | null;
  readonly responsables: readonly Responsable[];
  readonly statut: 'ACTIF' | 'SUSPENDU';
  readonly libelleStatut: string;
  readonly motif: string | null;
}

export interface Partenaire {
  readonly identifiant: string;
  readonly fiche: Fiche;
  readonly recoitDesOrientations: boolean;
  readonly servicesCouverts: readonly Choix[];
  readonly mandatsEnCours: number;
  readonly capaciteAtteinte: boolean;
}

export interface Version {
  readonly numero: number;
  readonly auteur: string;
  readonly inscriteLe: string;
  readonly fiche: Fiche;
}

export interface Entente {
  readonly identifiant: string;
  readonly reference: string;
  readonly services: readonly Choix[];
  readonly debut: string;
  readonly fin: string | null;
  readonly enVigueur: boolean;
  readonly inscritePar: string;
  readonly inscriteLe: string;
}

export interface CompteRattache {
  readonly identifiant: string;
  readonly compte: string;
  readonly rattachePar: string;
  readonly rattacheLe: string;
  readonly actif: boolean;
  readonly retirePar: string | null;
  readonly retireLe: string | null;
  readonly motifDuRetrait: string | null;
}

export interface DetailDuPartenaire {
  readonly partenaire: Partenaire;
  readonly versions: readonly Version[];
  readonly ententes: readonly Entente[];
  readonly comptes: readonly CompteRattache[];
}

export interface Message {
  readonly auteur: string;
  readonly cote: 'ETABLISSEMENT' | 'PARTENAIRE';
  readonly ecritLe: string;
  readonly texte: string;
}

export interface Signalement {
  readonly identifiant: string;
  readonly nature: Choix;
  readonly description: string;
  readonly signalePar: string;
  readonly signaleLe: string;
  readonly prisEnChargePar: string | null;
  readonly prisEnChargeLe: string | null;
  readonly suite: string | null;
}

export interface Mandat {
  readonly identifiant: string;
  readonly partenaire: Choix;
  readonly nomUsager: string;
  readonly demande: string;
  readonly objet: string | null;
  readonly service: Choix;
  readonly equipe: Choix;
  readonly acceptePar: string;
  readonly confieLe: string;
  readonly echeance: string | null;
  readonly enCours: boolean;
  readonly terminePar: string | null;
  readonly termineLe: string | null;
  readonly motifDeFin: string | null;
  readonly partageAdmis: boolean;
  readonly messages: readonly Message[];
  readonly signalements: readonly Signalement[];
}

export interface Commentaire {
  readonly auteur: string;
  readonly ecritLe: string;
  readonly texte: string;
}

export interface OrientationRecue {
  readonly identifiant: string;
  readonly nomUsager: string;
  readonly service: Choix | null;
  readonly objet: string | null;
  readonly motif: string | null;
  readonly proposeeLe: string;
  readonly echeance: string | null;
  readonly statut: 'PROPOSEE' | 'ACCEPTEE' | 'REFUSEE' | 'RETIREE';
  readonly libelleStatut: string;
  readonly motifDeReponse: string | null;
  readonly partageAdmis: boolean;
  readonly commentaires: readonly Commentaire[];
}

export interface Avis {
  readonly nature: string;
  readonly libelle: string;
  readonly actionRequise: boolean;
  readonly le: string;
  readonly reference: string;
}

export interface Portail {
  readonly partenaire: Choix;
  /** Les fonctions du portail que les règles du type ouvrent (critère 8.3, ADR-0141). */
  readonly fonctions: readonly string[];
  readonly avis: readonly Avis[];
  readonly orientations: readonly OrientationRecue[];
  readonly mandats: readonly Mandat[];
  readonly naturesDeSignalement: readonly Choix[];
}

/** Une visite d'un mandat, à confirmer ou déjà confirmée (critère 8.5). */
export interface VisiteDuMandat {
  readonly occurrence: string;
  readonly jour: string;
  readonly debut: string;
  readonly usager: string | null;
  readonly service: { readonly id: string; readonly libelle: string };
  readonly confirmee: boolean;
}

export interface ValeurProposee {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
  readonly active: boolean;
}

export interface TerritoireConnu {
  readonly code: string;
  readonly libelle: string;
  readonly actif: boolean;
}

/** La fiche saisie à l'écran, telle que le serveur l'attend. */
export interface CommandeFiche {
  readonly nom: string;
  readonly type: string;
  readonly adresse: string | null;
  readonly telephone: string | null;
  readonly courriel: string | null;
  readonly territoires: readonly string[];
  readonly services: readonly string[];
  readonly capacite: number | null;
  readonly responsables: readonly Responsable[];
  readonly statut: 'ACTIF' | 'SUSPENDU';
  readonly motif: string | null;
}

export interface CommandeEntente {
  readonly reference: string;
  readonly services: readonly string[];
  readonly debut: string;
  readonly fin: string | null;
}

/** La fiche d'un partenaire relue en commande : modifier, c'est repartir de ce qui est. */
export function commandeDepuisFiche(fiche: Fiche): CommandeFiche {
  return {
    nom: fiche.nom, type: fiche.type.identifiant, adresse: fiche.adresse, telephone: fiche.telephone,
    courriel: fiche.courriel, territoires: fiche.territoires.map((t) => t.identifiant),
    services: fiche.services.map((s) => s.identifiant), capacite: fiche.capacite,
    responsables: fiche.responsables.map((r) => ({ ...r })), statut: fiche.statut, motif: fiche.motif,
  };
}

/** « 2027-03-10T15:00:00Z » → « 2027-03-10 15:00 »; rien → « — ». */
export function dateEnClair(instant: string | null | undefined): string {
  return instant ? instant.slice(0, 16).replace('T', ' ') : '—';
}

/**
 * Partenaires, portail et mandats (critères 2.4 et 8.1 à 8.6 du Devis, ADR-0047) : chaque geste part à son
 * adresse; les droits, le partenaire de la personne et le consentement se décident au serveur.
 */
@Injectable({ providedIn: 'root' })
export class ServicePartenaires {
  private readonly http = inject(HttpClient);

  partenaires(): Promise<Partenaire[]> {
    return firstValueFrom(this.http.get<Partenaire[]>(urlApi('/api/partenaires')));
  }

  partenaire(identifiant: string): Promise<DetailDuPartenaire> {
    return firstValueFrom(this.http.get<DetailDuPartenaire>(urlPartenaire(identifiant)));
  }

  inscrire(fiche: CommandeFiche): Promise<DetailDuPartenaire> {
    return firstValueFrom(this.http.post<DetailDuPartenaire>(urlApi('/api/partenaires'), fiche));
  }

  modifier(identifiant: string, fiche: CommandeFiche): Promise<DetailDuPartenaire> {
    return firstValueFrom(this.http.post<DetailDuPartenaire>(`${urlPartenaire(identifiant)}/versions`, fiche));
  }

  inscrireUneEntente(identifiant: string, entente: CommandeEntente): Promise<DetailDuPartenaire> {
    return firstValueFrom(this.http.post<DetailDuPartenaire>(`${urlPartenaire(identifiant)}/ententes`, entente));
  }

  rattacher(identifiant: string, compte: string): Promise<DetailDuPartenaire> {
    return firstValueFrom(this.http.post<DetailDuPartenaire>(`${urlPartenaire(identifiant)}/comptes`, { compte }));
  }

  retirer(identifiant: string, rattachement: string, motif: string): Promise<DetailDuPartenaire> {
    return firstValueFrom(this.http.post<DetailDuPartenaire>(
      `${urlPartenaire(identifiant)}/comptes/${encodeURIComponent(rattachement)}/retrait`, { motif },
    ));
  }

  mandats(): Promise<Mandat[]> {
    return firstValueFrom(this.http.get<Mandat[]>(urlApi('/api/mandats-partenaires')));
  }

  ecrireAuPartenaire(mandat: string, texte: string): Promise<Mandat> {
    return firstValueFrom(this.http.post<Mandat>(`${urlMandat(mandat)}/messages`, { texte }));
  }

  terminer(mandat: string, motif: string): Promise<Mandat> {
    return firstValueFrom(this.http.post<Mandat>(`${urlMandat(mandat)}/fin`, { motif }));
  }

  prendreEnCharge(signalement: string, suite: string): Promise<Mandat> {
    return firstValueFrom(this.http.post<Mandat>(
      urlApi(`/api/mandats-partenaires/signalements/${encodeURIComponent(signalement)}/prise-en-charge`), { suite },
    ));
  }

  portail(): Promise<Portail> {
    return firstValueFrom(this.http.get<Portail>(urlApi('/api/portail-partenaire')));
  }

  repondre(orientation: string, statut: 'ACCEPTEE' | 'REFUSEE', motif: string | null): Promise<Portail> {
    return firstValueFrom(this.http.post<Portail>(`${urlOrientation(orientation)}/reponse`, { statut, motif }));
  }

  commenter(orientation: string, texte: string): Promise<Portail> {
    return firstValueFrom(this.http.post<Portail>(`${urlOrientation(orientation)}/commentaires`, { texte }));
  }

  ecrireALEtablissement(mandat: string, texte: string): Promise<Portail> {
    return firstValueFrom(this.http.post<Portail>(
      urlApi(`/api/portail-partenaire/mandats/${encodeURIComponent(mandat)}/messages`), { texte },
    ));
  }

  signaler(mandat: string, nature: string, description: string): Promise<Portail> {
    return firstValueFrom(this.http.post<Portail>(
      urlApi(`/api/portail-partenaire/mandats/${encodeURIComponent(mandat)}/signalements`), { nature, description },
    ));
  }

  /** Les valeurs actives d'un référentiel : types de partenaires, services offerts. */
  options(type: string): Promise<ValeurProposee[]> {
    return firstValueFrom(this.http.get<ValeurProposee[]>(urlApi(`/api/referentiels/${encodeURIComponent(type)}`)));
  }

  /** Les territoires de l'établissement, pour la desserte. */
  territoires(): Promise<TerritoireConnu[]> {
    return firstValueFrom(this.http.get<TerritoireConnu[]>(urlApi('/api/organisation/territoires')));
  }

  visitesAConfirmer(): Promise<VisiteDuMandat[]> {
    return firstValueFrom(this.http.get<VisiteDuMandat[]>(urlApi('/api/services-rendus/partenaire/occurrences')));
  }
}

function urlPartenaire(identifiant: string): string {
  return urlApi(`/api/partenaires/${encodeURIComponent(identifiant)}`);
}

function urlMandat(mandat: string): string {
  return urlApi(`/api/mandats-partenaires/${encodeURIComponent(mandat)}`);
}

function urlOrientation(orientation: string): string {
  return urlApi(`/api/portail-partenaire/orientations/${encodeURIComponent(orientation)}`);
}
