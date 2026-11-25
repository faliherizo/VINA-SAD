import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Page } from '../../partage/modeles-pagination';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_CHARGES } from './libelles-service-charges';

export interface Valeur {
  readonly id: string;
  readonly libelle: string;
}

/** Planifié et réalisé en minutes; taux en pour cent, -1 s'il n'y avait rien de planifié. */
export interface Heures {
  readonly minutesPlanifiees: number;
  readonly minutesRealisees: number;
  readonly ecartMinutes: number;
  readonly tauxDeRealisation: number;
  readonly activites: number;
  readonly directesPlanifiees: number;
  readonly directesRealisees: number;
}

export interface LigneDeTravail {
  readonly intervenant: string;
  readonly membre: boolean;
  readonly heures: Heures;
}

export interface ModeDeTravail {
  readonly mode: Valeur;
  readonly heures: Heures;
}

/** La charge de travail d'une équipe (critère 5.9, ADR-0045). */
export interface ChargeDeTravail {
  readonly du: string;
  readonly au: string;
  readonly equipe: string | null;
  readonly territoire: string | null;
  readonly mode: string | null;
  readonly equipes: readonly Valeur[];
  readonly territoires: readonly Valeur[];
  readonly modes: readonly Valeur[];
  readonly deLEquipe: Heures;
  readonly nonAssignees: Heures;
  readonly intervenants: readonly LigneDeTravail[];
  readonly parMode: readonly ModeDeTravail[];
}

export interface ChargeDIntervenant {
  readonly intervenant: string;
  readonly unite: string | null;
  readonly usagers: number;
  readonly usagersRetenus: number;
  readonly cible: number;
  readonly provenance: string;
  readonly depassement: number;
  readonly placesLibres: number;
  readonly pourcentage: number;
}

export interface ChargeDeProgramme {
  readonly programme: Valeur;
  readonly rattaches: number;
  readonly attribues: number;
  readonly sansIntervenant: number;
}

export interface ChargeDeTerritoire {
  readonly code: string;
  readonly libelle: string;
  readonly rattaches: number;
  readonly attribues: number;
  readonly sansIntervenant: number;
  readonly capacite: number;
  readonly capacitePartielle: boolean;
  readonly depassement: number;
  readonly programmes: readonly ChargeDeProgramme[];
}

/** La charge de cas du jour (critère 5.10, ADR-0045). */
export interface ChargeDeCas {
  readonly le: string;
  readonly territoire: string | null;
  readonly programme: string | null;
  readonly territoires: readonly Valeur[];
  readonly programmes: readonly Valeur[];
  readonly roles: readonly Valeur[];
  readonly intervenants: readonly ChargeDIntervenant[];
  readonly parTerritoire: readonly ChargeDeTerritoire[];
}

export interface Attribution {
  readonly identifiant: string;
  readonly usager: string;
  readonly intervenant: string;
  readonly role: Valeur;
  readonly exclusif: boolean;
  readonly debut: string;
  readonly attribueePar: string;
  readonly attribueeA: string;
  readonly fin: string | null;
  readonly motifDeFin: string | null;
  readonly termineePar: string | null;
  readonly active: boolean;
}

export interface AttributionsDeLUsager {
  readonly usager: string;
  readonly nom: string;
  readonly le: string;
  readonly roles: readonly Valeur[];
  readonly attributions: readonly Attribution[];
}

export interface UsagerTrouve {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly dateDeNaissance: string;
}

export interface FiltresDeTravail {
  readonly equipe?: string;
  readonly du?: string;
  readonly au?: string;
  readonly territoire?: string;
  readonly mode?: string;
}

/** Ce qu'on décide en attribuant : l'usager, l'intervenant, le rôle et, au besoin, le premier jour. */
export interface CommandeAttribution {
  readonly usager: string;
  readonly intervenant: string;
  readonly role: string;
  readonly debut: string | null;
}

export const LIBELLES_DES_PROVENANCES = (traduire: Traduction<keyof typeof LIBELLES_SERVICE_CHARGES> = livre(LIBELLES_SERVICE_CHARGES)): Readonly<Record<string, string>> => ({
  get UNITE() { return traduire('ecran.service-charges.fixee-pour-son-unite'); },
  get TERRITOIRE() { return traduire('ecran.service-charges.fixee-pour-son-territoire'); },
  get ETABLISSEMENT() { return traduire('ecran.service-charges.de-l-etablissement'); },
  get DEFAUT() { return traduire('ecran.service-charges.par-defaut'); },
});

