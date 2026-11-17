import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

/** Version servie, telle que la construction l'a écrite ; commit et date peuvent être inconnus. */
export interface VueVersion {
  readonly numero: string;
  readonly commit: string | null;
  readonly construiteLe: string | null;
}

export interface VueNote {
  readonly date: string;
  readonly commit: string;
  readonly titre: string;
  readonly references: readonly string[];
}

export interface VueNouveautes {
  readonly version: VueVersion;
  readonly notes: readonly VueNote[];
}

/**
 * Nouveautés (FONC-S12, Contrat 10.17 et 10.21) — la version en service, et ce que chaque livraison
 * a apporté.
 *
 * <p>Ouvert à tout compte : savoir ce qui a changé dans l'outil n'est pas réservé à l'exploitation.
 * Chaque note nomme le commit qui l'a livrée ; l'écran le montre pour que la note se vérifie.
 * Un commit ou une date que la construction ignore est dit « inconnu », jamais deviné.
 */
@Component({
  selector: 'ts-nouveautes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>Nouveautés</h1>
        <p class="ts-entete-page__precision">
          La version de la plateforme en service, et ce que chaque livraison a apporté, la plus
          récente d'abord.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (nouveautes(); as vues) {
      <section class="ts-carte" aria-labelledby="titre-version">
        <div class="ts-carte__entete">
          <h2 id="titre-version">Version en service</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="version">
            <div>
              <dt>Version</dt>
              <dd class="ts-chiffres">{{ vues.version.numero }}</dd>
            </div>
            <div>
              <dt>Commit</dt>
              <dd class="ts-chiffres">{{ vues.version.commit ?? 'Inconnu : construite hors du dépôt git' }}</dd>
            </div>
            <div>
              <dt>Construite le</dt>
              <dd>
                @if (vues.version.construiteLe) {
                  <time [attr.datetime]="vues.version.construiteLe">
                    {{ vues.version.construiteLe | date: 'medium' }}
                  </time>
                } @else {
                  Inconnu
                }
              </dd>
            </div>
          </dl>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-notes">
        <div class="ts-carte__entete">
          <h2 id="titre-notes">Notes de livraison</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="precision">
            Chaque note reprend un commit de l'historique du dépôt : sa date, son titre et les
            exigences qu'il livre.
          </p>
          <ol class="notes">
            @for (note of vues.notes; track note.commit) {
              <li class="note">
                <p class="note__titre">{{ note.titre }}</p>
                <p class="note__meta">
                  <time [attr.datetime]="note.date">{{ note.date | date: 'longDate' : 'UTC' }}</time>
                  · commit <span class="ts-chiffres">{{ note.commit }}</span>
                </p>
                @if (note.references.length > 0) {
                  <ul class="note__references" aria-label="Exigences livrées">
                    @for (reference of note.references; track reference) {
                      <li class="ts-badge">{{ reference }}</li>
                    }
                  </ul>
                }
              </li>
            }
          </ol>
        </div>
      </section>
    } @else {
      <p class="precision">
        {{ chargement() ? 'Chargement des nouveautés…' : 'Les nouveautés sont indisponibles pour le moment.' }}
      </p>
    }
  `,
  styles: `
    :host {
      display: grid;
      gap: var(--ts-espace-4);
    }

    .version {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(12rem, 1fr));
      gap: var(--ts-espace-3);
      margin: 0;
    }

    .version dt {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .version dd {
      margin: 0;
      font-weight: 600;
      overflow-wrap: anywhere;
    }

    .precision,
    .note__meta {
      color: var(--ts-texte-attenue);
    }

    .notes {
      list-style: none;
      margin: 0;
      padding: 0;
      display: grid;
      gap: var(--ts-espace-3);
    }

    .note {
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-3);
      min-width: 0;
    }

    .note__titre {
      margin: 0;
      font-weight: 600;
      overflow-wrap: anywhere;
    }

    .note__meta {
      margin: var(--ts-espace-1) 0 0;
      font-size: var(--ts-taille-s);
    }

    .note__references {
      list-style: none;
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1);
      margin: var(--ts-espace-2) 0 0;
      padding: 0;
    }
  `,
})
export class Nouveautes implements OnInit {
  private readonly http = inject(HttpClient);

  protected readonly nouveautes = signal<VueNouveautes | null>(null);
  protected readonly chargement = signal(true);
  protected readonly annonce = signal('');

  ngOnInit(): void {
    void this.charger();
  }

  private async charger(): Promise<void> {
    try {
      const vues = await firstValueFrom(this.http.get<VueNouveautes>(urlApi('/api/nouveautes')));
      this.nouveautes.set(vues);
      this.annonce.set(
        `Version ${vues.version.numero}, ${vues.notes.length} ${vues.notes.length > 1 ? 'notes' : 'note'} de livraison.`,
      );
    } catch {
      this.annonce.set('Les nouveautés sont indisponibles pour le moment.');
    } finally {
      this.chargement.set(false);
    }
  }
}
