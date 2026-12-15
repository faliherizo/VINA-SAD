import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { NgTemplateOutlet } from '@angular/common';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_DE_LA_COQUILLE } from '../noyau/libelles-de-la-coquille';
import { NavigationOfferte } from '../noyau/navigation-offerte';
import { RubriqueOfferte, cheminDe, destinationContenant } from '../noyau/rubriques';

/**
 * Rail de navigation (US-568, maquette § 3) : les rubriques offertes au rôle, sept au plus, puis
 * « Administration », séparée en bas.
 *
 * <p>La rubrique où l'on se trouve déplie la liste de ses destinations, dans le flux du rail : elle repousse
 * les rubriques suivantes, rien ne se superpose. Les autres rubriques mènent à leur page d'atterrissage, qui
 * liste les mêmes destinations — aucune n'est atteignable seulement par un sous-menu qu'il faudrait deviner.
 */
@Component({
  selector: 'ts-rail-de-navigation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, NgTemplateOutlet],
  template: `
    <nav class="rail" [attr.aria-label]="t('coquille.navigation.principale')">
      <ul class="rail__liste">
        @for (rubrique of navigation.rail(); track rubrique.cle) {
          <ng-container *ngTemplateOutlet="entree; context: { $implicit: rubrique }" />
        }
      </ul>
      @if (navigation.administration(); as administration) {
        <ul class="rail__liste rail__liste--administration">
          <ng-container *ngTemplateOutlet="entree; context: { $implicit: administration }" />
        </ul>
      }
    </nav>

    <ng-template #entree let-rubrique>
      <li class="rail__rubrique" [attr.data-rubrique]="rubrique.cle">
        <a
          class="rail__lien"
          [class.rail__lien--courant]="courante() === rubrique.cle"
          [routerLink]="rubrique.lien"
          [attr.aria-current]="ariaCurrent(rubrique)"
        >
          {{ rubrique.libelle }}
        </a>
        @if (courante() === rubrique.cle && deplie(rubrique)) {
          <ul class="rail__destinations">
            @for (destination of rubrique.destinations; track destination.chemin) {
              <li>
                <a
                  class="rail__destination"
                  [routerLink]="destination.chemin"
                  [class.rail__destination--active]="destinationCourante() === destination.chemin"
                  [attr.aria-current]="destinationCourante() === destination.chemin ? 'page' : null"
                >
                  {{ destination.libelle }}
                </a>
              </li>
            }
          </ul>
        }
      </li>
    </ng-template>
  `,
  styles: `
    :host {
      display: block;
    }

    .rail {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      padding: var(--ts-espace-4) var(--ts-espace-3);
    }

    .rail__liste,
    .rail__destinations {
      display: flex;
      flex-direction: column;
      /* Huit pixels entre deux liens : en deçà, deux cibles voisines se lisent comme une seule (ADR-0146). */
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .rail__liste--administration {
      padding-top: var(--ts-espace-3);
      border-top: 1px solid var(--ts-bordure);
    }

    .rail__destinations {
      margin: var(--ts-espace-2) 0 var(--ts-espace-2) var(--ts-espace-3);
      padding-left: var(--ts-espace-2);
      border-left: 2px solid var(--ts-bordure);
    }

    .rail__lien,
    .rail__destination {
      display: flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      padding: var(--ts-espace-1) var(--ts-espace-3);
      color: var(--ts-texte);
      text-decoration: none;
      border-radius: var(--ts-rayon-m);
      overflow-wrap: anywhere;
    }

    .rail__lien {
      font-weight: var(--ts-graisse-moyenne);
    }

    .rail__destination {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .rail__lien:hover,
    .rail__destination:hover {
      background: var(--ts-surface-survol);
      color: var(--ts-texte);
    }

    /* La rubrique courante porte un filet en plus de sa teinte : l'état ne dépend pas de la seule couleur. */
    .rail__lien--courant {
      color: var(--ts-accent-fort);
      font-weight: var(--ts-graisse-forte);
      background: var(--ts-accent-doux);
      box-shadow: inset 4px 0 0 var(--ts-accent);
    }

    .rail__destination--active {
      color: var(--ts-accent-fort);
      font-weight: var(--ts-graisse-forte);
      background: var(--ts-surface-attenuee);
      text-decoration: underline;
      text-decoration-thickness: 2px;
      text-underline-offset: 4px;
    }
  `,
})
export class RailDeNavigation {
  protected readonly t = libellesDeLEcran(LIBELLES_DE_LA_COQUILLE);
  protected readonly navigation = inject(NavigationOfferte);

  protected readonly courante = computed(() => this.navigation.rubriqueCourante()?.cle ?? null);

  /**
   * Une seule destination est courante, la plus précise : sous « /exploitation/modules », le « Registre des
   * établissements » (« /exploitation ») était lui aussi annoncé comme page courante.
   */
  protected readonly destinationCourante = computed(() => {
    const rubrique = this.navigation.rubriqueCourante();
    return rubrique ? (destinationContenant(cheminDe(this.navigation.adresse()), rubrique)?.chemin ?? null) : null;
  });

  /**
   * La rubrique courante déplie ses destinations dès que l'une d'elles mène ailleurs que son entrée. Une seule
   * destination suffit quand la rubrique s'ouvre sur sa page propre : « Mon suivi » de l'usagère, rangé sous
   * « Accueil », ne s'annoncerait sinon qu'au bout d'un lien de l'accueil — l'écran qu'on ne trouve pas.
   */
  protected deplie(rubrique: RubriqueOfferte): boolean {
    return rubrique.destinations.some((destination) => destination.chemin !== rubrique.lien);
  }

  /** « page » sur la page même de la rubrique; « true » quand on est plus bas dans la rubrique. */
  protected ariaCurrent(rubrique: RubriqueOfferte): 'page' | 'true' | null {
    if (this.courante() !== rubrique.cle) {
      return null;
    }
    return cheminDe(this.navigation.adresse()) === rubrique.lien ? 'page' : 'true';
  }
}
