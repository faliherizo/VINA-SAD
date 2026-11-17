import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

/** Un territoire du réseau, et le nombre de points de service qu'il porte. */
export interface Territoire {
  readonly code: string;
  readonly libelle: string;
  readonly pointsDeService: number;
}

export interface PointDeService {
  readonly code: string;
  readonly codeTerritoire: string;
  readonly libelle: string;
  readonly adresse?: string;
  readonly equipes: number;
}

export interface Equipe {
  readonly identifiant: string;
  readonly codePointDeService: string;
  readonly libelle: string;
  readonly membres: readonly string[];
  readonly active: boolean;
}

/**
 * Organisation du réseau : territoires, points de service, équipes.
 *
 * <p>Ces trois niveaux ne sont pas de l'administration pour elle-même. C'est l'<strong>équipe
 * responsable</strong> qui reçoit les tâches d'un épisode de suivi, et un épisode sans équipe fait
 * retomber ses tâches sur la personne qui a inscrit l'usager — ce qui fonctionne le premier mois et
 * plus du tout au troisième.
 */
@Injectable({ providedIn: 'root' })
export class ServiceOrganisation {
  private readonly http = inject(HttpClient);

  private readonly territoiresCourants = signal<readonly Territoire[]>([]);
  private readonly pointsCourants = signal<readonly PointDeService[]>([]);
  private readonly equipesCourantes = signal<readonly Equipe[]>([]);
  private readonly mesEquipesCourantes = signal<readonly Equipe[]>([]);
  private readonly chargementEnCours = signal(false);

  readonly territoires = this.territoiresCourants.asReadonly();
  readonly pointsDeService = this.pointsCourants.asReadonly();
  readonly equipes = this.equipesCourantes.asReadonly();
  readonly mesEquipes = this.mesEquipesCourantes.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();

  async charger(): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      const [territoires, points, equipes, miennes] = await Promise.all([
        firstValueFrom(this.http.get<Territoire[]>(urlApi('/api/organisation/territoires'))),
        firstValueFrom(
          this.http.get<PointDeService[]>(urlApi('/api/organisation/points-de-service')),
        ),
        firstValueFrom(this.http.get<Equipe[]>(urlApi('/api/organisation/equipes'))),
        firstValueFrom(this.http.get<Equipe[]>(urlApi('/api/organisation/mes-equipes'))),
      ]);
      this.territoiresCourants.set(territoires);
      this.pointsCourants.set(points);
      this.equipesCourantes.set(equipes);
      this.mesEquipesCourantes.set(miennes);
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  async creerUnTerritoire(code: string, libelle: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi('/api/organisation/territoires'), { code, libelle }),
    );
    await this.charger();
  }

  async creerUnPointDeService(demande: {
    code: string;
    codeTerritoire: string;
    libelle: string;
    adresse?: string | null;
  }): Promise<void> {
    await firstValueFrom(this.http.post(urlApi('/api/organisation/points-de-service'), demande));
    await this.charger();
  }

  async constituerUneEquipe(demande: {
    codePointDeService: string;
    libelle: string;
    membres: readonly string[];
  }): Promise<void> {
    await firstValueFrom(this.http.post(urlApi('/api/organisation/equipes'), demande));
    await this.charger();
  }

  async ajouterUnMembre(identifiant: string, membre: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi(`/api/organisation/equipes/${identifiant}/membres`), { membre }),
    );
    await this.charger();
  }

  async retirerUnMembre(identifiant: string, membre: string): Promise<void> {
    await firstValueFrom(
      this.http.delete(
        urlApi(`/api/organisation/equipes/${identifiant}/membres/${encodeURIComponent(membre)}`),
      ),
    );
    await this.charger();
  }

  /**
   * Désactive une équipe.
   *
   * <p>Elle n'est pas supprimée : les épisodes qu'elle a suivis la référencent, et l'effacer
   * rendrait illisible l'historique de leur prise en charge.
   */
  async desactiver(identifiant: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi(`/api/organisation/equipes/${identifiant}/desactivation`), {}),
    );
    await this.charger();
  }
}
