import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';

import {
  DictionnaireDeDonnees,
  ServiceDictionnaireDeDonnees,
  filtrerLesTables,
} from './service-dictionnaire-de-donnees';
import { LibellesDeLInterface, libellesDeLEcran } from '../../noyau/libelles';
import { FRANCAIS } from '../../noyau/langues';
import { LIBELLES_DICTIONNAIRE_DE_DONNEES } from './libelles-dictionnaire-de-donnees';

type CleDuDictionnaire = keyof typeof LIBELLES_DICTIONNAIRE_DE_DONNEES;

/** Les portées que le serveur écrit en clair (PerimetreDeLExport), par clé de libellé. */
const PORTEES: Readonly<Record<string, CleDuDictionnaire>> = {
  'établissement': 'ecran.dictionnaire-de-donnees.portee.etablissement',
  commune: 'ecran.dictionnaire-de-donnees.portee.commune',
  'établissement ou commune': 'ecran.dictionnaire-de-donnees.portee.etablissement-ou-commune',
  'vue analytique pseudonymisée': 'ecran.dictionnaire-de-donnees.portee.vue-analytique-pseudonymisee',
};

/** Les natures des colonnes des vues analytiques, écrites en clair (DictionnaireDeDonneesDuSchema.type). */
const TYPES: Readonly<Record<string, CleDuDictionnaire>> = {
  texte: 'ecran.dictionnaire-de-donnees.type.texte',
  nombre: 'ecran.dictionnaire-de-donnees.type.nombre',
  date: 'ecran.dictionnaire-de-donnees.type.date',
  'instant (UTC)': 'ecran.dictionnaire-de-donnees.type.instant-utc',
  'booléen': 'ecran.dictionnaire-de-donnees.type.booleen',
};

/**
 * Dictionnaire de données (critère 11.3 du Devis, ADR-0034; FONC-T07) : chaque table que l'export complet
 * emporte, ses colonnes, leur type et leur signification tirée des commentaires de la base, puis ce que
 * l'export laisse et pourquoi. Une recherche réduit la liste; chaque table s'ouvre sur ses colonnes.
 *
 * <p>Critère 1.2 (ADR-0122) : l'écran, les portées et les natures de colonnes suivent la langue choisie; les
 * descriptions et les motifs d'exclusion sont les commentaires de la base, rédigés en français et remis tels quels
 * avec l'export — ils s'annoncent en français (WCAG 3.1.2), et l'écran le dit.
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
        @if (langueDesDescriptions()) {
          <p class="ts-entete-page__precision">{{ t('ecran.dictionnaire-de-donnees.descriptions-en-francais') }}</p>
        }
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
                    @if (table.signification) {
                      <span class="table__signification" [attr.lang]="langueDesDescriptions()">{{ table.signification }}</span>
                    } @else {
                      <span class="table__signification">{{ t('ecran.dictionnaire-de-donnees.sans-description') }}</span>
                    }
                  </summary>
                  <p class="aide">{{ t('ecran.dictionnaire-de-donnees.fichier-portee-colonne', { fichier: table.fichier, portee: portee(table.portee), colonnes: table.colonnes.length }) }}</p>
                  <dl class="colonnes">
                    @for (colonne of table.colonnes; track colonne.nom) {
                      <div>
                        <dt>{{ colonne.nom }} <span class="type">{{ type(colonne.type) }}{{ (colonne.obligatoire ? t('ecran.dictionnaire-de-donnees.obligatoire') : '') }}</span></dt>
                        @if (colonne.signification) {
                          <dd [attr.lang]="langueDesDescriptions()">{{ colonne.signification }}</dd>
                        } @else {
                          <dd>{{ t('ecran.dictionnaire-de-donnees.sans-description') }}</dd>
                        }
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
                <dd [attr.lang]="langueDesDescriptions()">{{ exclusion.motif }}</dd>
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
  protected readonly t = libellesDeLEcran(LIBELLES_DICTIONNAIRE_DE_DONNEES);
  private readonly service = inject(ServiceDictionnaireDeDonnees);
  private readonly libelles = inject(LibellesDeLInterface);

  /** Le français des commentaires de la base, quand l'écran sert une autre langue; rien sinon. */
  protected readonly langueDesDescriptions = computed(() =>
    this.libelles.langueServie() === FRANCAIS ? null : FRANCAIS,
  );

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

  /** Une portée connue, dans la langue de l'écran; une autre, telle que le serveur l'écrit. */
  protected portee(portee: string): string {
    const cle = PORTEES[portee];
    return cle ? this.t(cle) : portee;
  }

  /** Une nature de colonne analytique, dans la langue de l'écran; un type SQL reste tel quel. */
  protected type(type: string): string {
    const cle = TYPES[type];
    return cle ? this.t(cle) : type;
  }

  private async charger(): Promise<void> {
    try {
      this.dictionnaire.set(await this.service.lire());
    } catch {
      this.erreur.set(true);
    }
  }
}
