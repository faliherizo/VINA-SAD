import { DatePipe } from '@angular/common';
import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ElementDeNote, RUBRIQUES, RubriqueDeNote, parPublic } from './rubriques-de-note';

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

/** Devis 15.3 — une note de version parue ; « enVigueur » est faux tant que la date d'effet n'est pas venue. */
export interface VueNoteDeVersion {
  readonly numeroDeVersion: string;
  readonly titre: string;
  readonly publieeLe: string;
  readonly dateDEffet: string;
  readonly enVigueur: boolean;
  readonly elements: readonly ElementDeNote[];
}

export interface VueNouveautes {
  readonly version: VueVersion;
  readonly notes: readonly VueNote[];
  /** Absent d'un serveur antérieur au critère 15.3 : l'écran le lit comme une liste vide. */
  readonly notesDeVersion?: readonly VueNoteDeVersion[];
}

/**
 * Nouveautés (FONC-S12, Contrat 10.17 et 10.21) — la version en service, et ce que chaque livraison
 * a apporté.
 *
 * <p>Ouvert à tout compte : savoir ce qui a changé dans l'outil n'est pas réservé à l'exploitation.
 * Chaque note nomme le commit qui l'a livrée ; l'écran le montre pour que la note se vérifie.
 * Un commit ou une date que la construction ignore est dit « inconnu », jamais deviné.
 *
 * <p>Devis 15.3 (ADR-0038) — les notes de version publiées avant chaque mise à jour viennent en
 * premier : ce qui va changer, par rubrique et par public, avec la date d'effet en production.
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

      <section class="ts-carte" aria-labelledby="titre-notes-de-version">
        <div class="ts-carte__entete">
          <h2 id="titre-notes-de-version">Notes de version</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="precision">
            Chaque mise à jour est annoncée avant son déploiement : ce qui arrive, ce qui change, ses
            impacts connus et ce que l'on attend de vous.
          </p>
          @for (note of annonces(); track note.numeroDeVersion) {
            <article class="annonce" [attr.aria-labelledby]="'annonce-' + $index">
              <h3 class="annonce__titre" [id]="'annonce-' + $index">
                Version {{ note.numeroDeVersion }} — {{ note.titre }}
              </h3>
              <p class="annonce__meta">
                <span class="ts-badge">{{ note.enVigueur ? 'En vigueur' : 'À venir' }}</span>
                <span>
                  Date d'effet :
                  <time [attr.datetime]="note.dateDEffet">{{ note.dateDEffet | date: 'longDate' : 'UTC' }}</time>
                  · publiée le
                  <time [attr.datetime]="note.publieeLe">{{ note.publieeLe | date: 'longDate' : 'UTC' }}</time>
                </span>
              </p>
              @for (rubrique of rubriques; track rubrique.cle) {
                @if (groupes(note, rubrique.cle); as parPublic) {
                  @if (parPublic.length > 0) {
                    <h4 class="annonce__rubrique">{{ rubrique.libelle }}</h4>
                    @for (groupe of parPublic; track groupe.libelle) {
                      <p class="annonce__public">{{ groupe.libelle }}</p>
                      <ul class="annonce__elements">
                        @for (texte of groupe.textes; track $index) {
                          <li>{{ texte }}</li>
                        }
                      </ul>
                    }
                  }
                }
              }
            </article>
          } @empty {
            <p class="precision">Aucune note de version publiée pour le moment.</p>
          }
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

    .annonce {
      border-top: 1px solid var(--ts-bordure);
      padding-top: var(--ts-espace-3);
      margin-top: var(--ts-espace-3);
      min-width: 0;
    }

    .annonce__titre {
      margin: 0;
      font-size: 1.05rem;
      overflow-wrap: anywhere;
    }

    .annonce__meta {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-1) var(--ts-espace-2);
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .annonce__rubrique {
      margin: var(--ts-espace-3) 0 0;
      font-size: var(--ts-taille-s);
    }

    .annonce__public {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .annonce__elements {
      margin: var(--ts-espace-1) 0 0;
      padding-left: var(--ts-espace-4);
      overflow-wrap: anywhere;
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
  protected readonly rubriques = RUBRIQUES;

  protected annonces(): readonly VueNoteDeVersion[] {
    return this.nouveautes()?.notesDeVersion ?? [];
  }

  protected groupes(note: VueNoteDeVersion, rubrique: RubriqueDeNote): ReturnType<typeof parPublic> {
    return parPublic(note.elements, rubrique);
  }

  ngOnInit(): void {
    void this.charger();
  }

  private async charger(): Promise<void> {
    try {
      const vues = await firstValueFrom(this.http.get<VueNouveautes>(urlApi('/api/nouveautes')));
      this.nouveautes.set(vues);
      const parues = vues.notesDeVersion?.length ?? 0;
      this.annonce.set(
        `Version ${vues.version.numero}, ${vues.notes.length} ${vues.notes.length > 1 ? 'notes' : 'note'} de livraison` +
          (parues > 0 ? `, ${parues} ${parues > 1 ? 'notes' : 'note'} de version.` : '.'),
      );
    } catch {
      this.annonce.set('Les nouveautés sont indisponibles pour le moment.');
    } finally {
      this.chargement.set(false);
    }
  }
}
