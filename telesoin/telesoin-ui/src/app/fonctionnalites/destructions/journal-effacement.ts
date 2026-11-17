import { DatePipe, DecimalPipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, input } from '@angular/core';

import { VueExecution } from './modeles-destruction';

/**
 * Journal d'effacement d'une instruction exécutée (annexe 10.23.06 A) : qui, quand, comment, et,
 * table par table, ce qui a été effacé ou laissé — le même contenu que l'attestation, à l'écran.
 */
@Component({
  selector: 'ts-journal-effacement',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, DecimalPipe],
  template: `
    <p class="resume">
      Exécutée par <strong>{{ execution().executeePar }}</strong> le {{ execution().fin | date: 'yyyy-MM-dd HH:mm:ss' }} —
      {{ execution().lignesEffacees | number: '1.0-0' }} ligne(s) effacée(s) dans {{ execution().operations.length }} table(s).
      Journal conservé jusqu’au {{ execution().conserverJusquAu }} au moins.
    </p>
    <p class="methode">{{ execution().methode }}</p>
    <details>
      <summary>Journal d’effacement — {{ intitule() }}</summary>
      <div class="tableau-defilant">
        <table>
          <caption class="ts-lecteur-ecran">Tables effacées — {{ intitule() }}</caption>
          <thead>
            <tr>
              <th scope="col">Table</th>
              <th scope="col">Lignes effacées</th>
              <th scope="col">Restantes</th>
              <th scope="col">Empreinte SHA-256</th>
            </tr>
          </thead>
          <tbody>
            @for (operation of execution().operations; track operation.table) {
              <tr>
                <td>{{ operation.table }}</td>
                <td class="ts-chiffres">{{ operation.lignes }}</td>
                <td class="ts-chiffres">{{ operation.restantes }}</td>
                <td><code class="empreinte">{{ operation.empreinte }}</code></td>
              </tr>
            }
          </tbody>
        </table>
      </div>
      <h4 class="sous-titre">Tables conservées, et pourquoi</h4>
      <ul class="conservees">
        @for (conservation of execution().conservations; track conservation.table) {
          <li><strong>{{ conservation.table }}</strong> : {{ conservation.motif }}</li>
        } @empty {
          <li>Aucune table de la portée n’a été conservée.</li>
        }
      </ul>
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
  readonly execution = input.required<VueExecution>();
  /** Ce qui distingue ce journal des autres de la page, pour les intitulés accessibles. */
  readonly intitule = input.required<string>();
}
