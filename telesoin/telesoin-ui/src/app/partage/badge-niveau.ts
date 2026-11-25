import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_DES_NIVEAUX_D_ALERTE, cleDuNiveau } from './libelles-des-niveaux-d-alerte';
import { NiveauAlerte } from './modeles';

/**
 * Badge de priorité d'une alerte.
 *
 * La couleur est un renfort, jamais le seul porteur de l'information : le libellé est toujours
 * écrit, et un indicateur de graduation à quatre segments donne la priorité même sans perception
 * des couleurs. Critère WCAG « utilisation de la couleur ».
 */
@Component({
  selector: 'ts-badge-niveau',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span class="badge" [class]="'ts-badge ts-badge--' + classe()">
      <span class="graduation" aria-hidden="true">
        @for (segment of segments; track segment) {
          <i [class.plein]="segment <= rang()"></i>
        }
      </span>
      {{ libelle() }}
    </span>
  `,
  styles: `
    .badge {
      align-items: center;
    }

    .graduation {
      display: inline-flex;
      gap: 1px;
      margin-right: var(--ts-espace-1);
    }

    .graduation i {
      width: 3px;
      height: 9px;
      border-radius: 1px;
      background: currentColor;
      opacity: 0.25;
    }

    .graduation i.plein {
      opacity: 1;
    }
  `,
})
export class BadgeNiveau {
  readonly niveau = input.required<NiveauAlerte>();

  protected readonly segments = [1, 2, 3, 4] as const;

  private readonly t = libellesDeLEcran(LIBELLES_DES_NIVEAUX_D_ALERTE);

  /** Le libellé que l'établissement donne au niveau (ADR-0108), le livré à défaut. */
  protected readonly libelle = computed(() => this.t(cleDuNiveau(this.niveau())));

  protected readonly classe = computed(() => this.niveau().toLowerCase());

  protected readonly rang = computed(() => {
    switch (this.niveau()) {
      case 'INFORMATION':
        return 1;
      case 'VIGILANCE':
        return 2;
      case 'URGENTE':
        return 3;
      case 'CRITIQUE':
        return 4;
    }
  });
}
