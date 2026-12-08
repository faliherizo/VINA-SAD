import { DateRegionale, NombreRegional } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { VueExecution } from './modeles-destruction';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_JOURNAL_EFFACEMENT } from './libelles-journal-effacement';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

/**
 * Journal d'effacement d'une instruction exécutée (annexe 10.23.06 A) : qui, quand, comment, et,
 * table par table, ce qui a été effacé ou laissé — le même contenu que l'attestation, à l'écran.
 */
@Component({
  selector: 'ts-journal-effacement',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, DateRegionale, NombreRegional],
  template: `
    <p class="resume">
      {{ t('ecran.journal-effacement.executee') }} <strong>{{ execution().executeePar }}</strong> {{ t('ecran.journal-effacement.le-ligne-s-effacee-s-dans-table-s-journal', { fin: (execution().fin | date: 'yyyy-MM-dd HH:mm:ss'), lignesEffacees: (execution().lignesEffacees | number: '1.0-0'), operations: execution().operations.length, conserverJusquAu: execution().conserverJusquAu }) }}
    </p>
    <p class="methode">{{ execution().methode }}</p>
    <details>
      <summary>{{ t('ecran.journal-effacement.journal-d-effacement', { intitule: intitule() }) }}</summary>
      <div class="tableau-defilant">
        <table>
          <caption class="ts-lecteur-ecran">{{ t('ecran.journal-effacement.tables-effacees', { intitule: intitule() }) }}</caption>
          <thead>
            <tr>
              <th scope="col">{{ t('ecran.journal-effacement.table') }}</th>
              <th scope="col">{{ t('ecran.journal-effacement.lignes-effacees') }}</th>
              <th scope="col">{{ t('ecran.journal-effacement.restantes') }}</th>
              <th scope="col">{{ t('ecran.journal-effacement.empreinte-sha-256') }}</th>
            </tr>
          </thead>
          <tbody>
            @for (operation of pagesDesOperations.elements(); track operation.table) {
              <tr>
                <td>{{ operation.table }}</td>
                <td class="ts-chiffres">{{ operation.lignes }}</td>
                <td class="ts-chiffres">{{ operation.restantes }}</td>
                <td><code class="empreinte">{{ operation.empreinte }}</code></td>
              </tr>
            }
          </tbody>
        </table>
        <ts-pagination [pagination]="pagesDesOperations" [objet]="t('ecran.journal-effacement.table')" />
      </div>
      <h4 class="sous-titre">{{ t('ecran.journal-effacement.tables-conservees-et-pourquoi') }}</h4>
      <ul class="conservees">
        @for (conservation of pagesDesConservations.elements(); track conservation.table) {
          <li><strong>{{ conservation.table }}</strong> : {{ conservation.motif }}</li>
        } @empty {
          <li>{{ t('ecran.journal-effacement.aucune-table-de-la-portee-n-a-ete-conservee') }}</li>
        }
      </ul>
      <ts-pagination [pagination]="pagesDesConservations" [objet]="t('ecran.journal-effacement.tables-conservees-et-pourquoi')" />
    </details>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .resume,
    .methode {
      margin: var(--ts-espace-2) 0 0;
    }

    .methode {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    summary {
      cursor: pointer;
      min-height: 2.75rem;
      display: flex;
      align-items: center;
      margin-top: var(--ts-espace-2);
    }

    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }

    /* Une empreinte est un seul mot de 64 signes : sans coupure, elle déborderait sur téléphone. */
    .empreinte {
      overflow-wrap: anywhere;
    }

    .sous-titre {
      margin: var(--ts-espace-3) 0 0;
      font-size: var(--ts-taille-s);
    }

    .conservees {
      margin: var(--ts-espace-2) 0 0;
      padding-left: var(--ts-espace-4);
      font-size: var(--ts-taille-s);
    }
  `,
})
export class JournalEffacement {
  protected readonly t = libellesDeLEcran(LIBELLES_JOURNAL_EFFACEMENT);
  protected readonly pagesDesConservations = new PaginationLocale(() => this.execution().conservations);
  protected readonly pagesDesOperations = new PaginationLocale(() => this.execution().operations);
  readonly execution = input.required<VueExecution>();
  /** Ce qui distingue ce journal des autres de la page, pour les intitulés accessibles. */
  readonly intitule = input.required<string>();
}
