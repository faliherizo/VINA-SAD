import { DatePipe } from '@angular/common';
import { ChangeDetectionStrategy, Component, computed, effect, inject, input, signal, untracked } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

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

/** Les deux lectures du dossier : ce qui est arrivé (3.6), et qui a modifié quoi (3.4). */
export type VueDuDossier = 'chronologie' | 'historique';

/**
 * Chronologie unifiée et historique du dossier d'un usager (critères 3.4 et 3.6 du Devis, ADR-0042).
 *
 * <p>Une seule page, deux lectures : la chronologie range ce qui est arrivé par date d'effet, l'historique
 * range les écritures par date de consignation. Chaque rubrique est lue par le serveur sous ses propres
 * droits; l'écran ne cache ni n'invente rien.
 *
 * <p>Les filtres se replient derrière un bouton qui dit combien sont actifs; les détails d'un élément se
 * déplient sur place, sans quitter la liste. Les signalements (note tardive, correction, annulation) sont
 * écrits en toutes lettres : ils ne dépendent pas de la couleur.
 */
@Component({
  selector: 'ts-dossier-chronologique',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DatePipe, FormsModule, RouterLink],
  styles: `
    .fil {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
      margin-bottom: var(--ts-espace-4);
      font-size: var(--ts-taille-s);
    }

    .fil a,
    .liens a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
    }

    .liens {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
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

    .element__entete h2 {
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
    <nav class="fil" aria-label="Fil d'Ariane">
      <a routerLink="/registre-usagers">Usagers</a>
      <span aria-hidden="true">›</span>
      <a [routerLink]="['/usagers', identifiant(), 'fiche']">Fiche de l'usager</a>
      <span aria-hidden="true">›</span>
      <span>{{ titre() }}</span>
    </nav>

    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ titre() }}</h1>
        <p class="ts-entete-page__precision">
          @if (estLaChronologie()) {
            Ce qui est arrivé, toutes rubriques confondues, la date d'effet la plus récente d'abord.
          } @else {
            Qui a modifié quoi et quand, toutes rubriques confondues, la modification la plus récente d'abord.
          }
        </p>
      </div>
      <div class="liens">
        @if (estLaChronologie()) {
          <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'historique']">Historique du dossier</a>
        } @else {
          <a class="ts-bouton" [routerLink]="['/usagers', identifiant(), 'chronologie']">Chronologie du dossier</a>
        }
      </div>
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
        Filtres{{ actifs() > 0 ? ' (' + actifs() + ' actifs)' : '' }}
      </button>
    </div>

    @if (filtresOuverts()) {
      <section class="ts-carte" id="filtres-du-dossier" aria-labelledby="titre-filtres">
        <div class="ts-carte__entete">
          <h2 id="titre-filtres">Filtres</h2>
        </div>
        <form class="ts-carte__corps filtres" (ngSubmit)="appliquer()">
          @if (rubriques().length > 0) {
            <fieldset>
              <legend>Rubriques (toutes si aucune n'est cochée)</legend>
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
            <span class="ts-champ__intitule">Du (jour compris)</span>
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
            <span class="ts-champ__intitule">Au (jour compris)</span>
            <input
              class="ts-champ__controle"
              type="date"
              name="au"
              [(ngModel)]="saisie.au"
              [attr.aria-invalid]="erreurDePeriode() ? true : null"
              [attr.aria-describedby]="erreurDePeriode() ? 'erreur-periode' : null"
            />
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">Auteur (identifiant du compte)</span>
            <input class="ts-champ__controle" type="text" name="auteur" autocomplete="off" [(ngModel)]="saisie.auteur" />
          </label>
          @if (estLaChronologie()) {
            <label class="ts-champ">
              <span class="ts-champ__intitule">Équipe</span>
              <select class="ts-champ__controle" name="equipe" [(ngModel)]="saisie.equipe">
                <option value="">Toutes les équipes</option>
                @for (equipe of equipes(); track equipe.identifiant) {
                  <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                }
              </select>
            </label>
            <label class="ts-champ">
              <span class="ts-champ__intitule">Service</span>
              <select class="ts-champ__controle" name="service" [(ngModel)]="saisie.service">
                <option value="">Tous les services</option>
                @for (service of services(); track service.identifiant) {
                  <option [value]="service.identifiant">{{ service.libelle }}</option>
                }
              </select>
            </label>
            <label class="ts-champ">
              <span class="ts-champ__intitule">Acte réalisé</span>
              <select class="ts-champ__controle" name="acte" [(ngModel)]="saisie.acte">
                <option value="">Tous les actes</option>
                @for (acte of actes(); track acte.identifiant) {
                  <option [value]="acte.identifiant">{{ acte.libelle }}</option>
                }
              </select>
            </label>
          }
          <label class="ts-champ">
            <span class="ts-champ__intitule">Texte cherché</span>
            <input class="ts-champ__controle" type="search" name="texte" maxlength="200" [(ngModel)]="saisie.texte" />
          </label>
          @if (erreurDePeriode()) {
            <p class="erreur actions" id="erreur-periode">
              La date « Du » doit précéder ou égaler la date « Au » : corrigez l'une des deux.
            </p>
          }
          <div class="actions">
            <button type="submit" class="ts-bouton ts-bouton--principal">Appliquer les filtres</button>
            <button type="button" class="ts-bouton" (click)="effacer()">Effacer les filtres</button>
          </div>
        </form>
      </section>
    }

    @if (refus(); as raison) {
      <div class="ts-carte ts-etat-vide" role="status">
        <strong>{{ titre() }} indisponible</strong>
        <span>{{ raison }}</span>
      </div>
    } @else if (estLaChronologie()) {
      @if (elements(); as liste) {
        <ol class="liste" aria-label="Éléments de la chronologie">
          @for (element of liste; track element.rubrique + element.identifiant) {
            <li class="ts-carte">
              <article class="ts-carte__corps" [attr.aria-labelledby]="'titre-' + cle(element)">
                <div class="element__entete">
                  <div>
                    <h2 [id]="'titre-' + cle(element)">{{ element.titre }}</h2>
                    <p class="meta">
                      <time [attr.datetime]="element.effetA">{{ element.effetA | date: 'd MMMM y, HH:mm' }}</time>
                      · {{ element.rubriqueLibelle }}
                      @if (element.auteur) {
                        · par {{ element.auteur }}
                      }
                    </p>
                  </div>
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-expanded]="estDeplie(element)"
                    [attr.aria-controls]="'details-' + cle(element)"
                    [attr.aria-label]="'Détails — ' + element.titre"
                    (click)="deplier(element)"
                  >
                    Détails
                  </button>
                </div>
                @if (element.signalements.length > 0) {
                  <ul class="signalements" aria-label="Signalements">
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
                      <dt>Consigné le</dt>
                      <dd>{{ element.consigneA | date: 'd MMMM y, HH:mm' }}</dd>
                      @if (element.equipe) {
                        <dt>Équipe</dt>
                        <dd>{{ libelleDeLEquipe(element.equipe) }}</dd>
                      }
                      @if (element.service) {
                        <dt>Service</dt>
                        <dd>{{ element.service.libelle }}</dd>
                      }
                      @if (element.actes && element.actes.length > 0) {
                        <dt>Actes réalisés</dt>
                        <dd>{{ libellesDes(element.actes) }}</dd>
                      }
                      @if (element.lieA) {
                        <dt>Renvoie à</dt>
                        <dd>{{ titreDe(element.rubrique, element.lieA) }}</dd>
                      }
                    </dl>
                    @if (element.complements.length > 0) {
                      <ul class="complements" aria-label="Compléments">
                        @for (complement of element.complements; track $index) {
                          <li>
                            <strong>{{ complement.nature }}</strong>
                            — {{ complement.consigneA | date: 'd MMMM y, HH:mm' }}
                            @if (complement.auteur) {
                              , par {{ complement.auteur }}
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
            <li class="ts-carte ts-etat-vide">Aucun élément au dossier ne correspond à ces filtres.</li>
          }
        </ol>
      } @else {
        <div class="ts-squelette" aria-hidden="true"></div>
      }
    } @else {
      @if (modifications(); as liste) {
        <ol class="liste" aria-label="Modifications du dossier">
          @for (ligne of liste; track ligne.rubrique + ligne.identifiant) {
            <li class="ts-carte">
              <article class="ts-carte__corps" [attr.aria-labelledby]="'modification-' + $index">
                <h2 class="element__titre" [id]="'modification-' + $index">{{ ligne.objet }}</h2>
                <p class="meta">
                  <time [attr.datetime]="ligne.consigneeA">{{ ligne.consigneeA | date: 'd MMMM y, HH:mm' }}</time>
                  · {{ ligne.rubriqueLibelle }} · par {{ ligne.auteur }}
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
            <li class="ts-carte ts-etat-vide">Aucune modification du dossier ne correspond à ces filtres.</li>
          }
        </ol>
      } @else {
        <div class="ts-squelette" aria-hidden="true"></div>
      }
    }

    @if (resteAEcharger()) {
      <div class="suite">
        <button type="button" class="ts-bouton" (click)="suivante()">Afficher plus</button>
      </div>
    }
  `,
})
export class DossierChronologique {
  private readonly service = inject(ServiceChronologieDuDossier);

