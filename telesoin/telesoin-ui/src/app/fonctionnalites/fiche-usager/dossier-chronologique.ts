import { DateRegionale, regionDuDocument } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';

import { aUnePageSuivante, accumuler, Page } from '../../partage/modeles-pagination';
import {
  ElementDeChronologie,
  EquipeDuFiltre,
  FiltresDuDossier,
  filtresVides,
  ModificationDuDossier,
  nombreDeFiltres,
  RubriqueDuDossier,
  ServiceChronologieDuDossier,
  ValeurCitee,
} from './service-chronologie-du-dossier';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_DOSSIER_CHRONOLOGIQUE } from './libelles-dossier-chronologique';

/** Largeur à partir de laquelle les filtres s'ouvrent d'emblée (maquette E06, « Largeurs »). */
const LARGEUR_DES_FILTRES_OUVERTS = '(min-width: 1024px)';

function ecranLarge(): boolean {
  return typeof window !== 'undefined' && !!window.matchMedia?.(LARGEUR_DES_FILTRES_OUVERTS).matches;
}

/** Les deux lectures du dossier : ce qui est arrivé (3.6), et qui a modifié quoi (3.4). */
export type VueDuDossier = 'chronologie' | 'historique';

/**
 * Onglets « Chronologie » et « Historique » de l'espace de l'usager (critères 3.4, 3.6, 4.6 et 4.7 du Devis,
 * ADR-0042; maquette E06, US-570).
 *
 * <p>Deux lectures : la chronologie range ce qui est arrivé par date d'effet, l'historique range les écritures par
 * date de consignation. Chaque rubrique est lue par le serveur sous ses propres droits; l'écran ne cache ni
 * n'invente rien. Le nom de l'usager, le fil d'Ariane et le passage d'une lecture à l'autre sont portés par
 * l'espace (bandeau et onglets).
 *
 * <p>Les filtres forment une recherche (`role="search"`) placée au-dessus de la liste, qu'elle pousse vers le bas :
 * ouverts d'emblée sur un écran large, repliés derrière « Filtres (n actifs) » sur tablette et téléphone. Les filtres
 * d'appoint (rubriques, auteur, équipe) se déplient sous « Plus de filtres ». Appliquer ne déplace pas le focus : le
 * nombre d'éléments affichés est annoncé. Les détails d'un élément se déplient sur place; les signalements (note
 * tardive, rectification, annulation) et les compléments (addenda, rectification avec motif) sont écrits en toutes
 * lettres sous l'élément, l'original restant lisible — rien n'est barré ni masqué.
 */
