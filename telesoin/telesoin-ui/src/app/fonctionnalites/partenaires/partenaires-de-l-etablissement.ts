import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { LIBELLES_PARTENAIRES_DE_L_ETABLISSEMENT } from './libelles-partenaires-de-l-etablissement';
import { MandatsDesPartenaires } from './mandats-des-partenaires';
import { RepertoireDesPartenaires } from './repertoire-des-partenaires';

/** Les vues de la page, chacune à son adresse (maquette E13 a ③). */
export type VueDesPartenaires = 'repertoire' | 'mandats';

const VUES: readonly { readonly vue: VueDesPartenaires; readonly chemin: string }[] = [
  { vue: 'repertoire', chemin: '/partenaires' },
  { vue: 'mandats', chemin: '/mandats-partenaires' },
];

/**
 * Page « Partenaires » côté établissement (critères 8.1, 8.3 à 8.6; US-578, maquette E13 a) : le répertoire — fiches,
 * ententes, comptes du portail, disponibilités — et les mandats en cours — messages, signalements, pièces ouvertes au
 * partenaire, pièces qu'il dépose en quarantaine, services déclarés hors plan —, deux écrans existants gardés à leur
 * adresse et rendus tels quels.
 *
 * <p>Les vues sont des liens de navigation (`aria-current`), non un `tablist` : chacune est une page, comme les vues
 * des demandes (US-574) et des horaires (US-576). Une vue non offerte n'est pas proposée; la navigation disparaît
 * quand une seule l'est. Les gestes de chaque écran s'ouvrent dans son flux, sous le bouton qui les ouvre.
 */
@Component({
  selector: 'ts-partenaires-de-l-etablissement',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [MandatsDesPartenaires, RepertoireDesPartenaires, RouterLink],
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
    nav a.actif {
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
      <nav [attr.aria-label]="t('ecran.partenaires-de-l-etablissement.vues')">
        <ul>
          @for (offerte of vues(); track offerte.vue) {
            <li>
              <a [routerLink]="offerte.chemin" [class.actif]="offerte.vue === vue()"
                 [attr.aria-current]="offerte.vue === vue() ? 'page' : null">{{ nomDeLaVue(offerte.vue) }}</a>
            </li>
          }
        </ul>
      </nav>
    }

    <div class="contenu">
      @switch (vue()) {
        @case ('mandats') { <ts-mandats-des-partenaires /> }
        @default { <ts-repertoire-des-partenaires /> }
      }
    </div>
  `,
})
export class PartenairesDeLEtablissement {
  protected readonly t = libellesDeLEcran(LIBELLES_PARTENAIRES_DE_L_ETABLISSEMENT);
  private readonly navigation = inject(NavigationOfferte);

  /** La vue affichée, alimentée par les données de la route (`withComponentInputBinding()`). */
  readonly vue = input<VueDesPartenaires>('repertoire');

  protected readonly vues = computed(() => VUES.filter((offerte) => this.navigation.estOffert(offerte.chemin)));

  protected nomDeLaVue(vue: VueDesPartenaires): string {
    return this.t(`ecran.partenaires-de-l-etablissement.vue.${vue}`);
  }
}