  /** Identifiant de l'usager, tiré de l'adresse. */
  readonly identifiant = input.required<string>();
  /** La lecture demandée, tirée des données de la route. */
  readonly vue = input<VueDuDossier>('chronologie');

  protected readonly estLaChronologie = computed(() => this.vue() === 'chronologie');
  protected readonly titre = computed(() =>
    this.estLaChronologie() ? 'Chronologie du dossier' : 'Historique du dossier',
  );

  protected readonly elements = signal<readonly ElementDeChronologie[] | null>(null);
  protected readonly modifications = signal<readonly ModificationDuDossier[] | null>(null);
  protected readonly rubriques = signal<readonly RubriqueDuDossier[]>([]);
  protected readonly equipes = signal<readonly EquipeDuFiltre[]>([]);
  protected readonly services = signal<readonly ValeurCitee[]>([]);
  protected readonly actes = signal<readonly ValeurCitee[]>([]);
  protected readonly derniere = signal<Page<unknown> | null>(null);
  protected readonly refus = signal<string | null>(null);
  protected readonly filtresOuverts = signal(false);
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
    const nom = this.estLaChronologie() ? 'élément' : 'modification';
    return `${page.total} ${nom}${page.total > 1 ? 's' : ''}`;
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
    return this.equipes().find((equipe) => equipe.identifiant === identifiant)?.libelle ?? 'Équipe du dossier';
  }

  /** L'élément lié, par son titre s'il est chargé; sinon, sa rubrique suffit à le dire. */
  protected titreDe(rubrique: string, identifiant: string): string {
    const lie = (this.elements() ?? []).find(
      (element) => element.rubrique === rubrique && element.identifiant === identifiant,
    );
    return lie ? `${lie.titre} du ${new Date(lie.effetA).toLocaleDateString('fr-CA')}` : 'Un élément plus ancien du dossier';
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
      this.refus.set('Le dossier de cet usager ne peut pas être lu avec votre habilitation, ou il n’existe pas.');
    }
  }
}