@Component({
  selector: 'ts-dossier-chronologique',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule],
  styles: `
    .entete {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      margin-bottom: var(--ts-espace-4);
    }

    .entete h2,
    .entete p {
      margin: 0;
    }

    .entete p {
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .volet {
      margin-bottom: var(--ts-espace-4);
    }

    .supplementaires {
      grid-column: 1 / -1;
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
      gap: var(--ts-espace-4);
    }

    .vide {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-3);
    }

    .barre {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-3);
      margin-bottom: var(--ts-espace-4);
    }

    .compte {
      margin: 0;
      color: var(--ts-texte-attenue);
    }

    .filtres {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(100%, 14rem), 1fr));
      gap: var(--ts-espace-4);
    }

    .filtres fieldset {
      grid-column: 1 / -1;
      margin: 0;
      padding: 0;
      border: 0;
      min-width: 0;
    }

    .filtres legend {
      margin-bottom: var(--ts-espace-2);
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-texte-attenue);
    }

    .cases {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-4);
    }

    /* Cible d'au moins 24 px (WCAG 2.2, 2.5.8) : la case native n'en fait que 20. */
    .cases input[type='checkbox'] {
      inline-size: 24px;
      block-size: 24px;
      margin: 0;
      flex: none;
    }

    .cases label {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-2);
      min-height: var(--ts-cible-min);
    }

    .cases input {
      width: 1.25rem;
      height: 1.25rem;
    }

    .actions {
      grid-column: 1 / -1;
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .erreur {
      color: var(--ts-critique);
      font-size: var(--ts-taille-xs);
    }

    .liste {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .element__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-2);
    }

    .element__entete h3,
    .element__titre {
      margin: 0;
      font-size: var(--ts-taille-m);
      overflow-wrap: anywhere;
    }

    .meta {
      margin: var(--ts-espace-1) 0 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    .signalements {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1);
      margin: var(--ts-espace-2) 0 0;
      padding: 0;
      list-style: none;
    }

    .texte {
      white-space: pre-line;
      overflow-wrap: anywhere;
      margin: var(--ts-espace-2) 0 0;
    }

    .details {
      margin-top: var(--ts-espace-3);
      padding-top: var(--ts-espace-3);
      border-top: 1px solid var(--ts-bordure);
    }

    .details dl {
      display: grid;
      grid-template-columns: max-content minmax(0, 1fr);
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
    }

    .details dt {
      color: var(--ts-texte-attenue);
    }

    .details dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .complements {
      margin: var(--ts-espace-3) 0 0;
      padding-left: var(--ts-espace-4);
    }

    .complements li + li {
      margin-top: var(--ts-espace-2);
    }

    .changements {
      margin: var(--ts-espace-2) 0 0;
      padding-left: var(--ts-espace-4);
      overflow-wrap: anywhere;
    }

    .suite {
      display: flex;
      justify-content: center;
      margin-top: var(--ts-espace-4);
    }
  `,
  template: `
    <header class="entete">
      <h2>{{ titre() }}</h2>
      <p>
        @if (estLaChronologie()) {
          {{ t('ecran.dossier-chronologique.ce-qui-est-arrive-toutes-rubriques-confondues') }}
        } @else {
          {{ t('ecran.dossier-chronologique.qui-a-modifie-quoi-et-quand-toutes-rubriques') }}
        }
      </p>
    </header>

    <div class="barre">
      <p class="compte" role="status">{{ annonce() }}</p>
      <button
        type="button"
        class="ts-bouton"
        aria-controls="filtres-du-dossier"
        [attr.aria-expanded]="filtresOuverts()"
        (click)="filtresOuverts.set(!filtresOuverts())"
      >
        {{ t('ecran.dossier-chronologique.filtres', { actifs: actifs() > 0 ? (' ' + t('ecran.dossier-chronologique.actifs', { actifs: actifs() })) : '' }) }}
      </button>
    </div>

    @if (filtresOuverts()) {
      <form
        class="ts-carte volet"
        id="filtres-du-dossier"
        role="search"
        [attr.aria-label]="t(estLaChronologie() ? 'ecran.dossier-chronologique.filtres-de-la-chronologie' : 'ecran.dossier-chronologique.filtres-de-l-historique')"
        (ngSubmit)="appliquer()"
      >
        <div class="ts-carte__corps filtres">
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.dossier-chronologique.texte-cherche') }}</span>
            <input class="ts-champ__controle" type="search" name="texte" maxlength="200" [(ngModel)]="saisie.texte" />
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.dossier-chronologique.du-jour-compris') }}</span>
            <input
              class="ts-champ__controle"
              type="date"
              name="du"
              [(ngModel)]="saisie.du"
              [attr.aria-invalid]="erreurDePeriode() ? true : null"
              [attr.aria-describedby]="erreurDePeriode() ? 'erreur-periode' : null"
            />
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.dossier-chronologique.au-jour-compris') }}</span>
            <input
              class="ts-champ__controle"
              type="date"
              name="au"
              [(ngModel)]="saisie.au"
              [attr.aria-invalid]="erreurDePeriode() ? true : null"
              [attr.aria-describedby]="erreurDePeriode() ? 'erreur-periode' : null"
            />
          </label>
          @if (estLaChronologie()) {
            <label class="ts-champ">
              <span class="ts-champ__intitule">{{ t('ecran.dossier-chronologique.service') }}</span>
              <select class="ts-champ__controle" name="service" [(ngModel)]="saisie.service">
                <option value="">{{ t('ecran.dossier-chronologique.tous-les-services') }}</option>
                @for (service of services(); track service.identifiant) {
                  <option [value]="service.identifiant">{{ service.libelle }}</option>
                }
              </select>
            </label>
            <label class="ts-champ">
              <span class="ts-champ__intitule">{{ t('ecran.dossier-chronologique.acte-realise') }}</span>
              <select class="ts-champ__controle" name="acte" [(ngModel)]="saisie.acte">
                <option value="">{{ t('ecran.dossier-chronologique.tous-les-actes') }}</option>
                @for (acte of actes(); track acte.identifiant) {
                  <option [value]="acte.identifiant">{{ acte.libelle }}</option>
                }
              </select>
            </label>
          }
          <div class="actions">
            <button
              type="button"
              class="ts-bouton"
              aria-controls="filtres-supplementaires"
              [attr.aria-expanded]="plusDeFiltres()"
              (click)="plusDeFiltres.set(!plusDeFiltres())"
            >
              {{ t(plusDeFiltres() ? 'ecran.dossier-chronologique.moins-de-filtres' : 'ecran.dossier-chronologique.plus-de-filtres') }}
            </button>
          </div>
          @if (plusDeFiltres()) {
            <div class="supplementaires" id="filtres-supplementaires">
              @if (rubriques().length > 0) {
                <fieldset>
                  <legend>{{ t('ecran.dossier-chronologique.rubriques-toutes-si-aucune-n-est-cochee') }}</legend>
                  <div class="cases">
                    @for (rubrique of rubriques(); track rubrique.code) {
                      <label>
                        <input
                          type="checkbox"
                          [name]="'rubrique-' + rubrique.code"
                          [checked]="saisie.rubriques.includes(rubrique.code)"
                          (change)="basculer(rubrique.code)"
                        />
                        {{ rubrique.libelle }}
                      </label>
                    }
                  </div>
                </fieldset>
              }
              <label class="ts-champ">
                <span class="ts-champ__intitule">{{ t('ecran.dossier-chronologique.auteur-identifiant-du-compte') }}</span>
                <input class="ts-champ__controle" type="text" name="auteur" autocomplete="off" [(ngModel)]="saisie.auteur" />
              </label>
              @if (estLaChronologie()) {
                <label class="ts-champ">
                  <span class="ts-champ__intitule">{{ t('ecran.dossier-chronologique.equipe') }}</span>
                  <select class="ts-champ__controle" name="equipe" [(ngModel)]="saisie.equipe">
                    <option value="">{{ t('ecran.dossier-chronologique.toutes-les-equipes') }}</option>
                    @for (equipe of equipes(); track equipe.identifiant) {
                      <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                    }
                  </select>
                </label>
              }
            </div>
          }
          @if (erreurDePeriode()) {
            <p class="erreur actions" id="erreur-periode">
              {{ t('ecran.dossier-chronologique.la-date-du-doit-preceder-ou-egaler-la-date') }}
            </p>
          }
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.dossier-chronologique.appliquer-les-filtres') }}</button>
            <button type="button" class="ts-bouton" (click)="effacer()">{{ t('ecran.dossier-chronologique.effacer-les-filtres') }}</button>
          </div>
        </div>
      </form>
    }

    @if (refus(); as raison) {
      <div class="ts-carte ts-etat-vide" role="status">
        <strong>{{ t('ecran.dossier-chronologique.indisponible', { titre: titre() }) }}</strong>
        <span>{{ raison }}</span>
      </div>
    } @else if (estLaChronologie()) {
      @if (elements(); as liste) {
        <ol class="liste" [attr.aria-label]="t('ecran.dossier-chronologique.elements-de-la-chronologie')">
          @for (element of liste; track element.rubrique + element.identifiant) {
            <li class="ts-carte">
              <article class="ts-carte__corps" [attr.aria-labelledby]="'titre-' + cle(element)">
                <div class="element__entete">
                  <div>
                    <h3 [id]="'titre-' + cle(element)">{{ element.titre }}</h3>
                    <p class="meta">
                      <time [attr.datetime]="element.effetA">{{ element.effetA | date: 'd MMMM y, HH:mm' }}</time>
                      · {{ element.rubriqueLibelle }}
                      @if (element.auteur) {
                        {{ t('ecran.dossier-chronologique.par', { auteur: element.auteur }) }}
                      }
                    </p>
                  </div>
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-expanded]="estDeplie(element)"
                    [attr.aria-controls]="'details-' + cle(element)"
                    [attr.aria-label]="t('ecran.dossier-chronologique.details', { element: element.titre })"
                    (click)="deplier(element)"
                  >
                    {{ t('ecran.dossier-chronologique.details-2') }}
                  </button>
                </div>
                @if (element.signalements.length > 0) {
                  <ul class="signalements" [attr.aria-label]="t('ecran.dossier-chronologique.signalements')">
                    @for (signalement of element.signalements; track signalement) {
                      <li class="ts-etiquette">{{ signalement }}</li>
                    }
                  </ul>
                }
                @if (estDeplie(element)) {
                  <div class="details" [id]="'details-' + cle(element)">
                    @if (element.detail) {
                      <p class="texte">{{ element.detail }}</p>
                    }
                    <dl>
                      <dt>{{ t('ecran.dossier-chronologique.consigne') }}</dt>
                      <dd>{{ element.consigneA | date: 'd MMMM y, HH:mm' }}</dd>
                      @if (element.equipe) {
                        <dt>{{ t('ecran.dossier-chronologique.equipe') }}</dt>
                        <dd>{{ libelleDeLEquipe(element.equipe) }}</dd>
                      }
                      @if (element.service) {
                        <dt>{{ t('ecran.dossier-chronologique.service') }}</dt>
                        <dd>{{ element.service.libelle }}</dd>
                      }
                      @if (element.actes && element.actes.length > 0) {
                        <dt>{{ t('ecran.dossier-chronologique.actes-realises') }}</dt>
                        <dd>{{ libellesDes(element.actes) }}</dd>
                      }
                      @if (element.lieA) {
                        <dt>{{ t('ecran.dossier-chronologique.renvoie') }}</dt>
                        <dd>{{ titreDe(element.rubrique, element.lieA) }}</dd>
                      }
                    </dl>
                    @if (element.complements.length > 0) {
                      <ul class="complements" [attr.aria-label]="t('ecran.dossier-chronologique.complements')">
                        @for (complement of element.complements; track $index) {
                          <li>
                            <strong>{{ complement.nature }}</strong>
                            — {{ complement.consigneA | date: 'd MMMM y, HH:mm' }}
                            @if (complement.auteur) {
                              {{ t('ecran.dossier-chronologique.par-2', { auteur: complement.auteur }) }}
                            }
                            <p class="texte">{{ complement.texte }}</p>
                          </li>
                        }
                      </ul>
                    }
                  </div>
                }
              </article>
            </li>
          } @empty {
            <li class="ts-carte ts-etat-vide vide">
              @if (actifs() > 0) {
                <span>{{ t('ecran.dossier-chronologique.aucun-element-ne-repond-aux-filtres') }}</span>
                <button type="button" class="ts-bouton" (click)="effacer()">{{ t('ecran.dossier-chronologique.effacer-les-filtres') }}</button>
              } @else {
                <span>{{ t('ecran.dossier-chronologique.aucun-element-au-dossier') }}</span>
              }
            </li>
          }
        </ol>
      } @else {
        <div class="ts-squelette" aria-hidden="true"></div>
      }
    } @else {
      @if (modifications(); as liste) {
        <ol class="liste" [attr.aria-label]="t('ecran.dossier-chronologique.modifications-du-dossier')">
          @for (ligne of liste; track ligne.rubrique + ligne.identifiant) {
            <li class="ts-carte">
              <article class="ts-carte__corps" [attr.aria-labelledby]="'modification-' + $index">
                <h3 class="element__titre" [id]="'modification-' + $index">{{ ligne.objet }}</h3>
                <p class="meta">
                  <time [attr.datetime]="ligne.consigneeA">{{ ligne.consigneeA | date: 'd MMMM y, HH:mm' }}</time>
                  {{ t('ecran.dossier-chronologique.par-3', { rubriqueLibelle: ligne.rubriqueLibelle, auteur: ligne.auteur }) }}
                </p>
                @if (ligne.changements.length > 0) {
                  <ul class="changements">
                    @for (changement of ligne.changements; track $index) {
                      <li>{{ changement }}</li>
                    }
                  </ul>
                }
              </article>
            </li>
          } @empty {
            <li class="ts-carte ts-etat-vide vide">
              @if (actifs() > 0) {
                <span>{{ t('ecran.dossier-chronologique.aucune-modification-ne-repond-aux-filtres') }}</span>
                <button type="button" class="ts-bouton" (click)="effacer()">{{ t('ecran.dossier-chronologique.effacer-les-filtres') }}</button>
              } @else {
                <span>{{ t('ecran.dossier-chronologique.aucune-modification-du-dossier') }}</span>
              }
            </li>
          }
        </ol>
      } @else {
        <div class="ts-squelette" aria-hidden="true"></div>
      }
    }

    @if (resteAEcharger()) {
      <div class="suite">
        <button type="button" class="ts-bouton" (click)="suivante()">{{ t('ecran.dossier-chronologique.afficher-plus') }}</button>
      </div>
    }
  `,
})
export class DossierChronologique {
  protected readonly t = libellesDeLEcran(LIBELLES_DOSSIER_CHRONOLOGIQUE);
  private readonly service = inject(ServiceChronologieDuDossier);

