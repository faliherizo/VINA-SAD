import { ChangeDetectionStrategy, Component, OnInit, inject, signal } from '@angular/core';

import { CiblageDeGabarit, VueGabaritDeNote } from '../../partage/service-redaction-de-note';
import { Dimension, ServiceFormulairesEnrichis } from './service-formulaires-enrichis';
import { ServiceGabaritsDeNotes } from './service-gabarits-de-notes';
import { libellesDeLEcran, Traduction, livre } from '../../noyau/libelles';
import { LIBELLES_GABARITS_DE_NOTES } from './libelles-gabarits-de-notes';

const DIMENSIONS = (traduire: Traduction<keyof typeof LIBELLES_GABARITS_DE_NOTES> = livre(LIBELLES_GABARITS_DE_NOTES)): readonly { readonly cle: Dimension; readonly libelle: string }[] => ([
  { cle: 'professions', get libelle() { return traduire('ecran.gabarits-de-notes.professions'); } },
  { cle: 'roles', get libelle() { return traduire('ecran.gabarits-de-notes.roles'); } },
  { cle: 'services', get libelle() { return traduire('ecran.gabarits-de-notes.services'); } },
  { cle: 'programmes', get libelle() { return traduire('ecran.gabarits-de-notes.programmes'); } },
  { cle: 'territoires', get libelle() { return traduire('ecran.gabarits-de-notes.territoires'); } },
  { cle: 'contextes', get libelle() { return traduire('ecran.gabarits-de-notes.contextes-d-intervention'); } },
]);

const AUCUN_CIBLAGE: CiblageDeGabarit = {
  professions: [],
  roles: [],
  services: [],
  programmes: [],
  territoires: [],
  contextes: [],
};

/**
 * Gabarits de notes d'intervention (critère 4.9 du Devis, ADR-0057) : un texte de départ, le type de note
 * qu'il amorce, et son ciblage par profession, rôle, service, programme, territoire et contexte
 * d'intervention — les dimensions mêmes des formulaires, lues du même service.
 *
 * <p>Chaque enregistrement est une version nouvelle; retirer un gabarit en ajoute une, inactive. Les
 * brouillons déjà amorcés et les notes inscrites ne changent pas.
 */
