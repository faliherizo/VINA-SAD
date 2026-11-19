import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { Jour, periodesEnClair } from './service-horaires';
import { STYLES_DES_HORAIRES } from './styles-horaires';

/**
 * La semaine d'un intervenant, une entrée par jour (critère 5.1, ADR-0033) : une liste et non une grille,
 * pour rester lisible et navigable sur un téléphone. Chaque jour dit son statut en toutes lettres, ses
 * heures disponibles et ses absences; les heures sont celles du fuseau de l'établissement.
 */
@Component({
  selector: 'ts-semaine-de-l-intervenant',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: [STYLES_DES_HORAIRES],
  template: `
    <ol class="jours" [attr.aria-label]="libelle()">
      @for (jour of jours(); track jour.date) {
        <li class="jour" [attr.data-statut]="jour.statut">
          <div class="ligne__principal">
            <h3 class="jour__titre">{{ jour.libelle }}</h3>
            <p class="statut">{{ jour.libelleStatut }}</p>
            <p class="detail">Heures disponibles : {{ heures(jour) }}</p>
            @for (absence of jour.absences; track $index) {
              <p class="detail">Absence ({{ absence.type }}) : {{ absence.debut }} – {{ absence.fin }}</p>
            }
          </div>
        </li>
      }
    </ol>
  `,
})
export class SemaineDeLIntervenant {
  readonly jours = input.required<readonly Jour[]>();
  readonly libelle = input('Jours de la semaine');

  protected heures(jour: Jour): string {
    return periodesEnClair(jour.disponibles);
  }
}