  /** Identifiant de l'usager, tiré de l'adresse. */
  readonly identifiant = input.required<string>();
  /** La lecture demandée, tirée des données de la route. */
  readonly vue = input<VueDuDossier>('chronologie');

  protected readonly estLaChronologie = computed(() => this.vue() === 'chronologie');
  protected readonly titre = computed(() =>
    this.t(this.estLaChronologie() ? 'ecran.dossier-chronologique.chronologie-du-dossier' : 'ecran.dossier-chronologique.historique-du-dossier'),
  );

  protected readonly elements = signal<readonly ElementDeChronologie[] | null>(null);
  protected readonly modifications = signal<readonly ModificationDuDossier[] | null>(null);
  protected readonly rubriques = signal<readonly RubriqueDuDossier[]>([]);
  protected readonly equipes = signal<readonly EquipeDuFiltre[]>([]);
  protected readonly services = signal<readonly ValeurCitee[]>([]);
  protected readonly actes = signal<readonly ValeurCitee[]>([]);
  protected readonly derniere = signal<Page<unknown> | null>(null);
  protected readonly refus = signal<string | null>(null);
  /** Ouverts d'emblée sur un écran large; repliés sous 1024 px, où ils pousseraient la liste hors de vue. */
  protected readonly filtresOuverts = signal(ecranLarge());
  /** Les filtres d'appoint — rubriques, auteur, équipe — sous « Plus de filtres ». */
  protected readonly plusDeFiltres = signal(false);
  protected readonly erreurDePeriode = signal(false);
  protected readonly deplies = signal<ReadonlySet<string>>(new Set());
  protected readonly appliques = signal<FiltresDuDossier>(filtresVides());
  protected readonly actifs = computed(() => nombreDeFiltres(this.appliques()));
  protected readonly resteAEcharger = computed(() => {
    const page = this.derniere();
    return page !== null && aUnePageSuivante(page);
  });
  protected readonly annonce = computed(() => {
    const page = this.derniere();
    if (page === null) {
      return '';
    }
    const affiches = (this.estLaChronologie() ? this.elements() : this.modifications())?.length ?? 0;
    return this.t(
      this.estLaChronologie()
        ? 'ecran.dossier-chronologique.elements-affiches'
        : 'ecran.dossier-chronologique.modifications-affichees',
      { affiches, total: page.total },
    );
  });

