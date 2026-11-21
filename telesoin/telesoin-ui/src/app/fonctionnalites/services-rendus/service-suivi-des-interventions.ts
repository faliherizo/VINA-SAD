import { HttpClient, HttpErrorResponse, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ConsigneSignalee } from '../../partage/consignes-signalees';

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
export function horaireEnClair(intervention: InterventionSuivie): string {
  const horaire = `${intervention.debut}–${intervention.fin}`;
  return intervention.deplacee ? `${horaire}, déplacée` : horaire;
}

/** Les participants en clair, ou « Aucun intervenant assigné ». */
export function participantsEnClair(intervention: InterventionSuivie): string {
  return intervention.participants.length ? intervention.participants.join(', ') : 'Aucun intervenant assigné';
}

/** Le refus du serveur en clair (« detail » d'un problem+json), ou un message de repli. */
export function refusDuSuivi(erreur: unknown): string {
  if (erreur instanceof HttpErrorResponse) {
    const detail = erreur.error?.detail;
    if (typeof detail === 'string' && detail.trim()) {
      return detail;
    }
    if (erreur.status === 403) {
      return 'Vous n’avez pas la permission de suivre les interventions.';
    }
    if (erreur.status === 404) {
      return 'Cette équipe est introuvable.';
    }
  }
  return 'Le serveur a refusé la demande.';
}
