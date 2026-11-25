import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, inject, input, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_ANOMALIES_DE_PLANIFICATION } from './libelles-anomalies-de-planification';

/** Une anomalie de planification; les heures sont locales à l'établissement. */
export interface VueAnomalie {
  readonly occurrence: string;
  readonly jour: string;
  readonly debut: string;
  readonly lieu: string | null;
  readonly nature: string;
  readonly enClair: string;
  readonly intervenant: string | null;
  readonly autre: string | null;
  readonly raison: string | null;
}

export interface VueAnomalies {
  readonly du: string;
  readonly au: string;
  readonly anomalies: readonly VueAnomalie[];
}

/**
 * Les anomalies de planification d'une équipe, signalées à ses responsables (critère 6.7, ADR-0072) : interventions
 * prévues que personne ne tient, que le plan de routes n'a pas pu placer (avec sa raison), et chevauchements d'un même
 * intervenant, sur les sept jours à compter d'aujourd'hui. Chaque anomalie se dit en mots.
 */
@Component({
  selector: 'ts-anomalies-de-planification',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="ts-carte" aria-labelledby="titre-anomalies">
      <div class="ts-carte__entete"><h2 id="titre-anomalies">{{ t('ecran.anomalies-de-planification.anomalies-de-planification') }}</h2></div>
      <div class="ts-carte__corps">
        <p class="precision">
          {{ t('ecran.anomalies-de-planification.interventions-prevues-sans-intervenant') }}
        </p>
        <button type="button" class="ts-bouton" [disabled]="!equipe()" (click)="relever()">{{ t('ecran.anomalies-de-planification.relever-les-anomalies') }}</button>
        @if (releve(); as r) {
          <p role="status" class="etat">{{ t('ecran.anomalies-de-planification.du-au-anomalie', { du: r.du, au: r.au, anomalies: r.anomalies.length }) }}</p>
          @if (r.anomalies.length) {
            <ul class="anomalies" [attr.aria-label]="t('ecran.anomalies-de-planification.anomalies-de-planification')">
              @for (anomalie of r.anomalies; track anomalie.occurrence + anomalie.nature) {
                <li>
                  <strong>{{ jourEtHeure(anomalie.debut) }}</strong> — {{ anomalie.lieu ?? t('ecran.anomalies-de-planification.lieu-inconnu') }} :
                  {{ anomalie.enClair }}@if (anomalie.intervenant) {, {{ anomalie.intervenant }}}@if (anomalie.autre) {
                  {{ t('ecran.anomalies-de-planification.avec-l-intervention', { jourEtHeure: jourEtHeure(anomalie.autre) }) }}}@if (anomalie.raison) { — {{ anomalie.raison }}}.
                </li>
              }
            </ul>
          }
        }
      </div>
    </section>
  `,
  styles: `
    .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0 0 var(--ts-espace-2); }
    .etat { margin: var(--ts-espace-2) 0 0; }
    .anomalies { margin: var(--ts-espace-2) 0 0; padding-left: var(--ts-espace-4); overflow-wrap: anywhere; }
    section { margin: var(--ts-espace-3) 0; }
  `,
})
export class AnomaliesDePlanification {
  protected readonly t = libellesDeLEcran(LIBELLES_ANOMALIES_DE_PLANIFICATION);
  private readonly http = inject(HttpClient);

  /** L'équipe dont on relève les anomalies. */
  readonly equipe = input.required<string>();

  protected readonly releve = signal<VueAnomalies | null>(null);

  protected jourEtHeure(local: string): string {
    return this.t('ecran.anomalies-de-planification.a', { slice: local.slice(0, 10), slice2: local.slice(11, 16) });
  }

  protected async relever(): Promise<void> {
    try {
      this.releve.set(await firstValueFrom(this.http.get<VueAnomalies>(
        urlApi(`/api/planification/equipes/${encodeURIComponent(this.equipe())}/anomalies`))));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
      this.releve.set(null);
    }
  }
}
