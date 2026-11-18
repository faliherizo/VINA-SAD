import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { Notifications } from '../noyau/notifications';

export interface VueProfil {
  readonly identifiant: string;
  readonly nomAffichage: string;
  /**
   * Identifiant de la valeur du référentiel « profession » montrée (FONC-T03) — la valeur générique
   * de l'établissement tant que rien n'est déclaré, nulle s'il n'en désigne aucune.
   */
  readonly profession: string | null;
  readonly libelleProfession: string | null;
  readonly precisionProfession: string | null;
  readonly avecPhoto: boolean;
  readonly modifieA: string | null;
}

/**
 * Profil de la personne connectée : nom affiché, métier, photo.
 *
 * <p>Le service ne conserve <strong>jamais</strong> l'image en mémoire : la photo est servie par une
 * adresse, et le navigateur la met en cache lui-même. Garder une copie en mémoire obligerait à
 * l'invalider à chaque changement, et ferait apparaître l'ancienne photo à l'écran suivant.
 */
@Injectable({ providedIn: 'root' })
export class ServiceProfil {
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly profilCourant = signal<VueProfil | null>(null);
  private readonly enregistrementEnCours = signal(false);

  readonly profil = this.profilCourant.asReadonly();
  readonly enEnregistrement = this.enregistrementEnCours.asReadonly();

  async charger(): Promise<void> {
    try {
      this.profilCourant.set(await firstValueFrom(this.http.get<VueProfil>(urlApi('/api/profils/moi'))));
    } catch {
      // L'intercepteur d'erreurs a déjà informé ; l'écran reste utilisable sans le profil.
      this.profilCourant.set(null);
    }
  }

  async decrire(nomAffichage: string, profession: string | null, precision: string): Promise<boolean> {
    this.enregistrementEnCours.set(true);
    try {
      await firstValueFrom(
        this.http.put(urlApi('/api/profils/moi'), {
          nomAffichage,
          profession,
          precision: precision.trim() || null,
        }),
      );
      this.notifications.succes('Profil enregistré', 'Vos correspondants verront ces informations.');
      await this.charger();
      return true;
    } catch {
      return false;
    } finally {
      this.enregistrementEnCours.set(false);
    }
  }

  async deposerLaPhoto(fichier: File): Promise<boolean> {
    const corps = new FormData();
    corps.append('fichier', fichier);
    this.enregistrementEnCours.set(true);
    try {
      await firstValueFrom(this.http.post(urlApi('/api/profils/moi/photo'), corps));
      this.notifications.succes(
        'Photo enregistrée',
        "Elle a été recadrée et ré-encodée : les informations de prise de vue, dont le lieu, " +
          "n'ont pas été conservées.",
      );
      await this.charger();
      return true;
    } catch {
      return false;
    } finally {
      this.enregistrementEnCours.set(false);
    }
  }

  async retirerLaPhoto(): Promise<void> {
    try {
      await firstValueFrom(this.http.delete(urlApi('/api/profils/moi/photo')));
      await this.charger();
    } catch {
      // Déjà signalé par l'intercepteur.
    }
  }
}
