import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_APERCU_DU_DOSSIER } from './libelles-apercu-du-dossier';

/** Ce qu'une carte sait de sa lecture : en cours, faite (avec sa valeur), ou impossible. */
export type Lecture<T> =
  | { readonly etat: 'chargement' }
  | { readonly etat: 'lue'; readonly valeur: T }
  | { readonly etat: 'illisible' };

/**
 * Une carte de l'aperçu (maquette E05 ⑤) : un titre, un résumé, et le lien vers l'onglet ou l'écran qui détaille.
 *
 * <p>Une carte qui ne peut être lue le dit avec sa raison, à sa place : les autres cartes restent lisibles.
 */
@Component({
  selector: 'ts-carte-de-l-apercu',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <section class="ts-carte carte" [attr.aria-labelledby]="cle()">
      <div class="ts-carte__entete">
        <h2 [id]="cle()">{{ titre() }}</h2>
      </div>
      <div class="ts-carte__corps corps" [attr.aria-busy]="etat() === 'chargement'">
        @switch (etat()) {
          @case ('chargement') {
            <div class="ts-squelette squelette"></div>
            <p class="ts-lecteur-ecran">{{ t('ecran.apercu-du-dossier.chargement') }}</p>
          }
          @case ('illisible') {
            <p class="discret">{{ illisible() }}</p>
          }
          @default {
            <ng-content />
          }
        }
        <a class="lien" [routerLink]="lien()">{{ libelleDuLien() }}</a>
      </div>
    </section>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .carte {
      height: 100%;
    }

    h2 {
      margin: 0;
      font-size: var(--ts-taille-l);
    }

    .corps {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .squelette {
      height: 4rem;
    }

    .discret {
      margin: 0;
      color: var(--ts-texte-attenue);
    }

    .lien {
      display: inline-flex;
      align-items: center;
      align-self: flex-start;
      min-height: var(--ts-cible-min);
    }
  `,
})
export class CarteDeLApercu {
  protected readonly t = libellesDeLEcran(LIBELLES_APERCU_DU_DOSSIER);

  /** Identifiant du titre, unique dans la page. */
  readonly cle = input.required<string>();
  readonly titre = input.required<string>();
  readonly etat = input.required<Lecture<unknown>['etat']>();
  readonly illisible = input.required<string>();
  readonly lien = input.required<readonly string[] | string>();
  readonly libelleDuLien = input.required<string>();
}
