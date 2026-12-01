import { ChangeDetectionStrategy, Component, input, model } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CONSTRUCTEUR_DE_RAPPORTS } from './libelles-constructeur-de-rapports';
import { LIBELLES_SERVICE_CONSTRUCTEUR_DE_RAPPORTS } from './libelles-service-constructeur-de-rapports';
import {
  ColonneDuCatalogue,
  Comparaison,
  FiltreSaisi,
  LIBELLES_DES_COMPARAISONS,
  VueDuCatalogue,
} from './service-constructeur-de-rapports';

/** Au plus dix filtres, comme le serveur (DefinitionDeRapport.FILTRES_AU_PLUS). */
const FILTRES_AU_PLUS = 10;

/**
 * Les filtres d'une définition sur une vue analytique (critère 11.3 du Devis) : colonne, comparaison permise par sa
 * nature, valeur saisie selon cette nature. Partagés par le constructeur de rapports (ADR-0098) et les tuiles des
 * tableaux de bord (ADR-0139) : une seule manière de filtrer, quel que soit l'écran.
 */
@Component({
  selector: 'ts-filtres-de-la-vue',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <fieldset class="groupe">
      <legend>{{ t('ecran.constructeur-de-rapports.filtres') }}</legend>
      @for (filtre of filtres(); track $index; let rang = $index) {
        <div class="filtre">
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="prefixe() + '-colonne-' + rang">{{ t('ecran.constructeur-de-rapports.colonne-du-filtre', { rang: rang + 1 }) }}</label>
            <select [id]="prefixe() + '-colonne-' + rang" class="ts-champ__controle" [value]="filtre.colonne"
                    (change)="changer(rang, { colonne: $any($event.target).value })">
              @for (colonne of vue().colonnes; track colonne.nom) {
                <option [value]="colonne.nom" [selected]="colonne.nom === filtre.colonne">{{ colonne.nom }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="prefixe() + '-comparaison-' + rang">{{ t('ecran.constructeur-de-rapports.comparaison-du-filtre', { rang: rang + 1 }) }}</label>
            <select [id]="prefixe() + '-comparaison-' + rang" class="ts-champ__controle" [value]="filtre.operateur"
                    (change)="changer(rang, { operateur: $any($event.target).value })">
              @for (comparaison of comparaisonsDe(filtre.colonne); track comparaison) {
                <option [value]="comparaison" [selected]="comparaison === filtre.operateur">{{ libelles[comparaison] }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" [for]="prefixe() + '-valeur-' + rang">{{ t('ecran.constructeur-de-rapports.valeur-du-filtre', { rang: rang + 1 }) }}</label>
            @if (natureDe(filtre.colonne) === 'BOOLEEN') {
              <select [id]="prefixe() + '-valeur-' + rang" class="ts-champ__controle" [value]="filtre.valeur"
                      (change)="changer(rang, { valeur: $any($event.target).value })">
                <option value="">{{ t('ecran.constructeur-de-rapports.choisir') }}</option>
                <option value="vrai" [selected]="filtre.valeur === 'vrai'">{{ t('ecran.constructeur-de-rapports.vrai') }}</option>
                <option value="faux" [selected]="filtre.valeur === 'faux'">{{ t('ecran.constructeur-de-rapports.faux') }}</option>
              </select>
            } @else {
              <input [id]="prefixe() + '-valeur-' + rang" class="ts-champ__controle" maxlength="200"
                     [type]="typeDeSaisie(filtre.colonne)" [value]="filtre.valeur"
                     [attr.inputmode]="natureDe(filtre.colonne) === 'NOMBRE' ? 'decimal' : null"
                     (input)="changer(rang, { valeur: $any($event.target).value })" />
            }
          </div>
          <button type="button" class="ts-bouton ts-bouton--discret retirer" (click)="retirer(rang)">
            {{ t('ecran.constructeur-de-rapports.retirer-le-filtre', { rang: rang + 1 }) }}
          </button>
        </div>
      } @empty {
        <p class="aide">{{ t('ecran.constructeur-de-rapports.aucun-filtre-toutes-les-lignes-de-la-vue') }}</p>
      }
      <button type="button" class="ts-bouton" (click)="ajouter()" [disabled]="filtres().length >= filtresAuPlus">
        {{ t('ecran.constructeur-de-rapports.ajouter-un-filtre') }}
      </button>
    </fieldset>
  `,
  styles: `
    .filtre {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      align-items: flex-end;
    }

    .filtre .ts-champ {
      flex: 1 1 12rem;
      min-width: 0;
    }
  `,
})
export class FiltresDeLaVue {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_CONSTRUCTEUR_DE_RAPPORTS, ...LIBELLES_SERVICE_CONSTRUCTEUR_DE_RAPPORTS });
  protected readonly libelles = LIBELLES_DES_COMPARAISONS(this.t);
  protected readonly filtresAuPlus = FILTRES_AU_PLUS;

  readonly vue = input.required<VueDuCatalogue>();
  readonly filtres = model<readonly FiltreSaisi[]>([]);
  /** Préfixe des identifiants : deux écrans, ou deux formulaires d'un même écran, ne partagent pas les leurs. */
  readonly prefixe = input('filtre');

  protected ajouter(): void {
    const premiere = this.vue().colonnes[0];
    if (!premiere) {
      return;
    }
    this.filtres.update((filtres) => [...filtres, { colonne: premiere.nom, operateur: premiere.comparaisons[0]!, valeur: '' }]);
  }

  protected retirer(rang: number): void {
    this.filtres.update((filtres) => filtres.filter((_, indice) => indice !== rang));
  }

  /** Changer de colonne garde la comparaison si la nouvelle l'admet, et vide la valeur, saisie pour l'autre. */
  protected changer(rang: number, changement: Partial<FiltreSaisi>): void {
    this.filtres.update((filtres) =>
      filtres.map((filtre, indice) => {
        if (indice !== rang) {
          return filtre;
        }
        const nouveau = { ...filtre, ...changement };
        if (!changement.colonne) {
          return nouveau;
        }
        const admises = this.comparaisonsDe(changement.colonne);
        return { ...nouveau, operateur: admises.includes(nouveau.operateur) ? nouveau.operateur : admises[0]!, valeur: '' };
      }),
    );
  }

  protected comparaisonsDe(colonne: string): readonly Comparaison[] {
    return this.colonneDe(colonne)?.comparaisons ?? [];
  }

  protected natureDe(colonne: string): string {
    return this.colonneDe(colonne)?.nature ?? 'TEXTE';
  }

  protected typeDeSaisie(colonne: string): string {
    const nature = this.natureDe(colonne);
    return nature === 'DATE' || nature === 'INSTANT' ? 'date' : 'text';
  }

  private colonneDe(colonne: string): ColonneDuCatalogue | undefined {
    return this.vue().colonnes.find((candidate) => candidate.nom === colonne);
  }
}
