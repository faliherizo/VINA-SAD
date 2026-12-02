import { ViewportScroller } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  input,
  viewChild,
} from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { reancrerPendantLeChargement } from '../../partage/reancrage';
import { PlansDIntervention, SectionDesPlans } from '../plans-d-intervention/plans-d-intervention';
import { LIBELLES_ONGLET_PLANS } from './libelles-onglet-plans';

type Cle = keyof typeof LIBELLES_ONGLET_PLANS;

/** Le libellé du lien de chaque section, dans l'ordre de la maquette E08 (⑤ à ⑩). */
const LIBELLES_DES_SECTIONS: Readonly<Record<SectionDesPlans, Cle>> = {
  'plans-de-l-usager': 'ecran.onglet-plans.plans-de-l-usager',
  'plan-affiche': 'ecran.onglet-plans.plan-affiche',
  'signature-de-la-version': 'ecran.onglet-plans.signature-de-la-version',
  'remise-du-plan': 'ecran.onglet-plans.remise-du-plan',
  'chronologie-des-versions': 'ecran.onglet-plans.chronologie-des-versions',
  'partenaires-au-plan': 'ecran.onglet-plans.partenaires-au-plan',
};

/**
 * Onglet « Plans » de l'espace de l'usager (US-572, maquette E08; Devis 4.2, 4.8, 4.11; addenda 1 Q18, Q19, Q25) :
 * les plans de l'usager — PTI, PSI, PI… — avec l'étape de leur circuit de signatures en mots, puis le plan choisi,
 * sa version, le panneau « Signature », la remise en PDF à l'usager, la chronologie des versions et, pour un PSI,
 * les partenaires qui le lisent.
 *
 * <p>L'écran des plans est raccordé, non réécrit : `ts-plans-d-intervention` reçoit l'usager de l'espace et ne montre
 * ni recherche, ni `h1`, ni configuration des types. L'onglet porte le `h2` et des liens d'ancrage vers les sections
 * affichées; un lien place le focus sur le titre de sa section (WCAG 2.4.3), comme l'onglet Santé.
 */
@Component({
  selector: 'ts-onglet-plans',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, PlansDIntervention],
  template: `
    <header class="entete">
      <h2>{{ t('ecran.onglet-plans.plans') }}</h2>
      <p class="precision">{{ t('ecran.onglet-plans.precision') }}</p>
    </header>

    @if (sections().length > 0) {
      <nav class="sections" [attr.aria-label]="t('ecran.onglet-plans.sections')">
        <ul>
          @for (section of sections(); track section) {
            <li>
              <a [routerLink]="[]" queryParamsHandling="preserve" [fragment]="section"
                 (click)="placerLeFocus(section)">{{ t(libelle(section)) }}</a>
            </li>
          }
        </ul>
      </nav>
    }

    <ts-plans-d-intervention #ecran [usagerDeLEspace]="identifiant()" />
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
      min-width: 0;
    }

    .entete {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    h2,
    p {
      margin: 0;
    }

    .precision {
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    /* Les liens passent à la ligne, jamais de défilement horizontal (maquette E08, 390 et 768 px). */
    .sections ul {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .sections a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      padding: 0 var(--ts-espace-2);
    }
  `,
})
export class OngletPlans {
  protected readonly t = libellesDeLEcran(LIBELLES_ONGLET_PLANS);
  private readonly hote = inject(ElementRef<HTMLElement>).nativeElement as HTMLElement;
  /** Désigné par sa référence, non par sa classe : les essais y substituent un écran factice. */
  private readonly ecran = viewChild.required<Pick<PlansDIntervention, 'sectionsAffichees'>>('ecran');

  /** Fourni par la route de l'onglet, qui le tient de l'espace (app.routes.ts). */
  readonly identifiant = input.required<string>();

  /** Les sections que l'écran des plans affiche en ce moment : un lien vers une section absente ne mènerait nulle part. */
  protected readonly sections = computed(() => this.ecran().sectionsAffichees());

  /* Les plans se chargent après le défilement du routeur vers « #remise-du-plan » : on y revient tant que la page grandit. */
  constructor() {
    const fragment = inject(ActivatedRoute).snapshot.fragment;
    const defilement = inject(ViewportScroller);
    const destruction = inject(DestroyRef);
    afterNextRender(() => {
      const arreter = reancrerPendantLeChargement(this.hote, fragment, (cible) => defilement.scrollToAnchor(cible));
      destruction.onDestroy(arreter);
    });
  }

  protected libelle(section: SectionDesPlans): Cle {
    return LIBELLES_DES_SECTIONS[section];
  }

  /**
   * Le routeur défile jusqu'à l'ancre; le focus suit, sur le premier titre de la section, une fois la navigation
   * faite. Un titre n'est focalisable que par programme (tabindex -1), hors de l'ordre de tabulation.
   */
  protected placerLeFocus(section: SectionDesPlans): void {
    setTimeout(() => {
      const titre = this.hote.querySelector<HTMLElement>(`#${section} :is(h2, h3, h4)`);
      if (!titre) {
        return;
      }
      if (!titre.hasAttribute('tabindex')) {
        titre.setAttribute('tabindex', '-1');
      }
      titre.focus({ preventScroll: true });
    });
  }
}