/**
 * Charges de travail et charges de cas (critères 5.9 et 5.10 du Devis, ADR-0045). Les jours sont ceux du
 * calendrier de l'établissement; les durées circulent en minutes.
 */
@Injectable({ providedIn: 'root' })
export class ServiceCharges {
  private readonly http = inject(HttpClient);

  travail(filtres: FiltresDeTravail): Promise<ChargeDeTravail> {
    return firstValueFrom(this.http.get<ChargeDeTravail>(urlApi('/api/charges/travail'), {
      params: parametres(filtres as Readonly<Record<string, string | undefined>>),
    }));
  }

  cas(territoire?: string, programme?: string): Promise<ChargeDeCas> {
    return firstValueFrom(this.http.get<ChargeDeCas>(urlApi('/api/charges/cas'), {
      params: parametres({ territoire, programme }),
    }));
  }

  attributions(usager: string): Promise<AttributionsDeLUsager> {
    return firstValueFrom(this.http.get<AttributionsDeLUsager>(
      urlApi(`/api/charges/cas/usagers/${encodeURIComponent(usager)}`),
    ));
  }

  attribuer(commande: CommandeAttribution): Promise<AttributionsDeLUsager> {
    return firstValueFrom(this.http.post<AttributionsDeLUsager>(urlApi('/api/charges/cas/attributions'), commande));
  }

  terminer(attribution: string, fin: string | null, motif: string): Promise<AttributionsDeLUsager> {
    return firstValueFrom(this.http.post<AttributionsDeLUsager>(
      urlApi(`/api/charges/cas/attributions/${encodeURIComponent(attribution)}/fin`), { fin, motif },
    ));
  }

  /** Les usagers du registre dont le nom ou le NAM répond au terme (première page). */
  async rechercherDesUsagers(terme: string): Promise<readonly UsagerTrouve[]> {
    const page = await firstValueFrom(this.http.get<Page<UsagerTrouve>>(urlApi('/api/registre-usagers'), {
      params: new HttpParams().set('terme', terme).set('page', 0).set('taille', 10),
    }));
    return page.elements;
  }
}

function parametres(valeurs: Readonly<Record<string, string | undefined>>): HttpParams {
  let params = new HttpParams();
  for (const [cle, valeur] of Object.entries(valeurs)) {
    params = valeur ? params.set(cle, valeur) : params;
  }
  return params;
}

/** 95 → « 1 h 35 »; 45 → « 45 min »; 120 → « 2 h ». Le signe est gardé pour un écart. */
export function enHeures(minutes: number): string {
  const signe = minutes < 0 ? '−' : '';
  const absolu = Math.abs(minutes);
  const heures = Math.floor(absolu / 60);
  const reste = absolu % 60;
  if (heures === 0) {
    return `${signe}${reste} min`;
  }
  return reste === 0 ? `${signe}${heures} h` : `${signe}${heures} h ${String(reste).padStart(2, '0')}`;
}

/** Le taux en clair : « 83 % », ou « — » s'il n'y avait rien de planifié. */
export function tauxEnClair(taux: number): string {
  return taux < 0 ? '—' : `${taux} %`;
}

/** Ce que dit la charge d'un intervenant au regard de sa cible, en toutes lettres. */
export function etatDeLaCharge(charge: ChargeDIntervenant, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CHARGES> = livre(LIBELLES_SERVICE_CHARGES)): string {
  if (charge.cible <= 0) {
    return traduire('ecran.service-charges.aucune-cible-fixee');
  }
  if (charge.depassement > 0) {
    return traduire('ecran.service-charges.depasse-la-cible', { depassement: charge.depassement });
  }
  return charge.placesLibres > 0 ? traduire('ecran.service-charges.place-s-libre', { placesLibres: charge.placesLibres }) : traduire('ecran.service-charges.cible-atteinte');
}

/** Le refus du serveur en clair (« detail » d'un problem+json), ou un message de repli. */
export function refusEnClair(erreur: unknown, traduire: Traduction<keyof typeof LIBELLES_SERVICE_CHARGES> = livre(LIBELLES_SERVICE_CHARGES)): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail = erreur.error?.detail;
    if (typeof detail === 'string' && detail.trim()) {
      return detail;
    }
    if (erreur.status === 403) {
      return traduire('ecran.service-charges.vous-n-avez-pas-la-permission-de-faire');
    }
    if (erreur.status === 404) {
      return traduire('ecran.service-charges.cette-equipe-cet-usager-ou-cette-attribution');
    }
  }
  return traduire('ecran.service-charges.le-serveur-a-refuse-la-demande');
}
