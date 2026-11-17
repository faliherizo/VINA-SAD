import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from './configuration';
import { PLAN_DE_NAVIGATION } from './plan-de-navigation';

/** Un écran que le serveur déclare ouvert à la personne connectée (US-105). */
export interface EcranOuvert {
  readonly chemin: string;
  readonly module: string;
}

/**
 * Écrans que le serveur ouvre à la personne connectée — modules actifs de son établissement, et
 * rôles (US-105, DYN-09, FONC-T06).
 *
 * <p>Le serveur est la seule source : un module désactivé disparaît du menu au chargement suivant,
 * au lieu d'offrir un écran dont chaque action répondrait « Fonction non offerte ».
 *
 * <p>Tant que la réponse n'est pas connue — ou si elle n'a pas pu l'être —, rien n'est masqué :
 * le filtre par rôle du plan s'applique seul, et l'API refuse ce qu'elle doit refuser. Masquer tout
 * le menu parce qu'une requête a échoué transformerait une panne passagère en écran vide.
 */
@Injectable({ providedIn: 'root' })
export class EcransOuverts {
  private readonly http = inject(HttpClient);
  private readonly ouverts = signal<ReadonlySet<string> | null>(null);
  private chargement: Promise<void> | null = null;

  /** Vrai si le serveur ouvre ce chemin, ou si sa réponse n'est pas encore connue. */
  estOuvert(chemin: string): boolean {
    const ouverts = this.ouverts();
    return ouverts === null || ouverts.has(chemin);
  }

  /** Charge la liste une fois par session; les appels concurrents attendent la même requête. */
  charger(): Promise<void> {
    this.chargement ??= firstValueFrom(
      this.http.get<readonly EcranOuvert[]>(urlApi('/api/navigation'), {
        params: new HttpParams().set('surface', 'WEB'),
      }),
    ).then(
      (ecrans) => this.ouverts.set(new Set(ecrans.map((ecran) => ecran.chemin))),
      () => {
        this.ouverts.set(null);
        this.chargement = null;
      },
    );
    return this.chargement;
  }

  /** À la déconnexion, ou quand l'identité change : la liste suivante sera celle d'un autre. */
  oublier(): void {
    this.ouverts.set(null);
    this.chargement = null;
  }
}

/**
 * Entrée du plan qui couvre une adresse : la plus longue dont l'adresse est le chemin ou un
 * sous-chemin — « /exploitation/modules » relève de son entrée, non de « /exploitation ».
 */
export function entreeDuPlan(url: string): string | null {
  const chemin = url.split(/[?#]/)[0] ?? '';
  let retenue: string | null = null;
  for (const groupe of PLAN_DE_NAVIGATION) {
    for (const entree of groupe.entrees) {
      const couvre = chemin === entree.chemin || chemin.startsWith(entree.chemin + '/');
      if (couvre && (retenue === null || entree.chemin.length > retenue.length)) {
        retenue = entree.chemin;
      }
    }
  }
  return retenue;
}
