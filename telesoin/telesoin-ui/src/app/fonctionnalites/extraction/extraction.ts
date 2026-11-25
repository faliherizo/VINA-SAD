import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';

import { Horloge } from '../../noyau/horloge';
import { FORMATS, FormatExtraction, ServiceExtraction } from './service-extraction';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_EXTRACTION } from './libelles-extraction';
import { LIBELLES_SERVICE_EXTRACTION } from './libelles-service-extraction';

/**
 * Extraction des données d'évaluation — section 16 de l'avis (lot B).
 *
 * <p>Le dictionnaire est affiché à côté de l'export, et non dans un document séparé : il est engendré
 * depuis le même catalogue que les colonnes extraites, donc les deux ne peuvent pas diverger. C'est
 * ce que la question 14 de l'avis demande — « la documentation des données extraites ».
 *
 * <p>Les bornes de période sont obligatoires. Une extraction sans borne finit par réclamer la table
 * entière, ce que ni le serveur ni l'équipe d'évaluation ne peuvent exploiter.
 */
@Component({
  selector: 'ts-extraction',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.extraction.extraction-des-donnees-d-evaluation') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.extraction.format-ouvert-colonnes-documentees') }}
        </p>
      </div>
    </section>

    <section class="ts-carte periode" [attr.aria-label]="t('ecran.extraction.periode-d-extraction')">
      <div class="periode__champs">
        <label class="ts-champ">
          <span class="ts-champ__intitule">{{ t('ecran.extraction.debut') }}</span>
          <input
            type="date"
            class="ts-champ__controle"
            [value]="debut()"
            (change)="changerDebut($event)"
          />
        </label>
        <label class="ts-champ">
          <span class="ts-champ__intitule">{{ t('ecran.extraction.fin') }}</span>
          <input
            type="date"
            class="ts-champ__controle"
            [value]="fin()"
            (change)="changerFin($event)"
          />
        </label>
      </div>

      @if (!periodeValide()) {
        <p class="alerte" role="alert">
          {{ t('ecran.extraction.la-periode-doit-etre-renseignee-ordonnee') }}
        </p>
      }
    </section>

    @if (service.enChargement() && service.dictionnaire().length === 0) {
      <div class="ts-squelette squelette-bloc"></div>
    } @else if (service.dictionnaire().length === 0) {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.extraction.dictionnaire-indisponible') }}</strong>
        <span>{{ t('ecran.extraction.l-extraction-est-reservee-aux-profils') }}</span>
      </div>
    } @else {
      <section class="jeux" [attr.aria-label]="t('ecran.extraction.jeux-de-donnees-disponibles')">
        @for (jeu of service.dictionnaire(); track jeu.nom) {
          <article class="ts-carte jeu">
            <header class="jeu__entete">
              <div>
                <h2>{{ jeu.nom }}</h2>
                <p class="jeu__description">{{ jeu.description }}</p>
              </div>
              <!--
                Le format est choisi à côté du bouton, non imposé.

                Un seul format offert est le mauvais une fois sur deux : l'analyste veut du CSV,
                la coordonnatrice qui annexe la pièce à son rapport veut du PDF, et celle qui
                l'ouvre dans un tableur veut un classeur — sans quoi son numéro de série devient
                de la notation scientifique.
              -->
              <div class="jeu__actions">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" [for]="'format-' + jeu.nom">{{ t('ecran.extraction.format') }}</label>
                  <select
                    [id]="'format-' + jeu.nom"
                    class="ts-champ__controle"
                    [value]="format()"
                    (change)="changerFormat($event)"
                  >
                    @for (choix of formats; track choix.code) {
                      <option [value]="choix.code">{{ choix.libelle }}</option>
                    }
                  </select>
                </div>

                <button
                  type="button"
                  class="ts-bouton ts-bouton--principal"
                  [disabled]="!periodeValide() || service.jeuEnCours() !== null"
                  (click)="extraire(jeu.nom)"
                >
                  @if (service.jeuEnCours() === jeu.nom) {
                    {{ t('ecran.extraction.extraction') }}
                  } @else {
                    {{ t('ecran.extraction.extraire') }}
                  }
                </button>
              </div>
            </header>

            <details>
              <summary>
                {{ t('ecran.extraction.colonnes-documentees', { colonnes: jeu.colonnes.length }) }}
              </summary>
              <div class="tableau-defilant">
                <table>
                  <caption class="ts-lecteur-ecran">
                    {{ t('ecran.extraction.colonnes-du-jeu', { jeu: jeu.nom }) }}
                  </caption>
                  <thead>
                    <tr>
                      <th scope="col">{{ t('ecran.extraction.colonne') }}</th>
                      <th scope="col">{{ t('ecran.extraction.type') }}</th>
                      <th scope="col">{{ t('ecran.extraction.description') }}</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (colonne of jeu.colonnes; track colonne.nom) {
                      <tr>
                        <td class="ts-chiffres">{{ colonne.nom }}</td>
                        <td>{{ colonne.type }}</td>
                        <td>{{ colonne.description }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
            </details>
          </article>
        }
      </section>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      max-width: 46rem;
      color: var(--ts-texte-attenue);
    }

    .ts-carte {
      padding: var(--ts-espace-4) var(--ts-espace-5);
    }

    .periode {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .periode__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(12rem, 100%), 16rem));
      gap: var(--ts-espace-4);
    }

    .alerte {
      margin: 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-critique);
    }

    .jeux {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
    }

    .jeu {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .jeu__entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    /* Le bloc d'actions se replie plutôt que de pousser la page.

       Le sélecteur de format prend sa largeur de sa plus longue option — « CSV — se recharge dans
       n'importe quel outil » —, ce qui poussait l'en-tête à 447 px dans une fenêtre de 360. Un
       « min-width: 0 » sur les enfants d'un conteneur souple est ce qui les autorise à passer sous
       leur largeur intrinsèque ; sans lui, « max-width » ne suffit pas. */
    .jeu__actions {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
      min-width: 0;
      max-width: 100%;
    }

    .jeu__actions .ts-champ {
      min-width: 0;
      flex: 1 1 14rem;
    }

    .jeu__actions select {
      width: 100%;
      min-width: 0;
      /* L'étiquette de l'option ne doit pas dicter la largeur du contrôle fermé. */
      text-overflow: ellipsis;
    }

    .jeu h2 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .jeu__description {
      margin: var(--ts-espace-1) 0 0;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    summary {
      min-height: var(--ts-cible-min);
      display: flex;
      align-items: center;
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
      cursor: pointer;
    }

    /* Le tableau défile dans son propre cadre : la page ne défile jamais latéralement.

       « contain: paint » est indispensable, et non décoratif : avec « overflow-x: auto » seul, le
       débordement du tableau remontait jusqu'à la racine du document, qui se mettait à défiler
       horizontalement — 458 px de dérive sur un téléphone, alors que le cadre, lui, était bien
       dimensionné. Déclarer que la peinture est confinée à la boîte supprime cette propagation
       sans rien retirer au défilement intérieur. */
    .tableau-defilant {
      overflow-x: auto;
      contain: paint;
      min-width: 0;
      max-width: 100%;
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: var(--ts-taille-s);
    }

    th {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      text-align: left;
      font-size: var(--ts-taille-xs);
      font-weight: var(--ts-graisse-moyenne);
      color: var(--ts-texte-discret);
      text-transform: uppercase;
      letter-spacing: 0.04em;
      border-bottom: 1px solid var(--ts-bordure);
      white-space: nowrap;
    }

    td {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border-bottom: 1px solid var(--ts-bordure);
      vertical-align: top;
    }

    tbody tr:last-child td {
      border-bottom: none;
    }

    .squelette-bloc {
      height: 12rem;
    }

    @media (max-width: 48rem) {
      .jeu__entete > div,
      .jeu__actions,
      .jeu__actions .ts-bouton {
        width: 100%;
      }
    }
  `,
})
export class Extraction implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_EXTRACTION, ...LIBELLES_SERVICE_EXTRACTION });
  protected readonly service = inject(ServiceExtraction);

  /** Quinze mois : la durée d'évaluation annoncée à la section 12, plus une marge de clôture. */
  private static readonly JOURS_MAXIMUM = 460;

  protected readonly formats = FORMATS(this.t);

  /** Le CSV par défaut : c'est le format qui se recharge partout, donc le moins risqué. */
  private readonly formatChoisi = signal<FormatExtraction>('csv');
  protected readonly format = this.formatChoisi.asReadonly();

  private readonly horloge = inject(Horloge);

  /** Au jour civil local : en UTC, la période par défaut finissait demain dès 19 h au Québec. */
  private readonly dateDebut = signal(this.horloge.aujourdHui(-90));
  private readonly dateFin = signal(this.horloge.aujourdHui());

  protected readonly debut = this.dateDebut.asReadonly();
  protected readonly fin = this.dateFin.asReadonly();

  protected readonly periodeValide = computed(() => {
    const debut = Date.parse(this.dateDebut());
    const fin = Date.parse(this.dateFin());
    if (Number.isNaN(debut) || Number.isNaN(fin) || debut >= fin) {
      return false;
    }
    const jours = (fin - debut) / (1000 * 60 * 60 * 24);
    return jours <= Extraction.JOURS_MAXIMUM;
  });

  ngOnInit(): void {
    void this.service.rafraichir();
  }

  protected changerFormat(evenement: Event): void {
    this.formatChoisi.set((evenement.target as HTMLSelectElement).value as FormatExtraction);
  }

  protected changerDebut(evenement: Event): void {
    this.dateDebut.set((evenement.target as HTMLInputElement).value);
  }

  protected changerFin(evenement: Event): void {
    this.dateFin.set((evenement.target as HTMLInputElement).value);
  }

  protected async extraire(nomDuJeu: string): Promise<void> {
    if (!this.periodeValide()) {
      return;
    }
    await this.service.extraire(nomDuJeu, this.dateDebut(), this.dateFin(), this.formatChoisi());
  }
}
