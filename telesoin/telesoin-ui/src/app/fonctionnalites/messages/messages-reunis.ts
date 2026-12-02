import { ChangeDetectionStrategy, Component, computed, effect, inject, input, untracked } from '@angular/core';
import { Router, RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { EchangesSecurises } from '../echanges/echanges-securises';
import { Messagerie } from '../messagerie/messagerie';
import { ServiceMessagerie } from '../messagerie/service-messagerie';
import { AvisReunis } from './avis-reunis';
import { LIBELLES_MESSAGES_REUNIS } from './libelles-messages-reunis';
import { OffreDesMessages, VueDesMessages, avisOfferts, vuesOffertes } from './offre-des-messages';
import { ReleveDesEchanges } from './releve-des-echanges';
import { ServiceDesAvis } from './service-des-avis';

/**
 * Page « Messages » (US-580; Devis 10.1, 8.6; addenda Q35; maquette E16) : une seule destination, ouverte depuis
 * l'entrée « Messages » de la barre, qui réunit les échanges entre intervenants et avec les partenaires (US-581), la
 * messagerie avec l'usager et les avis — trois écrans gardés à leur adresse et rendus tels quels.
 *
 * <p>Les vues sont des liens de navigation (`aria-current`), non un `tablist` : chacune est une page, comme celles
 * des demandes (US-574), des services rendus (US-577) et des partenaires (US-578). Chaque lien écrit son nombre de
 * non-lus ou d'avis à traiter, et le dit en toutes lettres dans son nom accessible. Une vue non offerte n'est pas
 * proposée; la navigation disparaît quand une seule l'est, et l'adresse des avis non offerts renvoie à la première
 * vue qui l'est.
 */
@Component({
  selector: 'ts-messages-reunis',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AvisReunis, EchangesSecurises, Messagerie, RouterLink],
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
      gap: var(--ts-espace-2);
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

    /* Le contraste du chiffre est celui du texte inversé sur l'accent, calculé une fois dans les jetons. */
    .compte {
      display: inline-flex;
      align-items: center;
      justify-content: center;
      min-width: 1.5em;
      padding: 0 0.35em;
      border-radius: var(--ts-rayon-rond);
      background: var(--ts-accent);
      color: var(--ts-texte-inverse);
      font-family: var(--ts-police-chiffres);
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-forte);
    }

    .contenu {
      min-width: 0;
    }
  `,
  template: `
    @if (vues().length > 1) {
      <nav [attr.aria-label]="t('ecran.messages-reunis.vues')">
        <ul>
          @for (offerte of vues(); track offerte.vue) {
            <li>
              <a [routerLink]="offerte.chemin" [class.actif]="offerte.vue === vue()"
                 [attr.aria-current]="offerte.vue === vue() ? 'page' : null">
                {{ nomDeLaVue(offerte.vue) }}
                @if (compte(offerte.vue) > 0) {
                  <span class="compte" aria-hidden="true">{{ compte(offerte.vue) }}</span>
                  <span class="ts-lecteur-ecran">, {{ precisionDuCompte(offerte.vue) }}</span>
                }
              </a>
            </li>
          }
        </ul>
      </nav>
    }

    <div class="contenu">
      @switch (vue()) {
        @case ('echanges') { <ts-echanges-securises [fil]="fil()" /> }
        @case ('messagerie') { <ts-messagerie /> }
        @default { <ts-avis-reunis /> }
      }
    </div>
  `,
})
export class MessagesReunis {
  protected readonly t = libellesDeLEcran(LIBELLES_MESSAGES_REUNIS);
  private readonly offre = inject(OffreDesMessages);
  private readonly avis = inject(ServiceDesAvis);
  private readonly echanges = inject(ReleveDesEchanges);
  private readonly messagerie = inject(ServiceMessagerie);
  private readonly routeur = inject(Router);

  /** La vue affichée, alimentée par les données de la route (`withComponentInputBinding()`). */
  readonly vue = input<VueDesMessages>('avis');
  /** Le fil ouvert des échanges, de l'adresse `/echanges/:fil`. */
  readonly fil = input<string | undefined>(undefined);

  protected readonly vues = computed(() => vuesOffertes(this.offre.offre()));

  private avisLus = false;

  constructor() {
    effect(() => {
      const offre = this.offre.offre();
      const vue = this.vue();
      untracked(() => {
        if (vue === 'avis' && !avisOfferts(offre) && this.vues().length > 0) {
          void this.routeur.navigateByUrl(this.vues()[0].chemin, { replaceUrl: true });
          return;
        }
        // Lus une fois par visite, quelle que soit la vue : le nombre de la vue « Avis » se voit de partout.
        if (avisOfferts(offre) && !this.avisLus) {
          this.avisLus = true;
          void this.avis.relire(offre.sources);
        }
      });
    });
  }

  protected nomDeLaVue(vue: VueDesMessages): string {
    return this.t(`ecran.messages-reunis.vue.${vue}`);
  }

  protected compte(vue: VueDesMessages): number {
    switch (vue) {
      case 'echanges':
        return this.echanges.nonLus();
      case 'messagerie':
        return this.messagerie.messagesNonLus();
      default:
        return this.avis.aTraiter();
    }
  }

  protected precisionDuCompte(vue: VueDesMessages): string {
    const nombre = this.compte(vue);
    return vue === 'avis'
      ? this.t('ecran.messages-reunis.a-traiter', { nombre })
      : this.t('ecran.messages-reunis.non-lus', { nombre });
  }
}
