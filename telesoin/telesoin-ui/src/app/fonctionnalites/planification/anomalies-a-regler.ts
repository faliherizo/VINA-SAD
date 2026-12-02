import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal, untracked } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { VueAnomalie, VueAnomalies } from './anomalies-de-planification';
import { LIBELLES_ANOMALIES_A_REGLER } from './libelles-anomalies-a-regler';
import { ServicePlanification } from './service-planification';

type Lecture = { readonly etat: 'chargement' } | { readonly etat: 'illisible' }
  | { readonly etat: 'lue'; readonly valeur: VueAnomalies };

/**
 * Les anomalies de planification de l'équipe affichée, à régler depuis l'agenda (critère 6.7, ADR-0072; US-575,
 * maquette E09) : chacune dit sa raison en mots (« Sans intervenant », « Impossible à placer », « Chevauchement »),
 * son moment, l'intervenant et la raison donnée; « Régler » ouvre son occurrence dans le panneau de l'agenda, où
 * l'assigner, la déplacer ou l'annuler. Relue à chaque changement d'équipe; une lecture en échec le dit, sans
 * toucher à l'agenda.
 */
@Component({
  selector: 'ts-anomalies-a-regler',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: block;
    }

    .anomalies {
      list-style: none;
      margin: var(--ts-espace-2) 0 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .anomalie {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: center;
      justify-content: space-between;
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-left: 4px solid var(--ts-vigilance);
      border-radius: var(--ts-rayon-m);
      min-width: 0;
    }

    .anomalie > span {
      flex: 1 1 14rem;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .meta {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }
  `,
  template: `
    <section class="ts-carte" aria-labelledby="titre-anomalies-a-regler" [attr.aria-busy]="lecture().etat === 'chargement'">
      <div class="ts-carte__entete"><h2 id="titre-anomalies-a-regler">{{ t('ecran.anomalies-a-regler.titre') }}</h2></div>
      <div class="ts-carte__corps">
        @switch (lecture().etat) {
          @case ('chargement') {
            <p class="meta">{{ t('ecran.anomalies-a-regler.chargement') }}</p>
          }
          @case ('illisible') {
            <p class="meta">{{ t('ecran.anomalies-a-regler.illisibles') }}</p>
            <button type="button" class="ts-bouton" (click)="lire()">{{ t('ecran.anomalies-a-regler.reessayer') }}</button>
          }
        }
        @if (releve(); as r) {
          <p class="meta">{{ t('ecran.anomalies-a-regler.du-au', { du: r.du, au: r.au, nombre: r.anomalies.length }) }}</p>
          @if (r.anomalies.length > 0) {
            <ul class="anomalies">
              @for (anomalie of r.anomalies; track anomalie.occurrence + anomalie.nature) {
                <li class="anomalie">
                  <span>
                    <strong>{{ raisonEnMots(anomalie) }} </strong>
                    <span class="meta">{{ momentDe(anomalie) }}@if (anomalie.intervenant) { · {{ anomalie.intervenant }}}@if (anomalie.raison) { · {{ anomalie.raison }}}</span>
                  </span>
                  <button type="button" class="ts-bouton" (click)="regler.emit(anomalie)">
                    {{ t('ecran.anomalies-a-regler.regler') }}<span class="ts-lecteur-ecran"> {{ t('ecran.anomalies-a-regler.regler-l-anomalie', { moment: momentDe(anomalie) }) }}</span>
                  </button>
                </li>
              }
            </ul>
          }
        }
      </div>
    </section>
  `,
})
export class AnomaliesARegler {
  protected readonly t = libellesDeLEcran(LIBELLES_ANOMALIES_A_REGLER);
  private readonly service = inject(ServicePlanification);

  readonly equipe = input.required<string>();
  readonly regler = output<VueAnomalie>();

  protected readonly lecture = signal<Lecture>({ etat: 'chargement' });

  constructor() {
    effect(() => {
      this.equipe();
      untracked(() => void this.lire());
    });
  }

  protected releve(): VueAnomalies | null {
    const lecture = this.lecture();
    return lecture.etat === 'lue' ? lecture.valeur : null;
  }

  /** Relit les anomalies : après un geste sur l'agenda, l'anomalie réglée disparaît de la liste. */
  async lire(): Promise<void> {
    this.lecture.set({ etat: 'chargement' });
    try {
      this.lecture.set({ etat: 'lue', valeur: await this.service.anomalies(this.equipe()) });
    } catch {
      // Le motif du serveur est dit par l'intercepteur; la carte dit qu'elle n'a pas pu lire.
      this.lecture.set({ etat: 'illisible' });
    }
  }

  protected raisonEnMots(anomalie: VueAnomalie): string {
    switch (anomalie.nature) {
      case 'NON_ASSIGNEE':
        return this.t('ecran.anomalies-a-regler.sans-intervenant');
      case 'IMPOSSIBLE_A_PLACER':
        return this.t('ecran.anomalies-a-regler.impossible-a-placer');
      case 'CHEVAUCHEMENT':
        return this.t('ecran.anomalies-a-regler.chevauchement');
      default:
        return anomalie.enClair;
    }
  }

  protected momentDe(anomalie: VueAnomalie): string {
    return this.t('ecran.anomalies-a-regler.moment', { jour: anomalie.debut.slice(0, 10), heure: anomalie.debut.slice(11, 16) });
  }
}
