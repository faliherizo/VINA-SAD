import { ChangeDetectionStrategy, Component, computed, inject } from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { CiblageDesTypesDePlan } from '../plans-d-intervention/ciblage-des-types-de-plan';
import { GabaritsDePlan } from '../plans-d-intervention/gabarits-de-plan';
import { LIBELLES_TYPES_DE_PLAN } from './libelles-types-de-plan';

/**
 * Types et gabarits de plan (critères 4.9 et 4.10, ADR-0142; US-579, maquette E15 « Outils cliniques ») : le ciblage
 * des types de plan et leurs gabarits, sortis de l'écran transversal des plans (US-572) vers l'administration. Les deux
 * cartes sont celles d'avant, rendues telles quelles; cette page leur donne un titre et une adresse.
 *
 * <p>La garde la rattache à l'écran des plans (`ADRESSES_DEPLACEES`); la configuration exige en outre la permission
 * `dossier-sante.plans.configurer`, que le serveur vérifie à chaque geste : sans elle, la page le dit et ne lit rien.
 */
@Component({
  selector: 'ts-types-de-plan',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CiblageDesTypesDePlan, GabaritsDePlan, RouterLink],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.types-de-plan.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.types-de-plan.precision') }}</p>
      </div>
    </header>
    @if (peutConfigurer()) {
      <ts-ciblage-des-types-de-plan />
      <ts-gabarits-de-plan />
    } @else {
      <p role="status">{{ t('ecran.types-de-plan.non-offerte') }}</p>
      <p><a class="ts-bouton" routerLink="/rubriques/administration">{{ t('ecran.types-de-plan.retour') }}</a></p>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      min-width: 0;
    }
  `,
})
export class TypesDePlan {
  protected readonly t = libellesDeLEcran(LIBELLES_TYPES_DE_PLAN);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly peutConfigurer = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.plans.configurer', 'ROLE_TS_PILOTAGE', 'ROLE_TS_ADMINISTRATION'),
  );
}