  /** Les filtres en cours de saisie; ils ne s'appliquent qu'à « Appliquer les filtres ». */
  protected saisie: FiltresDuDossier = filtresVides();

  constructor() {
    effect(() => {
      const usager = this.identifiant();
      const vue = this.vue();
      // Seuls l'usager et la vue relancent la lecture : charger() lit les filtres appliqués, qui ne
      // doivent pas devenir une dépendance de l'effet (appliquer un filtre les remettrait à zéro).
      untracked(() => {
        this.saisie = filtresVides();
        this.appliques.set(filtresVides());
        void this.charger(usager, vue, 0);
      });
    });
    void this.service.equipes().then((equipes) => this.equipes.set(equipes));
  }

  protected cle(element: ElementDeChronologie): string {
    return `${element.rubrique}-${element.identifiant}`.replace(/[^A-Za-z0-9_-]/g, '-');
  }

  protected estDeplie(element: ElementDeChronologie): boolean {
    return this.deplies().has(this.cle(element));
  }

  protected deplier(element: ElementDeChronologie): void {
    const cle = this.cle(element);
    const deplies = new Set(this.deplies());
    if (deplies.has(cle)) {
      deplies.delete(cle);
    } else {
      deplies.add(cle);
    }
    this.deplies.set(deplies);
  }

