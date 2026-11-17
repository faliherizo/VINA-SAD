import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export interface VueColonne {
  readonly nom: string;
  readonly description: string;
  readonly type: string;
}

export interface VueTypeRapport {
  readonly code: string;
  readonly titre: string;
  readonly description: string;
  readonly colonnes: readonly VueColonne[];
}

export interface VueRapport {
  readonly code: string;
  readonly titre: string;
  readonly description: string;
  readonly colonnes: readonly string[];
  readonly descriptionsColonnes: readonly string[];
  readonly lignes: readonly (readonly string[])[];
  readonly debut: string;
  readonly fin: string;
  readonly produitA: string;
  readonly vide: boolean;
}

/**
 * Production de rapports (lot G).
 *
 * <p>Le rapport est recalculé à chaque demande, jamais mémorisé côté navigateur : un tableau
 * affiché avec une période qui n'est plus celle du sélecteur est un tableau qui ment sans le dire.
 */
@Injectable({ providedIn: 'root' })
export class ServiceRapports {
  private readonly http = inject(HttpClient);

  private readonly catalogueCourant = signal<readonly VueTypeRapport[]>([]);
  private readonly rapportCourant = signal<VueRapport | null>(null);
  private readonly chargementEnCours = signal(false);
  private readonly periodeJours = signal(30);

  readonly catalogue = this.catalogueCourant.asReadonly();
  readonly rapport = this.rapportCourant.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly jours = this.periodeJours.asReadonly();

  async chargerLeCatalogue(): Promise<void> {
    try {
      this.catalogueCourant.set(
        await firstValueFrom(this.http.get<VueTypeRapport[]>(urlApi('/api/rapports'))),
      );
    } catch {
      this.catalogueCourant.set([]);
    }
  }

  changerLaPeriode(jours: number): void {
    this.periodeJours.set(jours);
    const courant = this.rapportCourant();
    if (courant) {
      void this.produire(courant.code);
    }
  }

  async produire(code: string): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      const parametres = new HttpParams().set('jours', this.periodeJours());
      this.rapportCourant.set(
        await firstValueFrom(
          this.http.get<VueRapport>(urlApi(`/api/rapports/${encodeURIComponent(code)}`), {
            params: parametres,
          }),
        ),
      );
    } catch {
      this.rapportCourant.set(null);
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  /**
   * Adresse de l'export CSV.
   *
   * <p>Un lien, non un téléchargement fabriqué en mémoire : le serveur écrit le fichier au fil de
   * la lecture, et le navigateur n'a jamais à tenir le résultat entier.
   */
  adresseCsv(code: string): string {
    return urlApi(`/api/rapports/${encodeURIComponent(code)}/csv?jours=${this.periodeJours()}`);
  }
}

export const PERIODES: readonly { readonly jours: number; readonly libelle: string }[] = [
  { jours: 7, libelle: '7 jours' },
  { jours: 30, libelle: '30 jours' },
  { jours: 90, libelle: '90 jours' },
  { jours: 365, libelle: '1 an' },
];
