import { ChangeDetectionStrategy, Component, effect, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { NotificationsPoussees } from './notifications-poussees';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_ZONE_DES_NOTIFICATIONS } from './libelles-zone-des-notifications';
import { regionDuDocument } from '../noyau/formats-regionaux';

/**
 * Zone des notifications poussées (critères 6.5 et 6.7 du Devis, ADR-0095) : le répartiteur y voit
 * qu'une intervention reste à planifier, l'intervenant que sa tournée a changé, sur l'écran où il
 * se trouve.
 *
 * <p>Elle est dans le flux de la page, sous l'en-tête, et non posée par-dessus : une zone flottante
 * recouvrirait ce qui se trouve dessous. Sans notification, rien n'est visible — seule la région
 * polie demeure, pour annoncer l'arrivée suivante sans déplacer le focus.
 */
@Component({
  selector: 'ts-notifications-poussees',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  styles: `
    .zone {
      margin: 0;
      padding: var(--ts-espace-3) var(--ts-espace-4);
      border-bottom: 1px solid var(--ts-bordure-forte);
      background: var(--ts-surface-attenuee);
      color: var(--ts-texte);
      font-size: var(--ts-taille-s);
    }

    .zone__titre {
      margin: 0 0 var(--ts-espace-2);
      font-weight: var(--ts-graisse-moyenne);
    }

    .zone__liste {
      display: grid;
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .notification {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2) var(--ts-espace-4);
    }

    .notification__texte {
      flex: 1 1 18rem;
      min-width: 0;
      margin: 0;
      overflow-wrap: anywhere;
    }

    .notification__actions {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .notification__actions a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      font-weight: var(--ts-graisse-moyenne);
    }
  `,
  template: `
    <p class="ts-lecteur-ecran" role="status" aria-live="polite">{{ service.annonce() }}</p>
    @if (service.visibles().length > 0) {
      <section class="zone" [attr.aria-label]="t('ecran.zone-des-notifications.notifications')">
        <p class="zone__titre">{{ t('ecran.zone-des-notifications.notifications') }}</p>
        <ul class="zone__liste">
          @for (notification of service.visibles(); track notification.identifiant) {
            <li class="notification">
              <p class="notification__texte">
                <strong>{{ notification.titre }}</strong> — {{ notification.corps }}
                <time [attr.datetime]="notification.le">({{ heure(notification.le) }})</time>
              </p>
              <span class="notification__actions">
                <a [routerLink]="notification.lien" [attr.aria-label]="t('ecran.zone-des-notifications.ouvrir', { notification: notification.titre })">{{ t('ecran.zone-des-notifications.ouvrir-2') }}</a>
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-label]="t('ecran.zone-des-notifications.masquer', { notification: notification.titre })"
                  (click)="service.masquer(notification.identifiant)"
                >
                  {{ t('ecran.zone-des-notifications.masquer-2') }}
                </button>
              </span>
            </li>
          }
        </ul>
      </section>
    }
  `,
})
export class ZoneDesNotifications {
  protected readonly t = libellesDeLEcran(LIBELLES_ZONE_DES_NOTIFICATIONS);
  protected readonly service = inject(NotificationsPoussees);
  private readonly contexte = inject(ContexteUtilisateur);

  private readonly suivi = effect(() => {
    this.contexte.utilisateur();
    void this.service.demarrer();
  });

  /** « 24 novembre, 9 h 15 », à l'heure de l'établissement que rend le serveur. */
  protected heure(le: string): string {
    const [jour, horaire] = le.split('T');
    const [annee, mois, quantieme] = (jour ?? '').split('-').map(Number);
    const [heures, minutes] = (horaire ?? '').split(':');
    const region = regionDuDocument();
    const date = new Date(Date.UTC(annee || 1970, (mois || 1) - 1, quantieme || 1, Number(heures ?? 0), Number(minutes ?? 0)));
    const enLettres = new Intl.DateTimeFormat(region, { day: 'numeric', month: 'long', timeZone: 'UTC' }).format(date);
    // ADR-0121 : « 9 h 15 » en français, l'heure de la région servie ailleurs.
    return region === 'fr-CA'
      ? `${enLettres}, ${Number(heures ?? 0)} h ${minutes ?? '00'}`
      : `${enLettres}, ${new Intl.DateTimeFormat(region, { hour: 'numeric', minute: '2-digit', timeZone: 'UTC' }).format(date)}`;
  }
}
