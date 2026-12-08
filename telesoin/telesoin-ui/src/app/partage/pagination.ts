import { ChangeDetectionStrategy, Component, input } from '@angular/core';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_PAGINATION } from './libelles-pagination';
import { PaginationLocale } from './pagination-locale';

/**
 * Pied de tableau paginé (ADR-0198) : où l'on en est, puis précédente, numéros de page et suivante.
 *
 * <p>Rien ne s'affiche tant que le tableau tient sur une page : une commande qui ne mène nulle part
 * n'est qu'un arrêt de plus à la tabulation.
 *
 * <p>« Précédente » et « Suivante » ne sont jamais désactivées en bout de course, elles le disent par
 * « aria-disabled » et ne font rien. Un bouton qui devient « disabled » perd le focus : arrivé à la
 * dernière page par « Suivante », on se retrouverait au début du document — le défaut qu'avait eu le
 * chargeur progressif, pour la même raison.
 *
 * <p>Le numéro de la page courante se distingue par « aria-current », par son fond plein et par sa
 * graisse : pas par la seule couleur.
 */
@Component({
  selector: 'ts-pagination',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    @if (pagination().nombreDePages() > 1) {
      <nav class="pagination" [attr.aria-label]="t('ecran.pagination.pages-de', { objet: objet() })">
        <p class="etat ts-chiffres" role="status">
          {{ t('ecran.pagination.lignes', {
            premiere: pagination().premiere(), derniere: pagination().derniere(), total: pagination().total() }) }}
        </p>
        <ul class="pages">
          <li>
            <button type="button" class="ts-bouton" data-cible="precedente"
                    [attr.aria-disabled]="pagination().page() === 0"
                    (click)="pagination().allerA(pagination().page() - 1)">
              {{ t('ecran.pagination.precedente') }}
            </button>
          </li>
          @for (affiche of pagination().rangs(); track affiche.cle) {
            <li>
              @if (affiche.rang === null) {
                <span class="ellipse" aria-hidden="true">…</span>
              } @else {
                <button type="button" class="ts-bouton numero ts-chiffres"
                        [class.courante]="affiche.rang === pagination().page()"
                        [attr.aria-current]="affiche.rang === pagination().page() ? 'page' : null"
                        [attr.aria-label]="t('ecran.pagination.page', { numero: affiche.rang + 1 })"
                        (click)="pagination().allerA(affiche.rang)">
                  {{ affiche.rang + 1 }}
                </button>
              }
            </li>
          }
          <li>
            <button type="button" class="ts-bouton" data-cible="suivante"
                    [attr.aria-disabled]="pagination().page() === pagination().nombreDePages() - 1"
                    (click)="pagination().allerA(pagination().page() + 1)">
              {{ t('ecran.pagination.suivante') }}
            </button>
          </li>
        </ul>
      </nav>
    }
  `,
  styles: `
    .pagination {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      padding-top: var(--ts-espace-3);
      margin-top: var(--ts-espace-2);
      border-top: 1px solid var(--ts-bordure);
    }

    .etat {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    /* Les commandes passent à la ligne plutôt que de déborder : sur un téléphone de 360 px, sept
       numéros et deux mots ne tiennent pas sur une rangée. */
    .pages {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .numero {
      min-width: var(--ts-cible-min);
      padding: 0 var(--ts-espace-2);
    }

    .courante {
      color: var(--ts-texte-inverse);
      background: var(--ts-accent);
      border-color: var(--ts-accent);
      font-weight: var(--ts-graisse-forte);
    }

    .courante:hover {
      background: var(--ts-accent-fort);
      border-color: var(--ts-accent-fort);
    }

    [aria-disabled='true'] {
      opacity: 0.5;
      cursor: not-allowed;
    }

    .ellipse {
      display: inline-block;
      min-width: 1.5rem;
      text-align: center;
      color: var(--ts-texte-attenue);
    }
  `,
})
export class Pagination {
  protected readonly t = libellesDeLEcran(LIBELLES_PAGINATION);
  readonly pagination = input.required<PaginationLocale<unknown>>();
  /** Ce que le tableau énumère, pour nommer la navigation : deux tableaux d'un écran ne la partagent pas. */
  readonly objet = input.required<string>();
}
