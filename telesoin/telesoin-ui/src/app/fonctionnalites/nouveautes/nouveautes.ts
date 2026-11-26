import { HttpClient } from '@angular/common/http';
import { ChangeDetectionStrategy, Component, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ElementDeNote, RUBRIQUES, RubriqueDeNote, parPublic } from './rubriques-de-note';
import { CITATION, LibellesDeLInterface, libellesDeLEcran, scinder } from '../../noyau/libelles';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { FRANCAIS } from '../../noyau/langues';
import { LIBELLES_NOUVEAUTES } from './libelles-nouveautes';
import { LIBELLES_RUBRIQUES_DE_NOTE } from './libelles-rubriques-de-note';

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
  /** Langue du titre et des éléments (ADR-0122); absente d'un serveur antérieur, qui sert le français. */
  readonly langue?: string;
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
 *
 * <p>Critère 1.2 (ADR-0122) : l'écran suit la langue choisie, et relit les notes quand elle change. Une note de
 * version se lit en anglais si l'exploitation l'a rédigée entière en anglais; sinon elle s'affiche en français,
 * l'annonce (`lang`) et le dit. Les notes de livraison sont les messages de l'historique des changements, rédigés en
 * français : elles s'annoncent en français. Rien n'est traduit automatiquement.
 */
