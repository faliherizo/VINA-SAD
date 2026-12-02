import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DES_RUBRIQUES } from '../../noyau/libelles-des-rubriques';
import { NavigationOfferte } from '../../noyau/navigation-offerte';
import { DestinationOfferte } from '../../noyau/rubriques';
import { CHEMIN_DES_TYPES_DE_PLAN, FamilleDeLAdministration, famillesOffertes } from './familles-de-l-administration';
import { LIBELLES_PAGE_DE_L_ADMINISTRATION } from './libelles-page-de-l-administration';

/**
 * L'espace « Administration » (critères 1.2, 1.3, 4.10, 11.4, 12.1, 12.2; US-579, maquette E15) : ce qui se configure
 * sans développement, rangé par familles — établissement, listes et libellés, outils cliniques, accès et partenaires,
 * données et conformité, exploitation — avec une recherche parmi les réglages offerts.
 *
 * <p>La page remplace, pour l'administration seule, la page d'atterrissage générique des rubriques (US-568) : mêmes
 * destinations, servies par la navigation du serveur, mais par familles et non par groupe du plan. Chaque écran garde
 * son adresse, son titre et ses droits; une famille sans écran offert ne paraît pas. Les familles sont des titres à
 * bouton `aria-expanded` (motif de divulgation), dépliées à l'ouverture et à chaque frappe de la recherche; rien ne
 * s'ouvre par-dessus.
 */
