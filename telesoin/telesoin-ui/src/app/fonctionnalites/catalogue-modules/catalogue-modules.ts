import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CATALOGUE_MODULES } from './libelles-catalogue-modules';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

interface VueModule {
  readonly cle: string;
  readonly libelle: string;
  readonly version: string;
  readonly dependances: readonly string[];
  readonly socle: boolean;
  readonly declareA: string;
  readonly retireA: string | null;
  /** DYN-SA-04 — permissions offertes, référentiels fournis; DYN-SA-05 — réglages par établissement. */
  readonly permissions: readonly string[];
  readonly referentiels: readonly string[];
  readonly reglages: readonly { readonly cle: string }[];
}

/**
 * Catalogue des modules (SA-03, US-103) — ce que la version déployée sait offrir.
 *
 * <p>En lecture seule, et l'écran le dit : le catalogue est déclaré par le code, aucun formulaire ne
 * l'alimente. Un module retiré reste affiché, daté de son retrait, parce que des établissements ont
 * pu l'utiliser.
 */
@Component({
  selector: 'ts-catalogue-modules',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, DateRegionale],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.catalogue-modules.catalogue-des-modules') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.catalogue-modules.les-modules-que-cette-version-de-la-plateforme') }}
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-catalogue">
      <div class="ts-carte__entete">
        <h2 id="titre-catalogue">{{ t('ecran.catalogue-modules.modules') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (modules().length === 0) {
          <p class="vide">{{ t(chargement() ? 'ecran.catalogue-modules.chargement-du-catalogue' : 'ecran.catalogue-modules.catalogue-indisponible') }}</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">
                {{ t('ecran.catalogue-modules.modules-du-catalogue-lignes', { modules: modules().length }) }}
              </caption>
              <thead>
                <tr>
                  <th scope="col">{{ t('ecran.catalogue-modules.module') }}</th>
                  <th scope="col">{{ t('ecran.catalogue-modules.version') }}</th>
                  <th scope="col">{{ t('ecran.catalogue-modules.requiert') }}</th>
                  <th scope="col">{{ t('ecran.catalogue-modules.nature') }}</th>
                  <th scope="col">{{ t('ecran.catalogue-modules.offre') }}</th>
                  <th scope="col">{{ t('ecran.catalogue-modules.etat') }}</th>
                </tr>
              </thead>
              <tbody>
                @for (module of pagesDesModules.elements(); track module.cle) {
                  <tr>
                    <th scope="row">
                      {{ module.libelle }}
                      <span class="cle ts-chiffres">{{ module.cle }}</span>
                    </th>
                    <td class="ts-chiffres">{{ module.version }}</td>
                    <td>
                      @if (module.dependances.length === 0) {
                        <span class="attenue">{{ t('ecran.catalogue-modules.aucun-module') }}</span>
                      } @else {
                        {{ libellesDe(module.dependances) }}
                      }
                    </td>
                    <td>{{ t(module.socle ? 'ecran.catalogue-modules.socle-toujours-actif' : 'ecran.catalogue-modules.activable-par-etablissement') }}</td>
                    <td class="offre">
                      @if (module.permissions.length > 0) {
                        <details>
                          <summary>
                            {{ module.permissions.length }}
                            {{ t(module.permissions.length > 1 ? 'ecran.catalogue-modules.permissions' : 'ecran.catalogue-modules.permission') }}<span
                              class="ts-lecteur-ecran"
                            >
                              — {{ module.libelle }}</span
                            >
                          </summary>
                          <ul>
                            @for (permission of module.permissions; track permission) {
                              <li class="ts-chiffres">{{ permission }}</li>
                            }
                          </ul>
                        </details>
                      }
                      @if (module.referentiels.length > 0) {
                        <span class="offre__ligne">{{ t('ecran.catalogue-modules.referentiels', { referentiels: module.referentiels.join(' · ') }) }}</span>
                      }
                      @if (module.reglages.length > 0) {
                        <span class="offre__ligne">{{ t('ecran.catalogue-modules.reglages', { clesDe: clesDe(module.reglages) }) }}</span>
                      }
                      @if (module.permissions.length + module.referentiels.length + module.reglages.length === 0) {
                        <span class="attenue">—</span>
                      }
                    </td>
                    <td>
                      @if (module.retireA) {
                        <span class="ts-badge ts-badge--urgente">{{ t('ecran.catalogue-modules.retire') }}</span>
                        <span class="date">{{ t('ecran.catalogue-modules.le', { retireA: (module.retireA | date: 'mediumDate') }) }}</span>
                      } @else {
                        <span class="ts-badge">{{ t('ecran.catalogue-modules.disponible') }}</span>
                        <span class="date">{{ t('ecran.catalogue-modules.depuis', { declareA: (module.declareA | date: 'mediumDate') }) }}</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
            <ts-pagination [pagination]="pagesDesModules" [objet]="t('ecran.catalogue-modules.modules-du-catalogue-lignes', { modules: modules().length })" />
          </div>
        }
      </div>
    </section>
  `,
  styles: `
    .cle,
    .date {
      display: block;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-xs);
      font-weight: normal;
    }

    .attenue,
    .vide {
      color: var(--ts-texte-attenue);
    }

    .offre {
      font-size: var(--ts-taille-s);
    }

    .offre__ligne {
      display: block;
    }

    .offre summary {
      cursor: pointer;
      min-height: 24px;
    }

    .offre ul {
      margin: var(--ts-espace-1) 0 0;
      padding-left: var(--ts-espace-3);
    }

    th[scope='row'] {
      text-align: left;
    }

    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }
  `,
})
export class CatalogueModules implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_CATALOGUE_MODULES);
  protected readonly pagesDesModules = new PaginationLocale(() => this.modules());
  private readonly http = inject(HttpClient);

  protected readonly modules = signal<readonly VueModule[]>([]);
  protected readonly chargement = signal(true);
  protected readonly annonce = signal('');
  private readonly libelles = computed(
    () => new Map(this.modules().map((module) => [module.cle, module.libelle] as const)),
  );

  ngOnInit(): void {
    void this.charger();
  }

  protected clesDe(reglages: readonly { readonly cle: string }[]): string {
    return reglages.map((reglage) => reglage.cle).join(' · ');
  }

  /** Les dépendances sont des clés : on les montre sous le libellé que le catalogue leur donne. */
  protected libellesDe(cles: readonly string[]): string {
    return cles.map((cle) => this.libelles().get(cle) ?? cle).join(' · ');
  }

  private async charger(): Promise<void> {
    this.modules.set(
      await firstValueFrom(this.http.get<VueModule[]>(urlApi('/api/exploitation/modules'))).catch(
        () => [],
      ),
    );
    this.chargement.set(false);
    this.annonce.set(this.t('ecran.catalogue-modules.module-s-au-catalogue', { modules: this.modules().length }));
  }
}
