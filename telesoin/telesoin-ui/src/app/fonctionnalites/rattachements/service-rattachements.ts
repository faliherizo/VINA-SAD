import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Page } from '../../partage/modeles-pagination';
import { LIGNES_PAR_PAGE } from '../../partage/pagination-locale';
import { Choix, PROGRAMME } from '../organisation/service-organisation';
import { Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_SERVICE_RATTACHEMENTS } from './libelles-service-rattachements';

/** Le territoire de résidence retenu, lisible même désactivé. */
export interface TerritoireRetenu {
  readonly code: string;
  readonly libelle: string;
  readonly actif: boolean;
}

/** Un usager et son rattachement; sans territoire ni programme s'il n'en a pas. */
export interface RattachementUsager {
  readonly usager: string;
  readonly nomAffichage: string;
  readonly territoire?: TerritoireRetenu;
  readonly programmes: readonly Choix[];
}

export interface UniteDAttache {
  readonly code: string;
  readonly libelle: string;
  readonly codeTerritoire: string;
  readonly active: boolean;
}

/** Un intervenant, ses équipes actives et son port d'attache s'il en a un. */
export interface RattachementIntervenant {
  readonly identifiant: string;
  readonly equipes: readonly string[];
  readonly portDAttache?: UniteDAttache;
}

/** Une unité dans la charge : ses intervenants, la cible qui y vaut et d'où elle vient. */
export interface UniteDeCharge {
  readonly code: string;
  readonly libelle: string;
  readonly active: boolean;
  readonly intervenants: number;
  readonly cible: number;
  readonly provenance: 'UNITE' | 'TERRITOIRE' | 'ETABLISSEMENT' | 'DEFAUT';
  readonly codeSource?: string;
}

export interface ChargeDuTerritoire {
  readonly code: string;
  readonly libelle: string;
  readonly actif: boolean;
  readonly usagers: number;
  readonly intervenants: number;
  readonly capacite: number;
  readonly capacitePartielle: boolean;
  readonly depassement: number;
  readonly programmes: readonly { readonly programme: Choix; readonly usagers: number }[];
  readonly unites: readonly UniteDeCharge[];
}

export interface ChargeDesTerritoires {
  readonly le: string;
  readonly territoires: readonly ChargeDuTerritoire[];
}

/**
 * Rattachements (critère 1.3 du Devis) : le territoire et les programmes de chaque usager, le port
 * d'attache de chaque intervenant, et la charge des territoires qui en découle.
 *
 * <p>La charge sert aussi de structure aux formulaires : elle porte tous les territoires et leurs
 * unités, actifs ou non — l'écran n'a donc pas à lire l'organisation sous une autre permission.
 */
@Injectable({ providedIn: 'root' })
export class ServiceRattachements {
  private readonly http = inject(HttpClient);

  charge(): Promise<ChargeDesTerritoires> {
    return firstValueFrom(
      this.http.get<ChargeDesTerritoires>(urlApi('/api/registre-usagers/charge-des-territoires')),
    );
  }

  usagers(terme: string, page = 0): Promise<Page<RattachementUsager>> {
    let parametres = new HttpParams().set('page', page).set('taille', LIGNES_PAR_PAGE);
    if (terme.trim()) {
      parametres = parametres.set('terme', terme.trim());
    }
    return firstValueFrom(
      this.http.get<Page<RattachementUsager>>(urlApi('/api/registre-usagers/rattachements'), {
        params: parametres,
      }),
    );
  }

  /** Territoire vide : aucun. Les programmes sont des identifiants de valeurs du référentiel. */
  async rattacherUnUsager(
    usager: string,
    territoire: string | null,
    programmes: readonly string[],
  ): Promise<void> {
    await firstValueFrom(
      this.http.put(urlApi(`/api/registre-usagers/${encodeURIComponent(usager)}/rattachement`), {
        territoire: territoire || null,
        programmes,
      }),
    );
  }

  intervenants(): Promise<RattachementIntervenant[]> {
    return firstValueFrom(
      this.http.get<RattachementIntervenant[]>(urlApi('/api/organisation/rattachements/intervenants')),
    );
  }

  /** Sans unité, le port d'attache est retiré. */
  async fixerLePortDAttache(intervenant: string, unite: string | null): Promise<void> {
    await firstValueFrom(
      this.http.put(
        urlApi(`/api/organisation/rattachements/intervenants/${encodeURIComponent(intervenant)}/port-d-attache`),
        { codePointDeService: unite || null },
      ),
    );
  }

  /** Les programmes actifs, pour un choix nouveau. */
  programmes(): Promise<Choix[]> {
    return firstValueFrom(this.http.get<Choix[]>(urlApi(`/api/referentiels/${PROGRAMME}`)));
  }
}

/** Ce que dit la provenance d'une cible, en clair. */
export function provenanceEnClair(unite: UniteDeCharge, traduire: Traduction<keyof typeof LIBELLES_SERVICE_RATTACHEMENTS> = livre(LIBELLES_SERVICE_RATTACHEMENTS)): string {
  switch (unite.provenance) {
    case 'UNITE':
      return traduire('ecran.service-rattachements.fixee-pour-cette-unite');
    case 'TERRITOIRE':
      return traduire('ecran.service-rattachements.fixee-pour-le-territoire');
    case 'ETABLISSEMENT':
      return traduire('ecran.service-rattachements.valeur-de-l-etablissement');
    default:
      return traduire('ecran.service-rattachements.defaut-du-module');
  }
}

/** La cible telle qu'on la lit : zéro signifie qu'aucune cible n'est fixée, non « aucun usager ». */
export function cibleEnClair(unite: UniteDeCharge, traduire: Traduction<keyof typeof LIBELLES_SERVICE_RATTACHEMENTS> = livre(LIBELLES_SERVICE_RATTACHEMENTS)): string {
  const cible = unite.cible === 0 ? traduire('ecran.service-rattachements.aucune-cible-fixee') : traduire('ecran.service-rattachements.usagers-par-intervenant', { cible: unite.cible });
  return `${cible} (${provenanceEnClair(unite, traduire)})`;
}