@Component({
  selector: 'ts-page-de-l-administration',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    @if (familles().length > 0 || terme() !== '') {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1>{{ rubrique('coquille.rubrique.administration') }}</h1>
          <p class="ts-entete-page__precision">{{ rubrique('coquille.rubrique.administration.precision') }}</p>
        </div>
      </header>

      <div class="recherche" role="search">
        <label for="recherche-reglage">{{ t('ecran.page-de-l-administration.recherche') }}</label>
        <input id="recherche-reglage" class="ts-champ__controle" type="search" autocomplete="off"
               aria-describedby="recherche-reglage-aide" [value]="terme()" (input)="chercher($event)" />
        <span id="recherche-reglage-aide" class="aide">{{ t('ecran.page-de-l-administration.recherche.aide') }}</span>
      </div>
      <p class="resultat" role="status">{{ resultat() }}</p>

      <nav [attr.aria-label]="t('ecran.page-de-l-administration.ecrans')">
        @for (offerte of familles(); track offerte.famille) {
          <section class="famille">
            <h2>
              <button type="button" class="famille__bouton" [attr.aria-expanded]="estDepliee(offerte.famille)"
                      [attr.aria-controls]="'famille-' + offerte.famille" (click)="basculer(offerte.famille)">
                <span class="famille__nom">{{ nomDeLaFamille(offerte.famille) }}</span>
                <span class="famille__nombre">{{ t('ecran.page-de-l-administration.nombre', { nombre: offerte.reglages.length }) }}</span>
              </button>
            </h2>
            <ul class="reglages" [id]="'famille-' + offerte.famille" [hidden]="!estDepliee(offerte.famille)">
              @for (reglage of offerte.reglages; track reglage.chemin) {
                <li>
                  <a class="reglage" [routerLink]="reglage.chemin">
                    <strong class="reglage__nom">{{ reglage.libelle }}</strong>
                    <span class="reglage__precision">{{ reglage.precision }}</span>
                  </a>
                </li>
              }
            </ul>
          </section>
        }
      </nav>
    } @else {
      <h1>{{ t('ecran.page-de-l-administration.non-offerte') }}</h1>
      <p><a class="ts-bouton" routerLink="/accueil">{{ t('ecran.page-de-l-administration.retour') }}</a></p>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      min-width: 0;
    }

    .recherche {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      max-width: 36rem;
    }

    .recherche label {
      font-weight: var(--ts-graisse-moyenne);
    }

    .ts-champ__controle {
      min-height: var(--ts-cible-min);
      box-sizing: border-box;
    }

    .aide,
    .resultat {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .resultat:empty {
      display: none;
    }

    nav {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .famille h2 {
      margin: 0;
      font-size: var(--ts-taille-l);
    }

    .famille__bouton {
      display: flex;
      flex-wrap: wrap;
      align-items: baseline;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      width: 100%;
      min-height: var(--ts-cible-min);
      padding: var(--ts-espace-2) var(--ts-espace-3);
      font: inherit;
      color: var(--ts-texte);
      text-align: left;
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      cursor: pointer;
    }

    .famille__bouton:hover {
      background: var(--ts-surface-survol);
    }

    /* L'état replié se lit au chevron et à aria-expanded, non à une couleur. */
    .famille__bouton::before {
      content: '▸';
      display: inline-block;
      transition: transform 0.15s;
    }

    .famille__bouton[aria-expanded='true']::before {
      transform: rotate(90deg);
    }

    .famille__nombre {
      font-size: var(--ts-taille-s);
      font-weight: normal;
      color: var(--ts-texte-attenue);
    }

    .reglages {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 18rem), 1fr));
      gap: var(--ts-espace-3);
      margin: var(--ts-espace-3) 0 0;
      padding: 0;
      list-style: none;
    }

    .reglages[hidden] {
      display: none;
    }

    .reglage {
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

    .reglage:hover {
      background: var(--ts-surface-survol);
    }

    .reglage__nom {
      color: var(--ts-accent);
      text-decoration: underline;
      text-underline-offset: 3px;
    }

    .reglage__precision {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    @media (prefers-reduced-motion: reduce) {
      .famille__bouton::before {
        transition: none;
      }
    }
  `,
})
export class PageDeLAdministration {
  protected readonly t = libellesDeLEcran(LIBELLES_PAGE_DE_L_ADMINISTRATION);
  protected readonly rubrique = libellesDeLEcran(LIBELLES_DES_RUBRIQUES, { annonce: false });
  private readonly navigation = inject(NavigationOfferte);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly terme = signal('');
  private readonly repliees = signal<ReadonlySet<FamilleDeLAdministration>>(new Set());

  /** Les réglages offerts : ceux de la rubrique, et la configuration des types de plan à qui peut configurer les plans. */
  private readonly offerts = computed<readonly DestinationOfferte[]>(() => {
    const destinations = this.navigation.rubrique('administration')?.destinations ?? [];
    const typesDePlan = this.navigation.estOffert('/plans-d-intervention')
      && this.contexte.possedeLaPermission('dossier-sante.plans.configurer', 'ROLE_TS_PILOTAGE');
    return typesDePlan ? [...destinations, this.typesDePlan()] : destinations;
  });

  protected readonly familles = computed(() => famillesOffertes(this.offerts(), this.terme()));

  protected readonly resultat = computed(() => {
    const terme = this.terme().trim();
    if (terme === '') return '';
    const nombre = this.familles().reduce((total, famille) => total + famille.reglages.length, 0);
    return nombre === 0
      ? this.t('ecran.page-de-l-administration.aucun-resultat', { terme })
      : this.t('ecran.page-de-l-administration.resultats', { nombre });
  });

  /** Chaque frappe déplie tout ce qui répond : un résultat replié serait un résultat caché. */
  protected chercher(evenement: Event): void {
    this.terme.set((evenement.target as HTMLInputElement).value);
    this.repliees.set(new Set());
  }

  protected nomDeLaFamille(famille: FamilleDeLAdministration): string {
    return this.t(`ecran.page-de-l-administration.famille.${famille}` as const);
  }

  protected estDepliee(famille: FamilleDeLAdministration): boolean {
    return !this.repliees().has(famille);
  }

  protected basculer(famille: FamilleDeLAdministration): void {
    const repliees = new Set(this.repliees());
    if (!repliees.delete(famille)) {
      repliees.add(famille);
    }
    this.repliees.set(repliees);
  }

  private typesDePlan(): DestinationOfferte {
    return {
      chemin: CHEMIN_DES_TYPES_DE_PLAN,
      libelle: this.t('ecran.page-de-l-administration.types-de-plan'),
      precision: this.t('ecran.page-de-l-administration.types-de-plan.precision'),
      groupe: '',
    };
  }
}
