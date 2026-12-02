import { ChangeDetectionStrategy, Component, effect, inject, input, output, signal } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { LIBELLES_PROPOSITIONS_DE_CONTINUITE } from './libelles-propositions-de-continuite';
import { PropositionDeContinuite, ServiceContinuite } from './service-continuite';

/** Des jours, premier et dernier compris, qu'un geste de continuité vise. */
export interface JoursVises {
  readonly intervenant: string;
  readonly du: string;
  readonly au: string;
}

type EtatDeLaLecture = 'chargement' | 'pret' | 'illisible';

/**
 * Les absences en cours ou à venir d'un intervenant, chacune avec la voie que propose le seuil de son type
 * (US-584, critères 2.7, 5.5 et 5.12, ADR-0186) : le transfert temporaire de la charge au-delà du seuil, la
 * réaffectation intervention par intervention en deçà, le jour en cours toujours à l'intervention.
 *
 * <p>Rien ne se fait ici : chaque bouton prépare le geste dans l'écran — le formulaire de transfert rempli, ou la
 * liste des interventions de la période —, et le pilotage confirme.
 */
@Component({
  selector: 'ts-propositions-de-continuite',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [STYLES_DES_HORAIRES],
  template: `
    <section aria-labelledby="titre-propositions" [attr.aria-busy]="etat() === 'chargement'">
      <h3 id="titre-propositions">{{ t('ecran.propositions-de-continuite.titre', { intervenant: intervenant() }) }}</h3>
      @switch (etat()) {
        @case ('chargement') {
          <p class="detail">{{ t('ecran.propositions-de-continuite.chargement') }}</p>
        }
        @case ('illisible') {
          <p class="erreur" role="alert">{{ t('ecran.propositions-de-continuite.illisible') }}</p>
          <button type="button" class="ts-bouton" (click)="lire()">{{ t('ecran.propositions-de-continuite.reessayer') }}</button>
        }
        @default {
          <ul class="liste">
            @for (proposition of propositions(); track proposition.absence) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ t('ecran.propositions-de-continuite.absence', { type: proposition.type.libelle, du: proposition.du, au: proposition.au, jours: proposition.jours, seuil: proposition.seuil }) }}
                  </p>
                  @if (proposition.transfererDu && proposition.transfererAu) {
                    <p class="detail">
                      {{ t('ecran.propositions-de-continuite.voie-transfert', { du: proposition.transfererDu, au: proposition.transfererAu }) }}
                      @if (proposition.reaffecterDu) {
                        {{ t('ecran.propositions-de-continuite.aujourd-hui') }}
                      }
                    </p>
                  } @else {
                    <p class="detail">{{ t('ecran.propositions-de-continuite.voie-reaffectation') }}</p>
                  }
                </div>
                <div class="actions">
                  @if (proposition.transfererDu && proposition.transfererAu) {
                    <button type="button" class="ts-bouton ts-bouton--principal"
                            (click)="preparerLeTransfert.emit({ intervenant: proposition.intervenant, du: proposition.transfererDu, au: proposition.transfererAu })">
                      {{ t('ecran.propositions-de-continuite.preparer-transfert', { intervenant: proposition.intervenant, du: proposition.transfererDu, au: proposition.transfererAu }) }}
                    </button>
                  }
                  @if (proposition.reaffecterDu && proposition.reaffecterAu) {
                    <button type="button" class="ts-bouton"
                            (click)="reaffecter.emit({ intervenant: proposition.intervenant, du: proposition.reaffecterDu, au: proposition.reaffecterAu })">
                      {{ t('ecran.propositions-de-continuite.reaffecter', { intervenant: proposition.intervenant, du: proposition.reaffecterDu, au: proposition.reaffecterAu }) }}
                    </button>
                  }
                </div>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.propositions-de-continuite.aucune') }}</li>
            }
          </ul>
          @if (propositions().length) {
            <p class="detail">{{ t('ecran.propositions-de-continuite.rien-sans-confirmation') }}</p>
          }
        }
      }
    </section>
  `,
})
export class PropositionsDeContinuite {
  protected readonly t = libellesDeLEcran(LIBELLES_PROPOSITIONS_DE_CONTINUITE);
  private readonly service = inject(ServiceContinuite);

  /** L'intervenant dont on lit les absences; chaque changement relit. */
  readonly intervenant = input.required<string>();
  /** Le transfert temporaire proposé, à préparer dans le formulaire de transfert. */
  readonly preparerLeTransfert = output<JoursVises>();
  /** Les jours à réaffecter intervention par intervention. */
  readonly reaffecter = output<JoursVises>();

  protected readonly propositions = signal<readonly PropositionDeContinuite[]>([]);
  protected readonly etat = signal<EtatDeLaLecture>('chargement');

  constructor() {
    effect(() => {
      this.intervenant();
      void this.lire();
    });
  }

  protected async lire(): Promise<void> {
    this.etat.set('chargement');
    try {
      this.propositions.set(await this.service.propositions(this.intervenant()));
      this.etat.set('pret');
    } catch {
      this.etat.set('illisible');
    }
  }
}
