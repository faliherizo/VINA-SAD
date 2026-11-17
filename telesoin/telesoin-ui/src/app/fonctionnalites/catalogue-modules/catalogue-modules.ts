import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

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
  imports: [DatePipe],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Catalogue des modules</h1>
        <p class="ts-entete-page__precision">
          Les modules que cette version de la plateforme sait offrir, et ce que chacun requiert.
          Le catalogue est déclaré par le code déployé : il ne se modifie pas ici.
        </p>
      </div>
    </header>

    <section class="ts-carte" aria-labelledby="titre-catalogue">
      <div class="ts-carte__entete">
        <h2 id="titre-catalogue">Modules</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

        @if (modules().length === 0) {
          <p class="vide">{{ chargement() ? 'Chargement du catalogue…' : 'Catalogue indisponible.' }}</p>
        } @else {
          <div class="tableau-defilant">
            <table>
              <caption class="ts-lecteur-ecran">
                Modules du catalogue, {{ modules().length }} lignes
              </caption>
              <thead>
                <tr>
                  <th scope="col">Module</th>
                  <th scope="col">Version</th>
                  <th scope="col">Requiert</th>
                  <th scope="col">Nature</th>
                  <th scope="col">Offre</th>
                  <th scope="col">État</th>
                </tr>
              </thead>
              <tbody>
                @for (module of modules(); track module.cle) {
                  <tr>
                    <th scope="row">
                      {{ module.libelle }}
                      <span class="cle ts-chiffres">{{ module.cle }}</span>
                    </th>
                    <td class="ts-chiffres">{{ module.version }}</td>
                    <td>
                      @if (module.dependances.length === 0) {
                        <span class="attenue">Aucun module</span>
                      } @else {
                        {{ libellesDe(module.dependances) }}
                      }
                    </td>
                    <td>{{ module.socle ? 'Socle, toujours actif' : 'Activable par établissement' }}</td>
                    <td class="offre">
                      @if (module.permissions.length > 0) {
                        <details>
                          <summary>
                            {{ module.permissions.length }}
                            {{ module.permissions.length > 1 ? 'permissions' : 'permission' }}<span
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
                        <span class="offre__ligne">Référentiels : {{ module.referentiels.join(' · ') }}</span>
                      }
                      @if (module.reglages.length > 0) {
                        <span class="offre__ligne">Réglages : {{ clesDe(module.reglages) }}</span>
                      }
                      @if (module.permissions.length + module.referentiels.length + module.reglages.length === 0) {
                        <span class="attenue">—</span>
                      }
                    </td>
                    <td>
                      @if (module.retireA) {
                        <span class="ts-badge ts-badge--urgente">Retiré</span>
                        <span class="date">le {{ module.retireA | date: 'mediumDate' }}</span>
                      } @else {
                        <span class="ts-badge">Disponible</span>
                        <span class="date">depuis le {{ module.declareA | date: 'mediumDate' }}</span>
                      }
                    </td>
                  </tr>
                }
              </tbody>
            </table>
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
    this.annonce.set(`${this.modules().length} module(s) au catalogue.`);
  }
}
