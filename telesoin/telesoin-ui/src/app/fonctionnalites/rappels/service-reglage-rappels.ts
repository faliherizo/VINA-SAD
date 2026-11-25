import { HttpClient } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_REGLAGE_RAPPELS } from './libelles-service-reglage-rappels';

export interface VueReglage {
  readonly debutDeLaJournee: string;
  readonly finDeLaJournee: string;
  readonly avanceEnMinutes: number;
  readonly graceEnMinutes: number;
  /** Le fuseau effectif, celui dans lequel se lit la journée. */
  readonly fuseau: string;
  /**
   * Vrai si le fuseau est propre aux rappels; faux s'il suit celui de l'établissement (DYN-05).
   * L'écran doit le distinguer : un fuseau imposé ne suit plus un changement de l'établissement.
   */
  readonly fuseauImpose: boolean;
  /** Vrai tant qu'aucun réglage n'a été fixé : l'écran doit le dire, non le laisser deviner. */
  readonly parDefaut: boolean;
}

/**
 * Horaire des rappels de l'établissement.
 *
 * <p>Trois réglages, et trois seulement, chacun corrigeant une manière de perdre l'adhésion d'un
 * usager : les heures où l'on peut le déranger, le temps d'avance qui lui laisse le loisir de
 * mesurer, et le délai au-delà duquel un rappel cesse d'annoncer pour se mettre à reprocher.
 */
@Injectable({ providedIn: 'root' })
export class ServiceReglageRappels {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_REGLAGE_RAPPELS);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly reglageCourant = signal<VueReglage | null>(null);
  private readonly enregistrementEnCours = signal(false);

  readonly reglage = this.reglageCourant.asReadonly();
  readonly enEnregistrement = this.enregistrementEnCours.asReadonly();

  /** Tant que rien n'a été fixé, l'écran invite à décider plutôt qu'à confirmer. */
  readonly jamaisFixe = computed(() => this.reglageCourant()?.parDefaut ?? false);

  async charger(): Promise<void> {
    try {
      this.reglageCourant.set(
        await firstValueFrom(
          this.http.get<VueReglage>(urlApi('/api/communication/reglage-des-rappels')),
        ),
      );
    } catch {
      // Déjà signalé par l'intercepteur ; l'écran garde ce qu'il affichait.
    }
  }

  /** Un `fuseau` vide : les rappels suivent le fuseau de l'établissement. */
  async enregistrer(reglage: Omit<VueReglage, 'parDefaut' | 'fuseauImpose'>): Promise<boolean> {
    this.enregistrementEnCours.set(true);
    try {
      this.reglageCourant.set(
        await firstValueFrom(
          this.http.put<VueReglage>(urlApi('/api/communication/reglage-des-rappels'), reglage),
        ),
      );
      this.notifications.succes(
        this.t('ecran.service-reglage-rappels.horaire-des-rappels-enregistre'),
        this.t('ecran.service-reglage-rappels.il-s-applique-des-maintenant-aux-rappels'),
      );
      return true;
    } catch {
      // L'intercepteur a expliqué le refus ; le formulaire garde la saisie pour la corriger.
      return false;
    } finally {
      this.enregistrementEnCours.set(false);
    }
  }
}
