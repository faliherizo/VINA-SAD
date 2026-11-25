import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Dossier } from '../../partage/modeles-dossier';
import { Traduction, livre, libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_DOSSIER } from './libelles-service-dossier';

/** Chargement du dossier de télésuivi d'un usager. */
@Injectable({ providedIn: 'root' })
export class ServiceDossier {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_DOSSIER);
  private readonly http = inject(HttpClient);

  private readonly dossierCourant = signal<Dossier | null>(null);
  private readonly chargementEnCours = signal(false);
  private readonly introuvable = signal(false);
  private readonly raisonDuRefus = signal<string | null>(null);

  readonly dossier = this.dossierCourant.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly estIntrouvable = this.introuvable.asReadonly();
  /**
   * Raison d'un refus du serveur (FONC-T01) — un usager hors de ses équipes, par exemple.
   *
   * <p>Distinguée de l'absence : « Dossier introuvable » sur un dossier qui existe mais n'est pas le
   * sien ferait chercher une erreur de saisie là où il fallait s'adresser à son équipe.
   */
  readonly refus = this.raisonDuRefus.asReadonly();

  async charger(identifiantUsager: string): Promise<void> {
    this.chargementEnCours.set(true);
    this.introuvable.set(false);
    this.raisonDuRefus.set(null);
    try {
      const dossier = await firstValueFrom(
        this.http.get<Dossier>(urlApi(`/api/usagers/${identifiantUsager}/dossier`)),
      );
      this.dossierCourant.set(dossier);
    } catch (erreur) {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur ; on bascule sur un état vide explicite.
      this.dossierCourant.set(null);
      this.introuvable.set(true);
      this.raisonDuRefus.set(raisonDuRefus(erreur, this.t));
    } finally {
      this.chargementEnCours.set(false);
    }
  }
}

function raisonDuRefus(erreur: unknown, traduire: Traduction<keyof typeof LIBELLES_SERVICE_DOSSIER> = livre(LIBELLES_SERVICE_DOSSIER)): string | null {
  if (!(erreur instanceof HttpErrorResponse) || erreur.status !== 403) {
    return null;
  }
  const detail = (erreur.error as { detail?: unknown } | null)?.detail;
  return typeof detail === 'string' && detail.trim() !== ''
    ? detail
    : traduire('ecran.service-dossier.votre-habilitation-ne-permet-pas-d-ouvrir');
}
