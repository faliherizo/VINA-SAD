import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_DE_LA_COQUILLE } from '../noyau/libelles-de-la-coquille';
import { NavigationOfferte } from '../noyau/navigation-offerte';

/**
 * Fil d'Ariane des pages de second niveau (US-568, maquette § 3) : la rubrique, la destination qui contient la
 * page quand on est plus bas, puis la page elle-même, sans lien (`aria-current="page"`).
 *
 * <p>Il ne porte pas de titre : le premier `h1` reste celui de la page, qui suit.
 */
@Component({
  selector: 'ts-fil-d-ariane',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    @if (navigation.filDAriane().length > 0) {
      <nav class="fil" [attr.aria-label]="t('coquille.fil-d-ariane')">
        <ol class="fil__liste">
          @for (maillon of navigation.filDAriane(); track $index) {
            <li class="fil__maillon">
              @if (maillon.lien) {
                <a class="fil__lien" [routerLink]="maillon.lien">{{ maillon.libelle }}</a>
                <span class="fil__separateur" aria-hidden="true">›</span>
              } @else {
                <span aria-current="page">{{ maillon.libelle }}</span>
              }
            </li>
          }
        </ol>
      </nav>
    }
  `,
  styles: `
    .fil {
      margin-bottom: var(--ts-espace-3);
    }

    .fil__liste {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: 0 var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .fil__maillon {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-width: 0;
      overflow-wrap: anywhere;
    }

    /* Cible de 44 px en hauteur : le fil se manipule aussi au doigt. */
    .fil__lien {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      color: var(--ts-accent);
    }
  `,
})
export class FilDAriane {
  protected readonly t = libellesDeLEcran(LIBELLES_DE_LA_COQUILLE);
  protected readonly navigation = inject(NavigationOfferte);
}
