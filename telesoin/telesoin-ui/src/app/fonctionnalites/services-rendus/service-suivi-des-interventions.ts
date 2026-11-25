import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ConsigneSignalee } from '../../partage/consignes-signalees';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_SUIVI_DES_INTERVENTIONS } from './libelles-service-suivi-des-interventions';

export interface Valeur {
  readonly id: string;
  readonly libelle: string;
}

/** Un état et le nombre d'interventions qui y sont (zéro compris). */
export interface DecompteParEtat {
  readonly etat: string;
  readonly libelle: string;
  readonly nombre: number;
}

/** Une intervention suivie : son état est toujours écrit en toutes lettres (critère 5.6, ADR-0051). */
export interface InterventionSuivie {
  readonly occurrence: string;
  readonly jour: string;
  readonly debut: string;
  readonly fin: string;
  readonly mode: Valeur;
  readonly service: Valeur;
  readonly usager: { readonly identifiant: string; readonly nom: string } | null;
  readonly participants: readonly string[];
  readonly etat: string;
  readonly libelleEtat: string;
  readonly statut: string | null;
  readonly deplacee: boolean;
  readonly consignes: readonly ConsigneSignalee[];
}

export interface SuiviDesInterventions {
  readonly du: string;
  readonly au: string;
  readonly equipe: string | null;
  readonly etat: string | null;
  readonly intervenant: string | null;
  readonly equipes: readonly Valeur[];
  readonly etats: readonly Valeur[];
  readonly intervenants: readonly string[];
  readonly decompte: readonly DecompteParEtat[];
  readonly total: number;
  readonly interventions: readonly InterventionSuivie[];
}

export interface FiltresDuSuivi {
  readonly equipe?: string;
  readonly du?: string;
  readonly au?: string;
  readonly etat?: string;
  readonly intervenant?: string;
}

/** Le suivi des interventions d'une équipe (critères 5.6 et 3.5, ADR-0051). */
@Injectable({ providedIn: 'root' })
export class ServiceSuiviDesInterventions {
  private readonly http = inject(HttpClient);

  suivre(filtres: FiltresDuSuivi): Promise<SuiviDesInterventions> {
    let params = new HttpParams();
    for (const [cle, valeur] of Object.entries(filtres)) {
      params = valeur ? params.set(cle, valeur) : params;
    }
    return firstValueFrom(this.http.get<SuiviDesInterventions>(
      urlApi('/api/services-rendus/suivi-des-interventions'), { params },
    ));
  }
}

/** « 09:00–10:00, déplacée » : la mention de déplacement s'écrit, elle ne tient pas à une couleur. */
export function horaireEnClair(intervention: InterventionSuivie, traduire: Traduction<keyof typeof LIBELLES_SERVICE_SUIVI_DES_INTERVENTIONS> = livre(LIBELLES_SERVICE_SUIVI_DES_INTERVENTIONS)): string {
  const horaire = `${intervention.debut}–${intervention.fin}`;
  return intervention.deplacee ? traduire('ecran.service-suivi-des-interventions.deplacee', { horaire }) : horaire;
}

/** Les participants en clair, ou « Aucun intervenant assigné ». */
export function participantsEnClair(intervention: InterventionSuivie, traduire: Traduction<keyof typeof LIBELLES_SERVICE_SUIVI_DES_INTERVENTIONS> = livre(LIBELLES_SERVICE_SUIVI_DES_INTERVENTIONS)): string {
  return intervention.participants.length ? intervention.participants.join(', ') : traduire('ecran.service-suivi-des-interventions.aucun-intervenant-assigne');
}

/** Le refus du serveur en clair (« detail » d'un problem+json), ou un message de repli. */
export function refusDuSuivi(erreur: unknown, traduire: Traduction<keyof typeof LIBELLES_SERVICE_SUIVI_DES_INTERVENTIONS> = livre(LIBELLES_SERVICE_SUIVI_DES_INTERVENTIONS)): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail = erreur.error?.detail;
    if (typeof detail === 'string' && detail.trim()) {
      return detail;
    }
    if (erreur.status === 403) {
      return traduire('ecran.service-suivi-des-interventions.vous-n-avez-pas-la-permission-de-suivre');
    }
    if (erreur.status === 404) {
      return traduire('ecran.service-suivi-des-interventions.cette-equipe-est-introuvable');
    }
  }
  return traduire('ecran.service-suivi-des-interventions.le-serveur-a-refuse-la-demande');
}