@Component({
  selector: 'ts-gabarits-de-notes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  providers: [ServiceGabaritsDeNotes],
  template: `
    <section class="ts-carte gabarits" aria-labelledby="titre-gabarits-de-notes">
      <div class="ts-carte__entete">
        <h2 id="titre-gabarits-de-notes">{{ t('ecran.gabarits-de-notes.gabarits-de-notes-d-intervention') }}</h2>
      </div>
      <p class="precision">
        {{ t('ecran.gabarits-de-notes.un-gabarit-propose-un-texte-de-depart') }}
      </p>
      <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

      @if (service.gabarits().length === 0) {
        <p class="precision">{{ t('ecran.gabarits-de-notes.aucun-gabarit-n-est-encore-defini') }}</p>
      } @else {
        <ul class="liste">
          @for (gabarit of service.gabarits(); track gabarit.code) {
            <li>
              <span class="liste__resume">
                <strong>{{ gabarit.libelle }}</strong> {{ t(gabarit.actif ? 'ecran.gabarits-de-notes.version-propose' : 'ecran.gabarits-de-notes.version-retire', { gabarit: gabarit.code, version: gabarit.version, ciblage: ciblage(gabarit) }) }}
              </span>
              <span class="liste__actions">
                <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.gabarits-de-notes.modifier-le-gabarit', { gabarit: gabarit.libelle })"
                        (click)="modifier(gabarit)">
                  {{ t('ecran.gabarits-de-notes.modifier') }}
                </button>
                <button type="button" class="ts-bouton"
                        [attr.aria-label]="t(gabarit.actif ? 'ecran.gabarits-de-notes.retirer-le-gabarit' : 'ecran.gabarits-de-notes.retablir-le-gabarit', { gabarit: gabarit.libelle })"
                        (click)="basculerLeRetrait(gabarit)">
                  {{ t(gabarit.actif ? 'ecran.gabarits-de-notes.retirer' : 'ecran.gabarits-de-notes.retablir') }}
                </button>
              </span>
            </li>
          }
        </ul>
      }

      <form class="formulaire" (submit)="enregistrer($event)">
        <h3>{{ t(edite() ? 'ecran.gabarits-de-notes.modifier-le-gabarit-2' : 'ecran.gabarits-de-notes.nouveau-gabarit') }}</h3>
        <div class="champs">
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.gabarits-de-notes.code-du-gabarit') }}</span>
            <input id="code-du-gabarit" type="text" class="ts-champ__controle" maxlength="64" autocomplete="off"
                   required [value]="code()" [readOnly]="edite()" aria-describedby="aide-code-du-gabarit"
                   (input)="code.set($any($event.target).value)" />
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.gabarits-de-notes.libelle-du-gabarit') }}</span>
            <input id="libelle-du-gabarit" type="text" class="ts-champ__controle" maxlength="120" autocomplete="off"
                   required [value]="libelle()" (input)="libelle.set($any($event.target).value)" />
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.gabarits-de-notes.type-de-note-amorce') }}</span>
            <select id="type-du-gabarit" class="ts-champ__controle" (change)="type.set($any($event.target).value)">
              <option value="" [selected]="type() === ''">{{ t('ecran.gabarits-de-notes.au-choix-de-l-intervenante') }}</option>
              @for (valeur of service.types(); track valeur.id) {
                <option [value]="valeur.id" [selected]="valeur.id === type()">{{ valeur.libelle }}</option>
              }
            </select>
          </label>
        </div>
        <p id="aide-code-du-gabarit" class="precision">
          {{ t('ecran.gabarits-de-notes.lettres-chiffres-ou-le-code-ne-change-plus-il') }}
        </p>
        <label class="ts-champ">
          <span class="ts-champ__intitule">{{ t('ecran.gabarits-de-notes.texte-de-depart') }}</span>
          <textarea id="texte-du-gabarit" class="ts-champ__controle" rows="4" maxlength="4000" required
                    [value]="texte()" (input)="texte.set($any($event.target).value)"></textarea>
        </label>

        @if (enrichi.dimensions(); as offertes) {
          <div class="dimensions">
            @for (dimension of dimensions; track dimension.cle) {
              <fieldset class="dimension">
                <legend>{{ dimension.libelle }}<span class="ts-lecteur-ecran"> {{ t('ecran.gabarits-de-notes.du-gabarit') }}</span></legend>
                @for (option of offertes[dimension.cle]; track option.code) {
                  <label class="case">
                    <input type="checkbox" [checked]="estCochee(dimension.cle, option.code)"
                           (change)="basculer(dimension.cle, option.code, $event)" />
                    <span>{{ option.libelle }}{{ (option.active ? '' : ' ' + t('ecran.gabarits-de-notes.desactivee')) }}</span>
                  </label>
                } @empty {
                  <p class="precision">{{ t('ecran.gabarits-de-notes.aucune-valeur-declaree') }}</p>
                }
              </fieldset>
            }
          </div>
        } @else {
          <p class="precision">{{ t('ecran.gabarits-de-notes.les-dimensions-de-l-etablissement-ne-sont-pas') }}</p>
        }

        <div class="actions">
          <button id="enregistrer-le-gabarit" type="submit" class="ts-bouton ts-bouton--principal"
                  [disabled]="!pret()">
            {{ t('ecran.gabarits-de-notes.enregistrer-le-gabarit') }}
          </button>
          @if (edite()) {
            <button type="button" class="ts-bouton" (click)="reinitialiser()">{{ t('ecran.gabarits-de-notes.nouveau-gabarit') }}</button>
          }
        </div>
      </form>
    </section>
  `,
  styles: `
    .gabarits,
    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .gabarits {
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    h2,
    h3 {
      margin: 0;
    }

    .precision {
      margin: 0;
      color: var(--ts-texte-attenue);
      max-width: 70ch;
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .liste li {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: 0.5rem;
    }

    .liste__resume {
      flex: 1 1 18rem;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .liste__actions,
    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .champs,
    .dimensions {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    .dimension {
      border: 1px solid var(--ts-bordure);
      border-radius: 0.5rem;
      padding: var(--ts-espace-3);
      margin: 0;
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-3);
      min-width: 0;
    }

    .dimension legend {
      font-weight: 600;
      padding: 0 var(--ts-espace-1);
    }

    .case {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: 2.75rem;
      overflow-wrap: anywhere;
    }

    /* WCAG 2.2 (2.5.8) : une case à cocher atteint 24 px, sans compter son libellé. */
    input[type='checkbox'] {
      inline-size: 1.5rem;
      block-size: 1.5rem;
    }
  `,
})
export class GabaritsDeNotes implements OnInit {
  protected readonly t = libellesDeLEcran(LIBELLES_GABARITS_DE_NOTES);
  protected readonly service = inject(ServiceGabaritsDeNotes);
  protected readonly enrichi = inject(ServiceFormulairesEnrichis);
  protected readonly dimensions = DIMENSIONS(this.t);

