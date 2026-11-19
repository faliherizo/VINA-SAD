import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

/**
 * Une valeur de référentiel retenue — type d'unité, service, programme. Elle reste lisible
 * désactivée : ce qui a été choisi ne disparaît pas parce que la liste a changé (ADR-0004).
 */
export interface Choix {
  readonly id: string;
  readonly code: string;
  readonly libelle: string;
  readonly active: boolean;
}

/** Un territoire (réseau local de services), et le nombre d'unités qu'il porte. */
export interface Territoire {
  readonly code: string;
  readonly libelle: string;
  readonly pointsDeService: number;
  readonly actif: boolean;
}

/** Une unité administrative : CLSC, point de service, port d'attache (critère 1.3). */
export interface PointDeService {
  readonly code: string;
  readonly codeTerritoire: string;
  readonly libelle: string;
  readonly adresse?: string;
  readonly equipes: number;
  readonly actif: boolean;
  /** Absent tant que l'unité n'est pas qualifiée : rien n'est inventé pour les unités anciennes. */
  readonly type?: Choix;
  readonly services: readonly Choix[];
}

export interface Equipe {
  readonly identifiant: string;
  readonly codePointDeService: string;
  readonly libelle: string;
  readonly membres: readonly string[];
  readonly active: boolean;
}

/** Nouvelle description d'une unité; type et services sont des identifiants de valeurs. */
export interface DescriptionDUnite {
  readonly libelle: string;
  readonly adresse: string | null;
  readonly type: string | null;
  readonly services: readonly string[];
  readonly actif: boolean;
}

/** Référentiels de l'organisation, administrés à l'écran Référentiels (critère 1.2). */
export const TYPE_D_UNITE = 'type-d-unite-administrative';
export const SERVICE_OFFERT = 'service-offert';
export const PROGRAMME = 'programme';

/**
 * Organisation du réseau : territoires, unités administratives, équipes.
 *
 * <p>Ces niveaux ne sont pas de l'administration pour elle-même. C'est l'<strong>équipe
 * responsable</strong> qui reçoit les tâches d'un épisode de suivi, et c'est le territoire ou
 * l'unité qui fait valoir un paramètre autrement qu'ailleurs dans l'établissement (ADR-0024).
 * Territoires et unités se désactivent; ils ne se suppriment pas.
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

  /** Les valeurs actives d'un référentiel, pour un choix nouveau. */
  options(type: string): Promise<Choix[]> {
    return firstValueFrom(this.http.get<Choix[]>(urlApi(`/api/referentiels/${type}`)));
  }

  async creerUnTerritoire(code: string, libelle: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi('/api/organisation/territoires'), { code, libelle }),
    );
    await this.charger();
  }

  /** Renomme, désactive ou réactive un territoire. */
  async modifierUnTerritoire(code: string, libelle: string, actif: boolean): Promise<void> {
    await firstValueFrom(
      this.http.put(urlApi(`/api/organisation/territoires/${encodeURIComponent(code)}`), {
        libelle,
        actif,
      }),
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

  /** Décrit une unité : nom, adresse, type, services; la désactive ou la réactive. */
  async modifierUnPointDeService(code: string, description: DescriptionDUnite): Promise<void> {
    await firstValueFrom(
      this.http.put(
        urlApi(`/api/organisation/points-de-service/${encodeURIComponent(code)}`),
        description,
      ),
    );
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

/**
 * Les choix qu'un formulaire propose : les valeurs actives, plus celles déjà retenues même
 * désactivées depuis — sans quoi les réenregistrer les retirerait en silence.
 */
export function choixProposes(actives: readonly Choix[], retenues: readonly Choix[]): Choix[] {
  const proposes = [...actives];
  for (const retenue of retenues) {
    if (!proposes.some((choix) => choix.id === retenue.id)) {
      proposes.push(retenue);
    }
  }
  return proposes;
}
