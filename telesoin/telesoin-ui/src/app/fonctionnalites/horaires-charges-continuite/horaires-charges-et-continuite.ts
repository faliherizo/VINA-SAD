import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';
import { RouterLink } from '@angular/router';

import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { libellesDeLEcran } from '../../noyau/libelles';
import { ChargeDeTravailEcran } from '../charges/charge-de-travail';
import { ChargesDeCasEcran } from '../charges/charges-de-cas';
import { DisponibilitesDeLEquipe } from '../horaires/disponibilites-de-l-equipe';
import { Horaires } from '../horaires/horaires';
import { MonHoraire } from '../horaires/mon-horaire';
import { ChangementsDeSituation } from '../interfaces/changements-de-situation';
import { Continuite } from '../planification/continuite';
import { AbsencesEtContinuite } from './absences-et-continuite';
import { LIBELLES_HORAIRES_CHARGES_ET_CONTINUITE } from './libelles-horaires-charges-et-continuite';
import { OngletDeLEquipe, VueDeLEquipe, ongletDeLaVue, ongletsOfferts } from './vues-de-l-equipe';

/** Les vues à côté desquelles le panneau « Absences et continuité » se montre : celles où l'on constate une absence. */
const VUES_AVEC_PANNEAU: ReadonlySet<VueDeLEquipe> = new Set(['disponibilites', 'horaires', 'charge-de-travail', 'charges-de-cas']);

/** Les chemins dont le panneau tire une lecture ou un geste : sans aucun d'eux, il n'aurait rien à dire. */
const CHEMINS_DU_PANNEAU = ['/disponibilites-de-l-equipe', '/continuite', '/changements-de-situation'] as const;

/**
 * Page « Horaires, charges et continuité » (critères 5.1, 5.4, 5.5, 5.9 à 5.12 et 2.7; US-576, maquette E10) : trois
 * onglets — horaires et disponibilités, charges, continuité — qui réunissent les écrans existants, chacun gardé à son
 * adresse et rendu tel quel.
 *
 * <p>Les onglets et les vues sont des liens de navigation (`aria-current`), non un `tablist` : chaque vue est une page,
 * comme les vues des demandes (US-574). Un onglet sans vue offerte n'est pas montré, une vue non offerte non plus; la
 * navigation entière disparaît quand une seule vue est offerte — l'intervenante n'a que « Mon horaire ». Le panneau
 * « Absences et continuité » suit le contenu dans le DOM (ordre de la maquette : filtres, tableaux, panneau) et se
 * range à droite sur grand écran seulement : rien ne se superpose.
 */
@Component({
  selector: 'ts-horaires-charges-et-continuite',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    AbsencesEtContinuite,
    ChangementsDeSituation,
    ChargeDeTravailEcran,
    ChargesDeCasEcran,
    Continuite,
    DisponibilitesDeLEquipe,
    Horaires,
    MonHoraire,
    RouterLink,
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
      gap: var(--ts-espace-2);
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

    /* L'onglet et la vue actifs se reconnaissent à leur graisse et à leur trait, non à leur seule couleur (WCAG 1.4.1). */
    nav a.actif {
      color: var(--ts-accent-fort);
      font-weight: var(--ts-graisse-forte);
      border-bottom-color: var(--ts-accent);
    }

    .sous-vues ul {
      border-bottom-style: dashed;
    }

    .disposition {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-4);
      align-items: start;
    }

    /* À 1680 px, le panneau se range à droite; en deçà, il suit le contenu, pleine largeur. */
    @media (min-width: 100rem) {
      .disposition--avec-panneau {
        grid-template-columns: minmax(0, 1fr) 22rem;
      }
    }

    .contenu {
      min-width: 0;
    }
  `,
  template: `
    @if (avecNavigation()) {
      <nav class="onglets" [attr.aria-label]="t('ecran.horaires-charges-et-continuite.onglets')">
        <ul>
          @for (onglet of onglets(); track onglet.onglet) {
            <li>
              <a [routerLink]="onglet.chemin" [class.actif]="onglet.onglet === ongletCourant()"
                 [attr.aria-current]="courant(onglet.onglet, onglet.chemin)">{{ nomDeLOnglet(onglet.onglet) }}</a>
            </li>
          }
        </ul>
      </nav>
      @if (vuesDeLOnglet().length > 1) {
        <nav class="sous-vues" [attr.aria-label]="t('ecran.horaires-charges-et-continuite.vues', { onglet: nomDeLOnglet(ongletCourant()) })">
          <ul>
            @for (offerte of vuesDeLOnglet(); track offerte.vue) {
              <li>
                <a [routerLink]="offerte.chemin" [class.actif]="offerte.vue === vue()"
                   [attr.aria-current]="offerte.vue === vue() ? 'page' : null">{{ nomDeLaVue(offerte.vue) }}</a>
              </li>
            }
          </ul>
        </nav>
      }
    }

    <div class="disposition" [class.disposition--avec-panneau]="avecPanneau()">
      <div class="contenu">
        @switch (vue()) {
          @case ('disponibilites') { <ts-disponibilites-de-l-equipe /> }
          @case ('horaires') { <ts-horaires /> }
          @case ('charge-de-travail') { <ts-charge-de-travail /> }
          @case ('charges-de-cas') { <ts-charges-de-cas /> }
          @case ('continuite') { <ts-continuite /> }
          @case ('changements-de-situation') { <ts-changements-de-situation /> }
          @default { <ts-mon-horaire /> }
        }
      </div>
      @if (avecPanneau()) {
        <ts-absences-et-continuite />
      }
    </div>
  `,
})
export class HorairesChargesEtContinuite {
  protected readonly t = libellesDeLEcran(LIBELLES_HORAIRES_CHARGES_ET_CONTINUITE);
  private readonly navigation = inject(NavigationOfferte);

  /** La vue affichée, alimentée par les données de la route (`withComponentInputBinding()`). */
  readonly vue = input<VueDeLEquipe>('mon-horaire');

  protected readonly onglets = computed(() => ongletsOfferts((chemin) => this.navigation.estOffert(chemin)));
  protected readonly ongletCourant = computed(() => ongletDeLaVue(this.vue()));
  protected readonly vuesDeLOnglet = computed(
    () => this.onglets().find((onglet) => onglet.onglet === this.ongletCourant())?.vues ?? [],
  );
  protected readonly avecNavigation = computed(
    () => this.onglets().reduce((total, onglet) => total + onglet.vues.length, 0) > 1,
  );
  protected readonly avecPanneau = computed(
    () => VUES_AVEC_PANNEAU.has(this.vue()) && CHEMINS_DU_PANNEAU.some((chemin) => this.navigation.estOffert(chemin)),
  );

  /** L'onglet de la page courante est « la page » s'il y mène, sinon « l'endroit courant » (`aria-current="true"`). */
  protected courant(onglet: OngletDeLEquipe, chemin: string): 'page' | 'true' | null {
    if (onglet !== this.ongletCourant()) {
      return null;
    }
    return this.vuesDeLOnglet().find((offerte) => offerte.vue === this.vue())?.chemin === chemin ? 'page' : 'true';
  }

  protected nomDeLOnglet(onglet: OngletDeLEquipe): string {
    return this.t(`ecran.horaires-charges-et-continuite.onglet.${onglet}`);
  }

  protected nomDeLaVue(vue: VueDeLEquipe): string {
    return this.t(`ecran.horaires-charges-et-continuite.vue.${vue}`);
  }
}
