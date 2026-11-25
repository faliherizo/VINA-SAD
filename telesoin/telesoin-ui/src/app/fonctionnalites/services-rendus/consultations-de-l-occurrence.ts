import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CONSULTATIONS_DE_L_OCCURRENCE } from './libelles-consultations-de-l-occurrence';

/** Une consultation consignée au dossier de santé; l'heure est locale à l'établissement. */
export interface ConsultationTenue {
  readonly consultation: string;
  readonly realiseeA: string;
  readonly motif: string;
  readonly auteur: string;
}

export interface ConsultationsDeLOccurrence {
  readonly occurrence: string;
  readonly reliees: readonly ConsultationTenue[];
  readonly candidates: readonly ConsultationTenue[];
}

/**
 * Les consultations consignées qui réalisent une occurrence planifiée (critère 5.8, ADR-0076) : celles de l'usager,
 * closes, le jour de l'occurrence, se relient à elle — le réalisé se suit jusqu'au dossier de santé.
 */
@Component({
  selector: 'ts-consultations-de-l-occurrence',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (consultations(); as c) {
      @if (c.reliees.length || c.candidates.length) {
        <section class="ts-carte" aria-labelledby="titre-consultations-occurrence">
          <div class="ts-carte__entete">
            <h2 id="titre-consultations-occurrence">{{ t('ecran.consultations-de-l-occurrence.consultations-consignees-ce-jour') }}</h2>
          </div>
          <div class="ts-carte__corps">
            @if (c.reliees.length) {
              <ul class="consultations" [attr.aria-label]="t('ecran.consultations-de-l-occurrence.consultations-reliees-a-l-occurrence')">
                @for (une of c.reliees; track une.consultation) {
                  <li>{{ t('ecran.consultations-de-l-occurrence.reliee', { description: description(une) }) }}</li>
                }
              </ul>
            }
            @if (c.candidates.length) {
              <ul class="consultations" [attr.aria-label]="t('ecran.consultations-de-l-occurrence.consultations-a-relier')">
                @for (une of c.candidates; track une.consultation) {
                  <li>
                    {{ description(une) }}
                    <button type="button" class="ts-bouton" [disabled]="enCours()"
                            [attr.aria-label]="t('ecran.consultations-de-l-occurrence.relier-la-consultation', { heure: heure(une.realiseeA) })" (click)="relier(une)">
                      {{ t('ecran.consultations-de-l-occurrence.relier') }}
                    </button>
                  </li>
                }
              </ul>
            }
          </div>
        </section>
      }
    }
  `,
  styles: `
    .consultations { margin: 0; padding-left: var(--ts-espace-4); display: grid; gap: var(--ts-espace-2); }
    .consultations li { overflow-wrap: anywhere; }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class ConsultationsDeLOccurrenceEncart implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_CONSULTATIONS_DE_L_OCCURRENCE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  readonly occurrence = input.required<string>();

  protected readonly consultations = signal<ConsultationsDeLOccurrence | null>(null);
  protected readonly enCours = signal(false);

  private url(): string {
    return urlApi(`/api/services-rendus/occurrences/${encodeURIComponent(this.occurrence())}/consultations`);
  }

  async ngOnInit(): Promise<void> {
    try {
      this.consultations.set(await firstValueFrom(this.http.get<ConsultationsDeLOccurrence>(this.url())));
    } catch {
      // Sans droit sur le dossier de santé, ou sans usager, l'encart ne s'affiche pas.
      this.consultations.set(null);
    }
  }

  protected heure(local: string): string {
    return local.slice(11, 16);
  }

  protected description(une: ConsultationTenue): string {
    const motif = une.motif ? ` — ${une.motif}` : '';
    return this.t('ecran.consultations-de-l-occurrence.consultation', { heure: this.heure(une.realiseeA), auteur: une.auteur, motif });
  }

  protected async relier(une: ConsultationTenue): Promise<void> {
    this.enCours.set(true);
    try {
      this.consultations.set(await firstValueFrom(this.http.post<ConsultationsDeLOccurrence>(this.url(),
        { consultation: une.consultation })));
      this.notifications.succes(this.t('ecran.consultations-de-l-occurrence.consultation-reliee'), this.t('ecran.consultations-de-l-occurrence.la-consultation-est-reliee-a-l-occurrence'));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    } finally {
      this.enCours.set(false);
    }
  }
}