@Component({
  selector: 'ts-nouveautes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.nouveautes.nouveautes') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.nouveautes.la-version-de-la-plateforme-en-service') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (nouveautes(); as vues) {
      <section class="ts-carte" aria-labelledby="titre-version">
        <div class="ts-carte__entete">
          <h2 id="titre-version">{{ t('ecran.nouveautes.version-en-service') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="version">
            <div>
              <dt>{{ t('ecran.nouveautes.version') }}</dt>
              <dd class="ts-chiffres">{{ vues.version.numero }}</dd>
            </div>
            <div>
              <dt>{{ t('ecran.nouveautes.commit') }}</dt>
              <dd class="ts-chiffres">{{ vues.version.commit ?? t('ecran.nouveautes.inconnu-construite-hors-du-depot-git') }}</dd>
            </div>
            <div>
              <dt>{{ t('ecran.nouveautes.construite') }}</dt>
              <dd>
                @if (vues.version.construiteLe) {
                  <time [attr.datetime]="vues.version.construiteLe">
                    {{ vues.version.construiteLe | date: 'medium' }}
                  </time>
                } @else {
                  {{ t('ecran.nouveautes.inconnu') }}
                }
              </dd>
            </div>
          </dl>
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-notes-de-version">
        <div class="ts-carte__entete">
          <h2 id="titre-notes-de-version">{{ t('ecran.nouveautes.notes-de-version') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="precision">
            {{ t('ecran.nouveautes.chaque-mise-a-jour-est-annoncee-avant') }}
          </p>
          @for (note of annonces(); track note.numeroDeVersion) {
            <article class="annonce" [attr.aria-labelledby]="'annonce-' + $index">
              @let titre = scinder(t('ecran.nouveautes.version-2', { numeroDeVersion: note.numeroDeVersion, note: citation }));
              <h3 class="annonce__titre" [id]="'annonce-' + $index">
                {{ titre[0] }}<span [attr.lang]="langueDe(note)">{{ note.titre }}</span>{{ titre[1] }}
              </h3>
              @if (langueDe(note)) {
                <p class="precision">{{ t('ecran.nouveautes.note-en-francais') }}</p>
              }
              <p class="annonce__meta">
                <span class="ts-badge">{{ t(note.enVigueur ? 'ecran.nouveautes.en-vigueur' : 'ecran.nouveautes.a-venir') }}</span>
                <span>
                  {{ t('ecran.nouveautes.date-d-effet') }}
                  <time [attr.datetime]="note.dateDEffet">{{ note.dateDEffet | date: 'longDate' : 'UTC' }}</time>
                  {{ t('ecran.nouveautes.publiee') }}
                  <time [attr.datetime]="note.publieeLe">{{ note.publieeLe | date: 'longDate' : 'UTC' }}</time>
                </span>
              </p>
              @for (rubrique of rubriques; track rubrique.cle) {
                @if (groupes(note, rubrique.cle); as parPublic) {
                  @if (parPublic.length > 0) {
                    <h4 class="annonce__rubrique">{{ rubrique.libelle }}</h4>
                    @for (groupe of parPublic; track groupe.libelle) {
                      <p class="annonce__public">{{ groupe.libelle }}</p>
                      <ul class="annonce__elements" [attr.lang]="langueDe(note)">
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
            <p class="precision">{{ t('ecran.nouveautes.aucune-note-de-version-publiee-pour-le-moment') }}</p>
          }
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-notes">
        <div class="ts-carte__entete">
          <h2 id="titre-notes">{{ t('ecran.nouveautes.notes-de-livraison') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="precision">
            {{ t('ecran.nouveautes.chaque-note-reprend-un-commit-de-l-historique') }}
          </p>
          <ol class="notes">
            @for (note of vues.notes; track note.commit) {
              <li class="note">
                <p class="note__titre" [attr.lang]="langueDesLivraisons()">{{ note.titre }}</p>
                <p class="note__meta">
                  <time [attr.datetime]="note.date">{{ note.date | date: 'longDate' : 'UTC' }}</time>
                  {{ t('ecran.nouveautes.commit-2') }} <span class="ts-chiffres">{{ note.commit }}</span>
                </p>
                @if (note.references.length > 0) {
                  <ul class="note__references" [attr.aria-label]="t('ecran.nouveautes.exigences-livrees')">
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
        {{ t(chargement() ? 'ecran.nouveautes.chargement-des-nouveautes' : 'ecran.nouveautes.les-nouveautes-sont-indisponibles') }}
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
export class Nouveautes {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_NOUVEAUTES, ...LIBELLES_RUBRIQUES_DE_NOTE });
  private readonly http = inject(HttpClient);
  private readonly libelles = inject(LibellesDeLInterface);
  protected readonly citation = CITATION;
  protected readonly scinder = scinder;

  protected readonly nouveautes = signal<VueNouveautes | null>(null);
  protected readonly chargement = signal(true);
  protected readonly annonce = signal('');
  protected readonly rubriques = RUBRIQUES(this.t);

  protected annonces(): readonly VueNoteDeVersion[] {
    return this.nouveautes()?.notesDeVersion ?? [];
  }

  protected groupes(note: VueNoteDeVersion, rubrique: RubriqueDeNote): ReturnType<typeof parPublic> {
    return parPublic(note.elements, rubrique, this.t);
  }

  /** Lu à l'ouverture, puis relu dans la nouvelle langue quand la personne en change (ADR-0122). */
  private readonly lecture = effect(() => {
    this.libelles.langueServie();
    untracked(() => void this.charger());
  });

  /** La langue d'une note quand elle diffère de celle de l'écran (pas de version anglaise); rien sinon. */
  protected langueDe(note: VueNoteDeVersion): string | null {
    const langue = note.langue ?? FRANCAIS;
    return langue !== this.libelles.langueServie() ? langue : null;
  }

  /** Le français des messages de l'historique, quand l'écran sert une autre langue; rien sinon. */
  protected langueDesLivraisons(): string | null {
    return this.libelles.langueServie() === FRANCAIS ? null : FRANCAIS;
  }

  private async charger(): Promise<void> {
    try {
      const vues = await firstValueFrom(this.http.get<VueNouveautes>(urlApi('/api/nouveautes')));
      this.nouveautes.set(vues);
      const parues = vues.notesDeVersion?.length ?? 0;
      this.annonce.set(
        this.t(vues.notes.length > 1 ? 'ecran.nouveautes.version-notes-de-livraison' : 'ecran.nouveautes.version-note-de-livraison', { numero: vues.version.numero, notes: vues.notes.length, parues: (parues > 0 ? this.t(parues > 1 ? 'ecran.nouveautes.notes-de-version-2' : 'ecran.nouveautes.note-de-version', { parues }) : '.') }),
      );
    } catch {
      this.annonce.set(this.t('ecran.nouveautes.les-nouveautes-sont-indisponibles'));
    } finally {
      this.chargement.set(false);
    }
  }
}
