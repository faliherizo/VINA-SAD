import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, input, output, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';

/** Un appel tenu avec l'usager; heures locales à l'établissement, nulles si l'appel n'a pas abouti. */
export interface AppelTenu {
  readonly appel: string;
  readonly ouvertA: string;
  readonly debut: string | null;
  readonly fin: string | null;
  readonly minutes: number | null;
  readonly avecVideo: boolean;
}

export interface AppelsDeLOccurrence {
  readonly occurrence: string;
  readonly relies: readonly AppelTenu[];
  readonly candidats: readonly AppelTenu[];
}

/** Les heures d'une conversation, à reprendre dans le constat. */
export interface HeuresDeLAppel {
  readonly debut: string;
  readonly fin: string;
  readonly minutes: number;
}

/**
 * Les appels qui réalisent une occurrence planifiée (critère 5.8, ADR-0074) : ceux tenus avec l'usager le jour de
 * l'occurrence se relient à elle, et les heures de la conversation se reprennent dans le constat du service rendu.
 */
@Component({
  selector: 'ts-appels-de-l-occurrence',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (appels(); as a) {
      @if (a.relies.length || a.candidats.length) {
        <section class="ts-carte" aria-labelledby="titre-appels-occurrence">
          <div class="ts-carte__entete"><h2 id="titre-appels-occurrence">Appels avec l'usager ce jour-là</h2></div>
          <div class="ts-carte__corps">
            @if (a.relies.length) {
              <ul class="appels" aria-label="Appels reliés à l'occurrence">
                @for (appel of a.relies; track appel.appel) {
                  <li>
                    Relié : {{ description(appel) }}
                    @if (appel.debut && appel.fin && appel.minutes !== null) {
                      <button type="button" class="ts-bouton"
                              (click)="heures.emit({ debut: appel.debut, fin: appel.fin, minutes: appel.minutes })">
                        Reprendre ces heures
                      </button>
                    }
                  </li>
                }
              </ul>
            }
            @if (a.candidats.length) {
              <ul class="appels" aria-label="Appels à relier">
                @for (appel of a.candidats; track appel.appel) {
                  <li>
                    {{ description(appel) }}
                    <button type="button" class="ts-bouton" [disabled]="enCours()"
                            [attr.aria-label]="'Relier l’appel ouvert à ' + heure(appel.ouvertA)" (click)="relier(appel)">
                      Relier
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
    .appels { margin: 0; padding-left: var(--ts-espace-4); display: grid; gap: var(--ts-espace-2); }
    .appels li { overflow-wrap: anywhere; }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class AppelsDeLOccurrenceEncart implements OnInit {
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  readonly occurrence = input.required<string>();
  /** Les heures d'une conversation reliée, que l'écran reprend dans le constat. */
  readonly heures = output<HeuresDeLAppel>();

  protected readonly appels = signal<AppelsDeLOccurrence | null>(null);
  protected readonly enCours = signal(false);

  private url(): string {
    return urlApi(`/api/services-rendus/occurrences/${encodeURIComponent(this.occurrence())}/appels`);
  }

  async ngOnInit(): Promise<void> {
    try {
      this.appels.set(await firstValueFrom(this.http.get<AppelsDeLOccurrence>(this.url())));
    } catch {
      // Sans droit sur les appels, ou sans usager, l'encart ne s'affiche pas.
      this.appels.set(null);
    }
  }

  protected heure(local: string): string {
    return local.slice(11, 16);
  }

  protected description(appel: AppelTenu): string {
    const genre = appel.avecVideo ? 'Appel vidéo' : 'Appel audio';
    return appel.debut && appel.fin
      ? `${genre} de ${this.heure(appel.debut)} à ${this.heure(appel.fin)} (${appel.minutes} min)`
      : `${genre} ouvert à ${this.heure(appel.ouvertA)}, sans conversation`;
  }

  protected async relier(appel: AppelTenu): Promise<void> {
    this.enCours.set(true);
    try {
      this.appels.set(await firstValueFrom(this.http.post<AppelsDeLOccurrence>(this.url(), { appel: appel.appel })));
      this.notifications.succes('Appel relié', 'L’appel est relié à l’occurrence.');
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    } finally {
      this.enCours.set(false);
    }
  }
}
