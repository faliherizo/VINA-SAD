import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import {
  DictionnaireDeDonnees,
  ServiceDictionnaireDeDonnees,
  filtrerLesTables,
} from './service-dictionnaire-de-donnees';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DICTIONNAIRE_DE_DONNEES } from './libelles-dictionnaire-de-donnees';

/**
 * Dictionnaire de données (critère 11.3 du Devis, ADR-0034; FONC-T07) : chaque table que l'export complet
 * emporte, ses colonnes, leur type et leur signification tirée des commentaires de la base, puis ce que
 * l'export laisse et pourquoi. Une recherche réduit la liste; chaque table s'ouvre sur ses colonnes.
 */
@Component({
  selector: 'ts-dictionnaire-de-donnees',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [FormsModule],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.dictionnaire-de-donnees.dictionnaire-de-donnees') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.dictionnaire-de-donnees.chaque-table-des-donnees-de-l-etablissement') }}
        </p>
      </div>
      <a class="ts-bouton telecharger" [href]="adresseCsv">{{ t('ecran.dictionnaire-de-donnees.telecharger-le-dictionnaire-csv') }}</a>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (dictionnaire(); as contenu) {
      <section class="ts-carte" aria-labelledby="titre-tables">
        <div class="ts-carte__entete">
          <h2 id="titre-tables">{{ t('ecran.dictionnaire-de-donnees.tables', { tables: tables().length, tables2: contenu.tables.length }) }}</h2>
          <p class="aide">{{ t('ecran.dictionnaire-de-donnees.version-du-schema', { versionDuSchema: contenu.versionDuSchema }) }}</p>
        </div>
        <div class="ts-carte__corps">
          <div class="champ recherche">
            <label for="recherche-dictionnaire">{{ t('ecran.dictionnaire-de-donnees.chercher-une-table-une-colonne-ou-un-mot') }}</label>
            <input id="recherche-dictionnaire" class="ts-champ__controle" type="search" name="terme"
                   [ngModel]="terme()" (ngModelChange)="chercher($event)" />
          </div>
          <ul class="tables" [attr.aria-label]="t('ecran.dictionnaire-de-donnees.tables-decrites')">
            @for (table of tables(); track table.nom) {
              <li>
                <details class="table">
                  <summary>
                    <span class="table__nom">{{ table.nom }}</span>
                    <span class="table__signification">{{ table.signification || t('ecran.dictionnaire-de-donnees.sans-description') }}</span>
                  </summary>
                  <p class="aide">{{ t('ecran.dictionnaire-de-donnees.fichier-portee-colonne', { fichier: table.fichier, portee: table.portee, colonnes: table.colonnes.length }) }}</p>
                  <dl class="colonnes">
                    @for (colonne of table.colonnes; track colonne.nom) {
                      <div>
                        <dt>{{ colonne.nom }} <span class="type">{{ colonne.type }}{{ (colonne.obligatoire ? t('ecran.dictionnaire-de-donnees.obligatoire') : '') }}</span></dt>
                        <dd>{{ colonne.signification || t('ecran.dictionnaire-de-donnees.sans-description') }}</dd>
                      </div>
                    }
                  </dl>
                </details>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.dictionnaire-de-donnees.aucune-table-ne-correspond', { terme: terme() }) }}</li>
            }
          </ul>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-exclusions">
        <div class="ts-carte__entete">
          <h2 id="titre-exclusions">{{ t('ecran.dictionnaire-de-donnees.ce-que-l-export-laisse') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="colonnes">
            @for (exclusion of contenu.exclusions; track exclusion.objet) {
              <div>
                <dt>{{ exclusion.objet }}</dt>
                <dd>{{ exclusion.motif }}</dd>
              </div>
            }
          </dl>
        </div>
      </section>
    } @else if (erreur()) {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.dictionnaire-de-donnees.dictionnaire-indisponible') }}</strong>
        <span>{{ t('ecran.dictionnaire-de-donnees.le-dictionnaire-n-a-pas-pu-etre-lu') }}</span>
      </div>
    } @else {
      <div class="ts-squelette squelette"></div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .telecharger {
      min-height: 44px;
      display: inline-flex;
      align-items: center;
    }

    .aide,
    .vide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      margin-bottom: var(--ts-espace-4);
      max-width: 32rem;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .champ .ts-champ__controle {
      min-height: 44px;
    }

    .tables {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .table {
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      padding: 0 var(--ts-espace-3);
      min-width: 0;
    }

    .table summary {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      min-height: 44px;
      padding: var(--ts-espace-2) 0;
      cursor: pointer;
      overflow-wrap: anywhere;
    }

    .table__nom {
      font-family: var(--ts-police-chiffres, monospace);
      font-weight: var(--ts-graisse-forte);
    }

    .table__signification {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      flex: 1 1 16rem;
      min-width: 0;
    }

    .colonnes {
      display: grid;
      grid-template-columns: repeat(auto-fill, minmax(min(18rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      margin: var(--ts-espace-3) 0;
    }

    .colonnes div {
      min-width: 0;
    }

    .colonnes dt {
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }

    .colonnes dd {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .type {
      font-weight: normal;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .squelette {
      height: 16rem;
    }
  `,
})
export class DictionnaireDeDonneesEcran {
  protected readonly t = libellesDeLEcran(LIBELLES_DICTIONNAIRE_DE_DONNEES, { traduit: false });
  private readonly service = inject(ServiceDictionnaireDeDonnees);

  protected readonly adresseCsv = this.service.adresseCsv();
  protected readonly dictionnaire = signal<DictionnaireDeDonnees | null>(null);
  protected readonly erreur = signal(false);
  protected readonly terme = signal('');
  protected readonly annonce = signal('');
  protected readonly tables = computed(() => filtrerLesTables(this.dictionnaire()?.tables ?? [], this.terme()));

  constructor() {
    void this.charger();
  }

  protected chercher(terme: string): void {
    this.terme.set(terme);
    this.annonce.set(this.t('ecran.dictionnaire-de-donnees.table-s-correspondent', { tables: this.tables().length }));
  }

  private async charger(): Promise<void> {
    try {
      this.dictionnaire.set(await this.service.lire());
    } catch {
      this.erreur.set(true);
    }
  }
}
