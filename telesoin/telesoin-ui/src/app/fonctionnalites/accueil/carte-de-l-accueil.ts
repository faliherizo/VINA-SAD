import { ChangeDetectionStrategy, Component, input, output } from '@angular/core';
import { RouterLink } from '@angular/router';

import { libellesDeLEcran } from '../../noyau/libelles';
import { Lecture } from './lecture-d-une-carte';
import { LIBELLES_CARTE_DE_L_ACCUEIL } from './libelles-carte-de-l-accueil';

/**
 * Une carte de l'accueil par rôle (maquette E01) : un titre, un contenu, et le lien vers l'écran qui détaille.
 *
 * <p>États de la maquette : pendant la lecture, un squelette et `aria-busy`; en échec, la phrase de la carte, le
 * motif du serveur et « Réessayer », à sa place — les autres cartes restent utilisables.
 */
@Component({
  selector: 'ts-carte-de-l-accueil',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink],
  template: `
    <section class="ts-carte carte" [attr.aria-labelledby]="cle()" [id]="cle() + '-carte'">
      <div class="ts-carte__entete">
        <h2 [id]="cle()" tabindex="-1">{{ titre() }}</h2>
      </div>
      <div class="ts-carte__corps corps" [attr.aria-busy]="etat().etat === 'chargement'">
        @switch (etat().etat) {
          @case ('chargement') {
            <div class="ts-squelette squelette"></div>
            <p class="ts-lecteur-ecran">{{ t('ecran.carte-de-l-accueil.chargement') }}</p>
          }
          @case ('illisible') {
            <div class="echec" role="status">
              <p>{{ illisible() }}</p>
              <p class="motif">{{ motif() }}</p>
            </div>
            <button type="button" class="ts-bouton reessayer" (click)="reessayer.emit()">
              {{ t('ecran.carte-de-l-accueil.reessayer') }}
            </button>
          }
          @default {
            <ng-content />
          }
        }
        @if (lien(); as adresse) {
          <a class="lien" [routerLink]="adresse">{{ libelleDuLien() }}</a>
        }
      </div>
    </section>
  `,
  styles: `
    :host {
      display: block;
      min-width: 0;
    }

    .carte {
      height: 100%;
    }

    h2 {
      margin: 0;
      font-size: var(--ts-taille-l);
    }

    .corps {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .squelette {
      height: 4rem;
    }

    .echec p {
      margin: 0;
    }

    .motif {
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .reessayer,
    .lien {
      align-self: flex-start;
    }

    .lien {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
    }
  `,
})
export class CarteDeLAccueil {
  protected readonly t = libellesDeLEcran(LIBELLES_CARTE_DE_L_ACCUEIL);

  /** Identifiant du titre, unique dans la page; la carte elle-même porte `<cle>-carte`. */
  readonly cle = input.required<string>();
  readonly titre = input.required<string>();
  readonly etat = input.required<Lecture<unknown>>();
  /** La phrase de l'échec, propre à la carte : « Les interventions du jour ne peuvent pas être lues… ». */
  readonly illisible = input.required<string>();
  readonly lien = input<string | null>(null);
  readonly libelleDuLien = input<string>('');
  readonly reessayer = output<void>();

  protected motif(): string {
    const etat = this.etat();
    return etat.etat === 'illisible' ? etat.motif : '';
  }
}
