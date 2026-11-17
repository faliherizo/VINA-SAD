import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Dossier } from '../../partage/modeles-dossier';

/** Chargement du dossier de télésuivi d'un usager. */
@Injectable({ providedIn: 'root' })
export class ServiceDossier {
  private readonly http = inject(HttpClient);

  private readonly dossierCourant = signal<Dossier | null>(null);
  private readonly chargementEnCours = signal(false);
  private readonly introuvable = signal(false);

  readonly dossier = this.dossierCourant.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly estIntrouvable = this.introuvable.asReadonly();

  async charger(identifiantUsager: string): Promise<void> {
    this.chargementEnCours.set(true);
    this.introuvable.set(false);
    try {
      const dossier = await firstValueFrom(
        this.http.get<Dossier>(urlApi(`/api/usagers/${identifiantUsager}/dossier`)),
      );
      this.dossierCourant.set(dossier);
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur ; on bascule sur un état vide explicite.
      this.dossierCourant.set(null);
      this.introuvable.set(true);
    } finally {
      this.chargementEnCours.set(false);
    }
  }
}
