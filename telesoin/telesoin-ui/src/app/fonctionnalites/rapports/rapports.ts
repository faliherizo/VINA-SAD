import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, OnInit, inject } from '@angular/core';

import { PERIODES, ServiceRapports } from './service-rapports';

/**
 * Rapports — section 8 de l'avis (lot G).
 *
 * <p>Chaque rapport affiche <strong>la description de ses colonnes</strong> à côté du tableau. Un
 * gestionnaire qui ne sait pas ce que compte une colonne fondera une décision sur une intuition ;
 * la description n'est donc pas une aide facultative, c'est une partie du résultat.
 *
 * <p>La période est toujours visible et toujours bornée : un rapport « depuis le début » ne se
 * compare pas d'une exécution à l'autre.
 */
@Component({
  selector: 'ts-rapports',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  template: `
    <section class="entete">
      <div>
        <h1>Rapports</h1>
        <p class="sous-titre">
          Agrégations des mêmes faits que l'extraction d'évaluation — les chiffres ne peuvent pas
          diverger.
        </p>
      </div>

      <div class="groupe" role="group" aria-label="Période du rapport">
        @for (periode of periodes; track periode.jours) {
          <button
            type="button"
            class="ts-bouton ts-bouton--compact"
            [attr.aria-pressed]="service.jours() === periode.jours"
            (click)="service.changerLaPeriode(periode.jours)"
          >
            {{ periode.libelle }}
          </button>
        }
      </div>
    </section>

    <section class="catalogue" aria-label="Rapports offerts">
      @for (type of service.catalogue(); track type.code) {
        <button
          type="button"
          class="ts-carte carte-rapport"
          [class.actif]="service.rapport()?.code === type.code"
          [attr.aria-pressed]="service.rapport()?.code === type.code"
          (click)="service.produire(type.code)"
        >
          <strong>{{ type.titre }}</strong>
          <span>{{ type.description }}</span>
        </button>
      } @empty {
        <div class="ts-carte ts-etat-vide">
          <strong>Catalogue indisponible</strong>
          <span>Aucun rapport n'a pu être chargé.</span>
        </div>
      }
    </section>

    @if (service.enChargement()) {
      <div class="ts-squelette squelette-tableau"></div>
    } @else if (service.rapport(); as rapport) {
      <section class="ts-carte" aria-label="Résultat du rapport">
        <div class="ts-carte__entete">
          <div>
            <h2>{{ rapport.titre }}</h2>
            <p class="periode">
              Du {{ rapport.debut | date: 'longDate' }} au {{ rapport.fin | date: 'longDate' }} ·
              produit le {{ rapport.produitA | date: 'medium' }}
            </p>
          </div>
          <a class="ts-bouton ts-bouton--compact" [href]="adresseCsv(rapport.code)">
            Exporter en CSV
            <span class="ts-lecteur-ecran">— rapport {{ rapport.titre }}</span>
          </a>
        </div>

        <div class="ts-carte__corps">
          @if (rapport.vide) {
            <p class="vide">
              Aucune donnée sur cette période. Ce n'est pas un résultat nul : c'est l'absence de
              résultat, et il vaut mieux le dire que d'afficher des zéros.
            </p>
          } @else {
            <div class="tableau-defilant">
              <table>
                <caption class="ts-lecteur-ecran">
                  {{ rapport.titre }} — {{ rapport.lignes.length }} lignes
                </caption>
                <thead>
                  <tr>
                    @for (colonne of rapport.colonnes; track colonne; let index = $index) {
                      <th scope="col" [attr.title]="rapport.descriptionsColonnes[index]">
                        {{ colonne }}
                      </th>
                    }
                  </tr>
                </thead>
                <tbody>
                  @for (ligne of rapport.lignes; track $index) {
                    <tr>
                      @for (cellule of ligne; track $index) {
                        <td class="ts-chiffres">{{ cellule }}</td>
                      }
                    </tr>
                  }
                </tbody>
              </table>
            </div>

            <details class="dictionnaire">
              <summary>Que compte chaque colonne ?</summary>
              <dl>
                @for (colonne of rapport.colonnes; track colonne; let index = $index) {
                  <div>
                    <dt>{{ colonne }}</dt>
                    <dd>{{ rapport.descriptionsColonnes[index] }}</dd>
                  </div>
                }
              </dl>
            </details>
          }
        </div>
      </section>
    } @else {
      <div class="ts-carte ts-etat-vide">
        <strong>Aucun rapport sélectionné</strong>
        <span>Choisissez un rapport ci-dessus pour le produire.</span>
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-5);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      max-width: 48ch;
    }

    .groupe {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .catalogue {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(15rem, 100%), 1fr));
      gap: var(--ts-espace-3);
    }

    .carte-rapport {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-4);
      text-align: left;
      font: inherit;
      color: inherit;
      cursor: pointer;
      border: 1px solid var(--ts-bordure);
    }

    .carte-rapport.actif {
      border-color: var(--ts-accent);
      box-shadow: inset 0 0 0 1px var(--ts-accent);
    }

    .carte-rapport span {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .periode {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    /* Le tableau défile dans son propre cadre : la page ne défile jamais latéralement.

       « contain: paint » est indispensable, et non décoratif : avec « overflow-x: auto » seul, le
       débordement du tableau remontait jusqu'à la racine du document, qui se mettait à défiler
       horizontalement — 458 px de dérive sur un téléphone, alors que le cadre, lui, était bien
       dimensionné. Déclarer que la peinture est confinée à la boîte supprime cette propagation
       sans rien retirer au défilement intérieur. */
    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: var(--ts-taille-s);
    }

    th,
    td {
      padding: var(--ts-espace-3);
      text-align: left;
      border-bottom: 1px solid var(--ts-bordure);
      white-space: nowrap;
    }

    .dictionnaire {
      margin-top: var(--ts-espace-4);
    }

    .dictionnaire dl {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(18rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      margin: var(--ts-espace-3) 0 0;
    }

    .dictionnaire dt {
      font-weight: 600;
    }

    .dictionnaire dd {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      max-width: 60ch;
    }

    .squelette-tableau {
      height: 16rem;
    }
  `,
})
export class Rapports implements OnInit {
  protected readonly service = inject(ServiceRapports);
  protected readonly periodes = PERIODES;

  ngOnInit(): void {
    void this.service.chargerLeCatalogue();
  }

  protected adresseCsv(code: string): string {
    return this.service.adresseCsv(code);
  }
}