  protected basculer(rubrique: string): void {
    const rubriques = this.saisie.rubriques;
    this.saisie.rubriques = rubriques.includes(rubrique)
      ? rubriques.filter((code) => code !== rubrique)
      : [...rubriques, rubrique];
  }

  protected libellesDes(valeurs: readonly ValeurCitee[]): string {
    return valeurs.map((valeur) => valeur.libelle).join(', ');
  }

  protected libelleDeLEquipe(identifiant: string): string {
    return this.equipes().find((equipe) => equipe.identifiant === identifiant)?.libelle ?? this.t('ecran.dossier-chronologique.equipe-du-dossier');
  }

  /** L'élément lié, par son titre s'il est chargé; sinon, sa rubrique suffit à le dire. */
  protected titreDe(rubrique: string, identifiant: string): string {
    const lie = (this.elements() ?? []).find(
      (element) => element.rubrique === rubrique && element.identifiant === identifiant,
    );
    return lie ? this.t('ecran.dossier-chronologique.element-du', { titre: lie.titre, le: new Date(lie.effetA).toLocaleDateString(regionDuDocument()) }) : this.t('ecran.dossier-chronologique.un-element-plus-ancien-du-dossier');
  }

  protected appliquer(): void {
    if (this.saisie.du !== '' && this.saisie.au !== '' && this.saisie.du > this.saisie.au) {
      this.erreurDePeriode.set(true);
      return;
    }
    this.erreurDePeriode.set(false);
    this.appliques.set({ ...this.saisie, rubriques: [...this.saisie.rubriques] });
    void this.charger(this.identifiant(), this.vue(), 0);
  }

