import { ChangeDetectionStrategy, Component, inject } from '@angular/core';
import { Router } from '@angular/router';

import { Session } from '../../noyau/session';
import { SecondFacteur } from './second-facteur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SECOND_FACTEUR_REQUIS } from './libelles-second-facteur-requis';

/**
 * Second facteur imposé, à enrôler avant toute autre chose (devis 18.5; ADR-0025).
 *
 * <p>Écran à part, plutôt que « Mon compte » : la session ne permet rien d'autre tant que le
 * facteur n'est pas actif, et « Mon compte » interroge des adresses que le serveur refuserait — la
 * personne verrait une pluie de refus au lieu de la seule chose à faire.
 */
@Component({
  selector: 'ts-second-facteur-requis',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [SecondFacteur],
  template: `
    <section class="entete">
      <h1>{{ t('ecran.second-facteur-requis.activez-votre-second-facteur') }}</h1>
      <p class="explication">
        {{ t('ecran.second-facteur-requis.votre-compte-donne-des-droits-etendus-ou-vous') }}
      </p>
    </section>

    <ts-second-facteur />

    <button type="button" class="ts-bouton ts-bouton--principal continuer" (click)="continuer()">
      {{ t('ecran.second-facteur-requis.continuer-vers-l-application') }}
    </button>
  `,
  styles: `
    .entete h1 {
      margin: 0 0 var(--ts-espace-2);
    }

    .explication {
      max-width: 65ch;
      color: var(--ts-texte-attenue);
    }

    .continuer {
      margin-top: var(--ts-espace-4);
      min-height: 44px;
    }
  `,
})
export class SecondFacteurRequis {
  protected readonly t = libellesDeLEcran(LIBELLES_SECOND_FACTEUR_REQUIS);
  private readonly session = inject(Session);
  private readonly routeur = inject(Router);

  /**
   * La session est relue : si le facteur n'est toujours pas actif, le serveur refusera la page
   * suivante et l'intercepteur ramènera ici — il n'y a pas de raccourci à surveiller dans la page.
   */
  protected async continuer(): Promise<void> {
    await this.session.reprendreDepuisLeServeur();
    await this.routeur.navigate(['/accueil']);
  }
}
