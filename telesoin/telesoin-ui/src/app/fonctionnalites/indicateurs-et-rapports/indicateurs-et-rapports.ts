import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { Extraction } from '../extraction/extraction';
import { CiblesDeSanteQuebec } from '../rapports/cibles-d-indicateurs';
import { ConstructeurDeRapports } from '../rapports/constructeur-de-rapports';
import { DictionnaireDeDonneesEcran } from '../rapports/dictionnaire-de-donnees';
import { Rapports } from '../rapports/rapports';
import { TableauxDeBord } from '../tableaux-de-bord/tableaux-de-bord';
import { Utilisation } from '../utilisation/utilisation';
import { LIBELLES_INDICATEURS_ET_RAPPORTS } from './libelles-indicateurs-et-rapports';
import { VueDesIndicateurs, vuesDesIndicateursOffertes } from './vues-des-indicateurs';

/**
 * Page « Indicateurs et rapports » (critères 11.1 à 11.3, addenda Q33; US-579, maquette E14) : les cibles de Santé
 * Québec en tête, puis les rapports, le constructeur, les tableaux de bord, le dictionnaire de données, l'extraction et
 * l'utilisation — chaque écran gardé à son adresse et rendu tel quel.
 *
 * <p>Les vues sont des liens de navigation (`aria-current="page"`), non un `tablist` : chaque vue est une page, comme
 * aux pages Demandes et Horaires (US-574, US-576). Une vue non offerte n'est pas montrée; la barre entière disparaît
 * quand une seule l'est.
 */
@Component({
  selector: 'ts-indicateurs-et-rapports',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    CiblesDeSanteQuebec,
    ConstructeurDeRapports,
    DictionnaireDeDonneesEcran,
    Extraction,
    Rapports,
    RouterLink,
    TableauxDeBord,
    Utilisation,
  ],
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    nav ul {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1);
      margin: 0;
      padding: 0;
      list-style: none;
      border-bottom: 1px solid var(--ts-bordure);
    }

    nav a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      padding: 0 var(--ts-espace-3);
      color: var(--ts-texte-attenue);
      text-decoration: none;
      border-bottom: 3px solid transparent;
    }

    nav a:hover {
      color: var(--ts-texte);
      background: var(--ts-surface-survol);
    }

    /* La vue active se reconnaît à sa graisse et à son trait, non à sa seule couleur (WCAG 1.4.1). */
    nav a[aria-current='page'] {
      color: var(--ts-accent-fort);
      font-weight: var(--ts-graisse-forte);
      border-bottom-color: var(--ts-accent);
    }

    .contenu {
      min-width: 0;
    }
  `,
  template: `
    @if (vues().length > 1) {
      <nav [attr.aria-label]="t('ecran.indicateurs-et-rapports.vues')">
        <ul>
          @for (offerte of vues(); track offerte.vue) {
            <li>
              <a [routerLink]="offerte.chemin" [attr.aria-current]="offerte.vue === vue() ? 'page' : null">{{ nomDeLaVue(offerte.vue) }}</a>
            </li>
          }
        </ul>
      </nav>
    }

    <div class="contenu">
      @switch (vue()) {
        @case ('cibles') { <ts-cibles-d-indicateurs [onglet]="true" /> }
        @case ('constructeur') { <ts-constructeur-de-rapports /> }
        @case ('tableaux-de-bord') { <ts-tableaux-de-bord /> }
        @case ('dictionnaire') { <ts-dictionnaire-de-donnees /> }
        @case ('extraction') { <ts-extraction /> }
        @case ('utilisation') { <ts-utilisation /> }
        @default { <ts-rapports /> }
      }
    </div>
  `,
})
export class IndicateursEtRapports {
  protected readonly t = libellesDeLEcran(LIBELLES_INDICATEURS_ET_RAPPORTS);
  private readonly navigation = inject(NavigationOfferte);

  /** La vue affichée, alimentée par les données de la route (`withComponentInputBinding()`). */
  readonly vue = input<VueDesIndicateurs>('rapports');

  protected readonly vues = computed(() => vuesDesIndicateursOffertes((chemin) => this.navigation.estOffert(chemin)));

  protected nomDeLaVue(vue: VueDesIndicateurs): string {
    return this.t(`ecran.indicateurs-et-rapports.vue.${vue}`);
  }
}