  protected effacer(): void {
    this.saisie = filtresVides();
    this.erreurDePeriode.set(false);
    this.appliques.set(filtresVides());
    void this.charger(this.identifiant(), this.vue(), 0);
  }

  protected suivante(): void {
    const page = this.derniere();
    if (page !== null) {
      void this.charger(this.identifiant(), this.vue(), page.numeroPage + 1);
    }
  }

  private async charger(usager: string, vue: VueDuDossier, page: number): Promise<void> {
    try {
      if (vue === 'chronologie') {
        const resultat = await this.service.chronologie(usager, this.appliques(), page);
        this.elements.set(accumuler(page === 0 ? [] : (this.elements() ?? []), resultat.page));
        this.rubriques.set(resultat.rubriques);
        this.services.set(resultat.services ?? []);
        this.actes.set(resultat.actes ?? []);
        this.derniere.set(resultat.page);
      } else {
        const resultat = await this.service.historique(usager, this.appliques(), page);
        this.modifications.set(accumuler(page === 0 ? [] : (this.modifications() ?? []), resultat.page));
        this.rubriques.set(resultat.rubriques);
        this.derniere.set(resultat.page);
      }
      this.refus.set(null);
    } catch {
      this.refus.set(this.t('ecran.dossier-chronologique.le-dossier-de-cet-usager-ne-peut-pas-etre-lu'));
    }
  }
}
