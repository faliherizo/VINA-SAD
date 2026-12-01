import { HttpClient } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Choix } from '../organisation/service-organisation';
import { texteOuNul } from './service-fiche-usager';

/** Référentiel des services offerts (ReferentielsDeLOrganisation.SERVICE_OFFERT) : le service visé par les heures. */
export const SERVICE_OFFERT = 'service-offert';

/** La période à laquelle se rapportent les heures autorisées (Periodicite, ADR-0174). */
export type Periodicite = 'SEMAINE' | 'MOIS';

/** Où en est une autorisation aujourd'hui (HistoriqueDesAutorisationsDHeures.Etat). */
export type EtatDAutorisation = 'EN_VIGUEUR' | 'A_VENIR' | 'ECHUE' | 'REMPLACEE';

/** Une autorisation d'heures, lue au dossier. */
export interface AutorisationDHeures {
  readonly identifiant: string;
  readonly heures: number;
  readonly periodicite: Periodicite;
  readonly service: Choix;
  readonly besoins?: string | null;
  readonly du: string;
  readonly au?: string | null;
  readonly decideeLe: string;
  readonly reference?: string | null;
  readonly etat: EtatDAutorisation;
  readonly remplace?: string | null;
  readonly remplaceePar?: string | null;
  readonly inscritePar: string;
  readonly inscriteLe: string;
}

/** Les heures autorisées de l'usager : celles qui valent aujourd'hui, et toutes, la plus récente d'abord. */
export interface HeuresAutorisees {
  readonly usager: string;
  readonly enVigueur: readonly AutorisationDHeures[];
  readonly historique: readonly AutorisationDHeures[];
}

/** Le formulaire d'inscription; un texte vide vaut « aucun ». */
export interface SaisieDHeures {
  heures: string;
  periodicite: Periodicite;
  service: string;
  besoins: string;
  du: string;
  au: string;
  decideeLe: string;
  reference: string;
  remplace: string;
}

/**
 * Heures autorisées en allocation directe (CES/AAD) au dossier (addenda 1, Q27; ADR-0174) : les lire avec leur
 * historique, en inscrire de nouvelles. Aucune heure effectuée n'est lue ni envoyée : elles restent au Centre de
 * traitement du CES/AAD.
 */
@Injectable({ providedIn: 'root' })
export class ServiceHeuresAutorisees {
  private readonly http = inject(HttpClient);

  lire(usager: string): Promise<HeuresAutorisees> {
    return firstValueFrom(this.http.get<HeuresAutorisees>(urlApi(this.adresse(usager))));
  }

  autoriser(usager: string, saisie: SaisieDHeures): Promise<HeuresAutorisees> {
    return firstValueFrom(this.http.post<HeuresAutorisees>(urlApi(this.adresse(usager)), {
      heures: texteOuNul(saisie.heures),
      periodicite: saisie.periodicite,
      service: texteOuNul(saisie.service),
      besoins: texteOuNul(saisie.besoins),
      du: texteOuNul(saisie.du),
      au: texteOuNul(saisie.au),
      decideeLe: texteOuNul(saisie.decideeLe),
      reference: texteOuNul(saisie.reference),
      remplace: texteOuNul(saisie.remplace),
    }));
  }

  /** Les services que l'établissement offre aujourd'hui. */
  services(): Promise<Choix[]> {
    return firstValueFrom(this.http.get<Choix[]>(urlApi(`/api/referentiels/${SERVICE_OFFERT}`)));
  }

  private adresse(usager: string): string {
    return `/api/registre-usagers/${encodeURIComponent(usager)}/heures-autorisees`;
  }
}
