import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  effect,
  inject,
  input,
  output,
  viewChild,
} from '@angular/core';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_CHARGEUR_PROGRESSIF } from './libelles-chargeur-progressif';

/**
 * Pied de liste : compteur « chargés / total », chargement au défilement, et commande explicite.
 *
 * <p>Le chargement se déclenche <strong>de deux façons, et il faut les deux</strong>. Une sentinelle
 * placée en fin de liste demande la tranche suivante dès qu'elle approche de l'écran : celui qui
 * fait défiler n'a rien à faire. Le bouton demeure, et ce n'est pas une redondance.
 *
 * <p>Trois raisons de le garder, qui étaient celles pour lesquelles ce composant s'en tenait
 * d'abord au bouton seul :
 *
 * <ul>
 *   <li>une personne qui navigue au clavier ne « fait pas défiler » : elle tabule. Sans commande,
 *       elle n'atteindrait jamais la suite de la liste — le défilement infini est l'un des rares
 *       motifs d'interface qui <em>retire</em> une fonction à qui n'emploie pas la souris ;</li>
 *   <li>le compteur « 10 sur 412 » dit où l'on en est. Une liste qui s'allonge seule ne le dit
 *       jamais, et l'on ne sait pas davantage quand on a tout vu ;</li>
 *   <li>une sentinelle ne se déclenche pas lorsque la fenêtre est trop haute pour que la liste
 *       défile. Le bouton est alors le seul recours, et c'est le cas d'un grand écran.</li>
 * </ul>
 *
 * <p>Le compteur est annoncé aux technologies d'assistance lorsqu'il change.
 */
@Component({
  selector: 'ts-chargeur-progressif',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="pied">
      <p class="compteur" role="status">
        <span class="ts-chiffres">{{ charges() }}</span> {{ t('ecran.chargeur-progressif.sur') }}
        <span class="ts-chiffres">{{ total() }}</span> {{ libelle() ?? t('ecran.chargeur-progressif.elements') }}
      </p>

      @if (resteACharger()) {
        <!--
          Sentinelle du défilement : un repère sans contenu, invisible et hors de l'arbre
          d'accessibilité. Ce qu'elle déclenche est déjà atteignable par le bouton voisin ;
          l'annoncer une seconde fois n'apporterait qu'un « région » de plus à traverser.
        -->
        <span #sentinelle class="sentinelle" aria-hidden="true"></span>

        <!--
          Le bouton n'est pas désactivé pendant le chargement, et c'est délibéré.

          Il l'était, jusqu'à ce qu'un essai au clavier échoue sans raison apparente : un élément
          qui devient « disabled » perd le focus. Or c'est précisément ce qui arrivait — atteindre
          le bouton à la tabulation le fait défiler dans l'écran, la sentinelle voisine déclenche
          alors le chargement, et le focus était retiré des doigts de la personne au moment même
          où elle allait appuyer.

          Le rester actif est sans danger : la commande est déjà gardée en amont, un second appel
          pendant que la requête est en vol ne fait rien. « aria-busy » dit ce que « disabled »
          disait, sans déplacer le focus de qui que ce soit.
        -->
        <button
          type="button"
          class="ts-bouton ts-bouton--compact"
          [attr.aria-busy]="enChargement()"
          (click)="chargerLaSuite.emit()"
        >
          {{ t(enChargement() ? 'ecran.chargeur-progressif.chargement' : 'ecran.chargeur-progressif.charger-les-suivants') }}
        </button>
      }
    </div>
  `,
  styles: `
    .pied {
      display: flex;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-4);
      padding-top: var(--ts-espace-4);
      margin-top: var(--ts-espace-2);
      border-top: 1px solid var(--ts-bordure);
    }

    .compteur {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .sentinelle {
      /*
       * Un point, non « display: none » : un élément retiré du rendu n'a pas de position, et
       * l'observateur d'intersection ne le verrait jamais entrer dans l'écran.
       */
      display: block;
      width: 1px;
      height: 1px;
    }
  `,
})
export class ChargeurProgressif {
  protected readonly t = libellesDeLEcran(LIBELLES_CHARGEUR_PROGRESSIF);
  readonly charges = input.required<number>();
  readonly total = input.required<number>();
  readonly libelle = input<string>();
  readonly resteACharger = input.required<boolean>();
  readonly enChargement = input(false);

  readonly chargerLaSuite = output<void>();

  private readonly sentinelle = viewChild<ElementRef<HTMLElement>>('sentinelle');

  constructor() {
    const observateur = new IntersectionObserver(
      (entrees) => {
        /*
         * Deux gardes, et chacune répond à un défaut observable.
         *
         * Sans « enChargement », l'observateur redemande la même tranche à chaque pixel parcouru
         * pendant que la requête est en vol — la sentinelle reste visible tant que rien n'est
         * arrivé. Sans « resteACharger », il redemande une page inexistante en fin de liste.
         */
        if (entrees.some((entree) => entree.isIntersecting)
            && this.resteACharger()
            && !this.enChargement()) {
          this.chargerLaSuite.emit();
        }
      },
      {
        /*
         * La tranche est demandée avant que la sentinelle n'atteigne l'écran. Attendre qu'elle y
         * soit ferait voir le pied de liste vide le temps de la requête, puis sauter — ce que l'on
         * lit comme un à-coup, non comme un chargement.
         */
        rootMargin: '300px',
      },
    );

    effect((surDestruction) => {
      /*
       * L'observateur n'annonce qu'un changement de visibilité : une sentinelle revenue à l'écran pendant la
       * lecture, ou restée visible après elle, ne se signalerait plus et la liste s'arrêterait là. Chaque tranche
       * reçue réarme donc l'observation. Une lecture échouée ne change pas le compte et ne réarme rien : sinon
       * l'échec se redemanderait sans fin.
       */
      this.charges();
      const repere = this.sentinelle()?.nativeElement;
      if (repere) {
        observateur.observe(repere);
        surDestruction(() => observateur.unobserve(repere));
      }
    });

    inject(DestroyRef).onDestroy(() => observateur.disconnect());
  }
}
