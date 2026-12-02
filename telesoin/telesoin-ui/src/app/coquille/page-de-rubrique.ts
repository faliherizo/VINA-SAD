import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_DES_RUBRIQUES } from '../noyau/libelles-des-rubriques';
import { NavigationOfferte } from '../noyau/navigation-offerte';
import { DestinationOfferte } from '../noyau/rubriques';

/** Les destinations d'une rubrique, par groupe du plan d'origine. */
interface Section {
  readonly groupe: string;
  readonly destinations: readonly DestinationOfferte[];
}

/**
 * Page d'atterrissage d'une rubrique (US-568) : `/rubriques/<cle>`, la liste de ses destinations offertes,
 * chacune avec la phrase qui dit à quoi elle sert.
 *
 * <p>C'est ce qui garde chaque écran atteignable quand le rail ne déplie que la rubrique courante : une
 * destination n'est jamais à deux clics d'un sous-menu qu'il faudrait deviner. Une rubrique qui réunit
 * plusieurs groupes du plan (l'administration) les sépare sous leur nom.
 */
@Component({
  selector: 'ts-page-de-rubrique',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    @if (rubrique(); as rubrique) {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1>{{ rubrique.libelle }}</h1>
          @if (rubrique.precision) {
            <p class="ts-entete-page__precision">{{ rubrique.precision }}</p>
          }
        </div>
      </header>

      @for (section of sections(); track section.groupe) {
        <section class="section" [attr.aria-labelledby]="sections().length > 1 ? 'groupe-' + $index : null">
          @if (sections().length > 1) {
            <h2 class="section__titre" [id]="'groupe-' + $index">{{ section.groupe }}</h2>
          }
          <ul class="destinations">
            @for (destination of section.destinations; track destination.chemin) {
              <li>
                <a class="destination" [routerLink]="destination.chemin">
                  <strong class="destination__nom">{{ destination.libelle }}</strong>
                  <span class="destination__precision">{{ destination.precision }}</span>
                </a>
              </li>
            }
          </ul>
        </section>
      }
    } @else {
      <h1>{{ t('coquille.rubrique.page.non-offerte') }}</h1>
      <p><a class="ts-bouton" routerLink="/accueil">{{ t('coquille.rubrique.page.retour') }}</a></p>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .section {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .section__titre {
      margin: 0;
      font-size: var(--ts-taille-l);
    }

    .destinations {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 18rem), 1fr));
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .destination {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      height: 100%;
      min-height: var(--ts-cible-min);
      padding: var(--ts-espace-3) var(--ts-espace-4);
      color: var(--ts-texte);
      text-decoration: none;
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      box-sizing: border-box;
    }

    .destination:hover {
      background: var(--ts-surface-survol);
    }

    .destination__nom {
      color: var(--ts-accent);
      text-decoration: underline;
      text-underline-offset: 3px;
    }

    .destination__precision {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }
  `,
})
export class PageDeRubrique {
  protected readonly t = libellesDeLEcran(LIBELLES_DES_RUBRIQUES);
  private readonly navigation = inject(NavigationOfferte);

  /** La clé de la rubrique, lue dans l'adresse (`/rubriques/:cle`). */
  readonly cle = input.required<string>();

  protected readonly rubrique = computed(() => this.navigation.rubrique(this.cle()));

  protected readonly sections = computed<readonly Section[]>(() => {
    const sections = new Map<string, DestinationOfferte[]>();
    for (const destination of this.rubrique()?.destinations ?? []) {
      sections.set(destination.groupe, [...(sections.get(destination.groupe) ?? []), destination]);
    }
    return [...sections].map(([groupe, destinations]) => ({ groupe, destinations }));
  });
}