  protected readonly code = signal('');
  protected readonly libelle = signal('');
  protected readonly type = signal('');
  protected readonly texte = signal('');
  protected readonly selection = signal<CiblageDeGabarit>(AUCUN_CIBLAGE);
  protected readonly edite = signal(false);
  protected readonly annonce = signal('');

  ngOnInit(): void {
    void this.service.charger();
    void this.enrichi.chargerLesDimensions();
  }

  protected pret(): boolean {
    return [this.code(), this.libelle(), this.texte()].every((valeur) => valeur.trim().length > 0);
  }

  /** Le ciblage en mots : « pour tous », ou les dimensions qui restreignent. */
  protected ciblage(gabarit: VueGabaritDeNote): string {
    const restreintes = DIMENSIONS(this.t).filter((dimension) => gabarit.applicabilite[dimension.cle].length > 0)
      .map((dimension) => `${dimension.libelle.toLowerCase()} : ${gabarit.applicabilite[dimension.cle].join(', ')}`);
    return restreintes.length === 0 ? this.t('ecran.gabarits-de-notes.propose-a-tous') : restreintes.join(' · ');
  }

  protected estCochee(dimension: Dimension, code: string): boolean {
    return this.selection()[dimension].includes(code);
  }

  protected basculer(dimension: Dimension, code: string, evenement: Event): void {
    const cochee = (evenement.target as HTMLInputElement).checked;
    this.selection.update((selection) => {
      const autres = selection[dimension].filter((valeur) => valeur !== code);
      return { ...selection, [dimension]: cochee ? [...autres, code] : autres };
    });
  }

  protected modifier(gabarit: VueGabaritDeNote): void {
    this.code.set(gabarit.code);
    this.libelle.set(gabarit.libelle);
    this.type.set(gabarit.type ?? '');
    this.texte.set(gabarit.texte);
    this.selection.set({ ...AUCUN_CIBLAGE, ...gabarit.applicabilite });
    this.edite.set(true);
    this.annonce.set(this.t('ecran.gabarits-de-notes.gabarit-ouvert-pour-modification', { gabarit: gabarit.libelle }));
  }

  protected async basculerLeRetrait(gabarit: VueGabaritDeNote): Promise<void> {
    await this.service.definir(gabarit.code, { libelle: gabarit.libelle, type: gabarit.type, texte: gabarit.texte,
      applicabilite: gabarit.applicabilite, actif: !gabarit.actif });
  }

  protected async enregistrer(evenement: Event): Promise<void> {
    evenement.preventDefault();
    if (!this.pret()) {
      return;
    }
    const enregistre = await this.service.definir(this.code().trim(), {
      libelle: this.libelle().trim(),
      type: this.type() || null,
      texte: this.texte(),
      applicabilite: this.selection(),
      actif: true,
    });
    if (enregistre) {
      this.reinitialiser();
      this.annonce.set(this.t('ecran.gabarits-de-notes.gabarit-enregistre'));
    }
  }

  protected reinitialiser(): void {
    this.code.set('');
    this.libelle.set('');
    this.type.set('');
    this.texte.set('');
    this.selection.set(AUCUN_CIBLAGE);
    this.edite.set(false);
  }
}
