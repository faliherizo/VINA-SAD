import { ChangeDetectionStrategy, Component, OnInit, computed, inject, signal } from '@angular/core';
import { HttpErrorResponse } from '@angular/common/http';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';
import {
  CatalogueAnalytique,
  ColonneDuCatalogue,
  FiltreSaisi,
  LIBELLES_DES_COMPARAISONS,
  Partage,
  ServiceConstructeurDeRapports,
} from '../rapports/service-constructeur-de-rapports';
import { FiltresDeLaVue } from '../rapports/filtres-de-la-vue';
import { LIBELLES_SERVICE_CONSTRUCTEUR_DE_RAPPORTS } from '../rapports/libelles-service-constructeur-de-rapports';
import { GraphiqueAnalytique } from './graphique-analytique';
import { LIBELLES_SERVICE_TABLEAUX_DE_BORD } from './libelles-service-tableaux-de-bord';
import { LIBELLES_TABLEAUX_DE_BORD } from './libelles-tableaux-de-bord';
import {
  AGREGATS,
  Agregat,
  DetailDUnPoint,
  GRANULARITES,
  Granularite,
  Graphique,
  LIBELLES_DES_AGREGATS,
  LIBELLES_DES_GRANULARITES,
  LIBELLES_DES_TYPES,
  Point,
  SaisieDeGraphique,
  ServiceTableauxDeBord,
  TYPES,
  TableauEnregistre,
  Tuile,
  TypeDeGraphique,
  estDatee,
  graphiqueComplet,
} from './service-tableaux-de-bord';

/** US-618 : le détail ouvert d'un point de tuile — son titre, le groupe, et les lignes lues ou le refus reçu. */
interface DetailOuvert {
  readonly titre: string;
  readonly groupe: string;
  readonly lu: DetailDUnPoint | null;
  readonly erreur: string | null;
}

/** Une tuile à l'écran : sa définition, et l'état de sa dernière lecture. */
interface TuileAffichee {
  readonly tuile: Tuile;
  readonly donnees: Graphique | null;
  readonly erreur: string | null;
}

/**
 * Tableaux de bord graphiques (critère 11.3 du Devis, ADR-0139) : l'établissement compose lui-même ses tuiles — vue
 * analytique, mesure, regroupement, type de graphique —, les réunit en un tableau, l'enregistre, le partage selon ses
 * droits et le rafraîchit. Mêmes vues pseudonymisées, mêmes droits et même journal que le constructeur de rapports.
 */
@Component({
  selector: 'ts-tableaux-de-bord',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FiltresDeLaVue, GraphiqueAnalytique, Pagination],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.tableaux-de-bord.tableaux-de-bord-analytiques') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.tableaux-de-bord.composez-vos-tableaux') }}</p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (catalogue(); as contenu) {
      <section class="ts-carte" aria-labelledby="titre-composer">
        <div class="ts-carte__entete"><h2 id="titre-composer">{{ t('ecran.tableaux-de-bord.composer-une-tuile') }}</h2></div>
        <div class="ts-carte__corps pile">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="tdb-vue">{{ t('ecran.tableaux-de-bord.vue-analytique') }}</label>
            <select id="tdb-vue" class="ts-champ__controle" [value]="vue()" (change)="choisirLaVue($any($event.target).value)">
              <option value="">{{ t('ecran.tableaux-de-bord.choisir-une-vue') }}</option>
              @for (proposee of contenu.vues; track proposee.nom) {
                <option [value]="proposee.nom" [selected]="proposee.nom === vue()">{{ proposee.nom }}</option>
              }
            </select>
            @if (vueChoisie(); as choisie) {
              <p class="ts-champ__aide">{{ choisie.description }}</p>
            }
          </div>

          @if (vueChoisie(); as choisie) {
            <fieldset class="groupe">
              <legend>{{ t('ecran.tableaux-de-bord.type-de-graphique') }}</legend>
              <div class="choix">
                @for (propose of types; track propose) {
                  <label class="case">
                    <input type="radio" name="tdb-type" [value]="propose" [checked]="type() === propose"
                           (change)="choisirLeType(propose)" />
                    <span>{{ libellesDesTypes[propose] }}</span>
                  </label>
                }
              </div>
            </fieldset>

            <div class="rangee">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="tdb-agregat">{{ t('ecran.tableaux-de-bord.mesure') }}</label>
                <select id="tdb-agregat" class="ts-champ__controle" [value]="agregat()"
                        (change)="choisirLAgregat($any($event.target).value)">
                  @for (propose of agregatsPermis(); track propose) {
                    <option [value]="propose" [selected]="propose === agregat()">{{ libellesDesAgregats[propose] }}</option>
                  }
                </select>
                @if (type() === 'ANNEAU') {
                  <p class="ts-champ__aide">{{ t('ecran.tableaux-de-bord.anneau-cumul') }}</p>
                }
                @if (numeriques().length === 0) {
                  <p class="ts-champ__aide">{{ t('ecran.tableaux-de-bord.aucune-colonne-numerique') }}</p>
                }
              </div>
              @if (agregat() !== 'COMPTE') {
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="tdb-colonne-mesuree">{{ t('ecran.tableaux-de-bord.colonne-mesuree') }}</label>
                  <select id="tdb-colonne-mesuree" class="ts-champ__controle" [value]="colonneMesuree()"
                          (change)="colonneMesuree.set($any($event.target).value)">
                    <option value="">{{ t('ecran.tableaux-de-bord.choisir-une-colonne') }}</option>
                    @for (colonne of numeriques(); track colonne.nom) {
                      <option [value]="colonne.nom" [selected]="colonne.nom === colonneMesuree()">{{ colonne.nom }}</option>
                    }
                  </select>
                </div>
              }
            </div>

            @if (type() !== 'INDICATEUR') {
              <div class="rangee">
                <div class="ts-champ">
                  <label class="ts-champ__intitule" for="tdb-regroupement">{{ t('ecran.tableaux-de-bord.regrouper-par') }}</label>
                  <select id="tdb-regroupement" class="ts-champ__controle" [value]="colonneRegroupee()"
                          (change)="choisirLeRegroupement($any($event.target).value)">
                    <option value="">{{ t('ecran.tableaux-de-bord.choisir-une-colonne') }}</option>
                    @for (colonne of regroupables(); track colonne.nom) {
                      <option [value]="colonne.nom" [selected]="colonne.nom === colonneRegroupee()">{{ colonne.nom }}</option>
                    }
                  </select>
                  @if (type() === 'LIGNES') {
                    <p class="ts-champ__aide">{{ t('ecran.tableaux-de-bord.lignes-axe-ordonne') }}</p>
                  }
                </div>
                @if (regroupementDate()) {
                  <div class="ts-champ">
                    <label class="ts-champ__intitule" for="tdb-granularite">{{ t('ecran.tableaux-de-bord.decoupage') }}</label>
                    <select id="tdb-granularite" class="ts-champ__controle" [value]="granularite()"
                            (change)="granularite.set($any($event.target).value)">
                      @for (proposee of granularites; track proposee) {
                        <option [value]="proposee" [selected]="proposee === granularite()">{{ libellesDesGranularites[proposee] }}</option>
                      }
                    </select>
                  </div>
                }
              </div>
            }

            <!-- Critère 11.3 : les filtres d'une tuile, saisis comme au constructeur de rapports. -->
            <ts-filtres-de-la-vue [vue]="choisie" prefixe="tdb-filtre" [(filtres)]="filtres" />

            <div class="ts-champ">
              <label class="ts-champ__intitule" for="tdb-titre">{{ t('ecran.tableaux-de-bord.titre-de-la-tuile') }}</label>
              <input id="tdb-titre" class="ts-champ__controle" maxlength="120" [value]="titre()"
                     aria-describedby="tdb-titre-aide" (input)="titre.set($any($event.target).value)" />
              <p id="tdb-titre-aide" class="ts-champ__aide">{{ t('ecran.tableaux-de-bord.titre-de-la-tuile-aide') }}</p>
            </div>

            <div class="actions">
              <button type="button" class="ts-bouton" [disabled]="!complet()" (click)="apercevoir()">
                {{ t('ecran.tableaux-de-bord.afficher-l-apercu') }}
              </button>
              <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!complet() || !titre().trim() || tuiles().length >= 12"
                      (click)="ajouter()">{{ t('ecran.tableaux-de-bord.ajouter-au-tableau') }}</button>
            </div>
          }

          @if (apercu(); as courant) {
            <section class="tuile" aria-labelledby="titre-apercu">
              <h3 id="titre-apercu" tabindex="-1">{{ t('ecran.tableaux-de-bord.apercu') }} — {{ titreAffiche() }}</h3>
              @if (courant.donnees; as donnees) {
                <ts-graphique-analytique [donnees]="donnees" [titre]="titreAffiche()" [mesure]="libelleDeMesure(courant.tuile)"
                                         [regroupement]="courant.tuile.graphique.regroupement?.colonne ?? ''" identifiant="tdb-apercu" />
              } @else if (courant.erreur) {
                <p class="erreur" role="alert"><strong>{{ t('ecran.tableaux-de-bord.graphique-indisponible') }}</strong> — {{ courant.erreur }}</p>
              } @else {
                <p class="aide">{{ t('ecran.tableaux-de-bord.chargement') }}</p>
              }
            </section>
          }
        </div>
      </section>

      <section class="ts-carte" aria-labelledby="titre-tableau">
        <div class="ts-carte__entete entete-tableau">
          <h2 id="titre-tableau">{{ ouvert()?.nom ?? t('ecran.tableaux-de-bord.tableau-en-cours') }}</h2>
          <div class="actions">
            <button type="button" class="ts-bouton" [disabled]="tuiles().length === 0" (click)="rafraichir()">
              {{ t('ecran.tableaux-de-bord.rafraichir') }}
            </button>
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="nouveau()">
              {{ t('ecran.tableaux-de-bord.nouveau-tableau') }}
            </button>
          </div>
        </div>
        <div class="ts-carte__corps pile">
          @if (tuiles().length === 0) {
            <p class="aide">{{ t('ecran.tableaux-de-bord.aucune-tuile') }}</p>
          } @else {
            <ul class="grille">
              @for (affichee of tuiles(); track $index; let rang = $index) {
                <li class="tuile">
                  <h3 [id]="'tdb-tuile-' + rang">{{ affichee.tuile.titre }}</h3>
                  @if (affichee.tuile.graphique.filtres.length > 0) {
                    <p class="aide">{{ t('ecran.tableaux-de-bord.filtree-par', { filtres: resumeDesFiltres(affichee.tuile) }) }}</p>
                  }
                  @if (affichee.donnees; as donnees) {
                    <ts-graphique-analytique [donnees]="donnees" [titre]="affichee.tuile.titre" [mesure]="libelleDeMesure(affichee.tuile)"
                                             [regroupement]="affichee.tuile.graphique.regroupement?.colonne ?? ''" [identifiant]="'tdb-tuile-' + rang"
                                             [forable]="true" (forer)="forer(affichee.tuile, $event)" />
                  } @else if (affichee.erreur) {
                    <p class="erreur" role="alert"><strong>{{ t('ecran.tableaux-de-bord.graphique-indisponible') }}</strong> — {{ affichee.erreur }}</p>
                  } @else {
                    <p class="aide">{{ t('ecran.tableaux-de-bord.chargement') }}</p>
                  }
                  <button type="button" class="ts-bouton ts-bouton--discret" (click)="retirer(rang)">
                    {{ t('ecran.tableaux-de-bord.retirer-la-tuile', { titre: affichee.tuile.titre }) }}
                  </button>
                </li>
              }
            </ul>
          }

          <div class="rangee">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="tdb-nom">{{ t('ecran.tableaux-de-bord.nom-du-tableau') }}</label>
              <input id="tdb-nom" class="ts-champ__controle" maxlength="120" [value]="nom()" (input)="nom.set($any($event.target).value)" />
            </div>
            @if (peutPartager()) {
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="tdb-partage">{{ t('ecran.tableaux-de-bord.partage') }}</label>
                <select id="tdb-partage" class="ts-champ__controle" [value]="partage()" (change)="partage.set($any($event.target).value)">
                  <option value="PERSONNELLE" [selected]="partage() === 'PERSONNELLE'">{{ t('ecran.tableaux-de-bord.pour-moi-seulement') }}</option>
                  <option value="ETABLISSEMENT" [selected]="partage() === 'ETABLISSEMENT'">{{ t('ecran.tableaux-de-bord.pour-tout-l-etablissement') }}</option>
                </select>
              </div>
            }
          </div>
          <div class="actions">
            <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="!enregistrable()" (click)="enregistrer()">
              {{ t('ecran.tableaux-de-bord.enregistrer-comme-nouveau') }}
            </button>
            @if (ouvert(); as courant) {
              @if (courant.mien) {
                <button type="button" class="ts-bouton" [disabled]="!enregistrable()" (click)="mettreAJour(courant)">
                  {{ t('ecran.tableaux-de-bord.mettre-a-jour', { courant: courant.nom }) }}
                </button>
              }
            }
          </div>
        </div>
      </section>

      @if (detail(); as ouvert) {
        <!-- US-618 (critère 11.2) : les lignes pseudonymisées de la vue qui composent le point choisi. -->
        <section class="ts-carte" aria-labelledby="titre-detail-tuile">
          <div class="ts-carte__entete entete-tableau">
            <h2 id="titre-detail-tuile" tabindex="-1">{{ t('ecran.tableaux-de-bord.detail-du-point', { titre: ouvert.titre, groupe: ouvert.groupe }) }}</h2>
            <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermerLeDetail()">{{ t('ecran.tableaux-de-bord.fermer-le-detail') }}</button>
          </div>
          <div class="ts-carte__corps pile">
            <p class="aide">{{ t('ecran.tableaux-de-bord.detail-pseudonymise') }}</p>
            @if (ouvert.erreur) {
              <p class="erreur" role="alert"><strong>{{ t('ecran.tableaux-de-bord.detail-indisponible') }}</strong> — {{ ouvert.erreur }}</p>
            } @else if (ouvert.lu; as lu) {
              @if (lu.suite) {
                <p class="aide">{{ t('ecran.tableaux-de-bord.detail-tronque', { lignes: lu.lignes.length }) }}</p>
              }
              @if (lu.lignes.length === 0) {
                <p class="aide">{{ t('ecran.tableaux-de-bord.detail-vide') }}</p>
              } @else {
                <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.tableaux-de-bord.lignes-du-point')">
                  <table class="ts-tableau">
                    <caption class="ts-lecteur-ecran">{{ t('ecran.tableaux-de-bord.detail-du-point', { titre: ouvert.titre, groupe: ouvert.groupe }) }}</caption>
                    <thead>
                      <tr>
                        @for (entete of lu.entetes; track entete) {
                          <th scope="col">{{ entete }}</th>
                        }
                      </tr>
                    </thead>
                    <tbody>
                      @for (ligne of pagesDuDetail.elements(); track $index) {
                        <tr>
                          @for (cellule of ligne; track $index) {
                            <td>{{ cellule }}</td>
                          }
                        </tr>
                      }
                    </tbody>
                  </table>
                </div>
                <ts-pagination [pagination]="pagesDuDetail" [objet]="t('ecran.tableaux-de-bord.lignes-du-point')" />
              }
            } @else {
              <p class="aide">{{ t('ecran.tableaux-de-bord.chargement') }}</p>
            }
          </div>
        </section>
      }

      <section class="ts-carte" aria-labelledby="titre-enregistres">
        <div class="ts-carte__entete"><h2 id="titre-enregistres">{{ t('ecran.tableaux-de-bord.tableaux-enregistres') }}</h2></div>
        <div class="ts-carte__corps">
          <ul class="enregistres">
            @for (tableau of tableaux(); track tableau.identifiant) {
              <li>
                <span class="nom">
                  <strong>{{ tableau.nom }}</strong>
                  <span class="aide">{{ t('ecran.tableaux-de-bord.tuiles', { tuiles: tableau.tuiles.length }) }} · {{ t(tableau.partage === 'ETABLISSEMENT' ? 'ecran.tableaux-de-bord.partage-a-l-etablissement' : 'ecran.tableaux-de-bord.personnel') }} · {{ tableau.modifieA | date: 'medium' }}</span>
                </span>
                <span class="actions">
                  <button type="button" class="ts-bouton" (click)="ouvrir(tableau)">{{ t('ecran.tableaux-de-bord.ouvrir', { tableau: tableau.nom }) }}</button>
                  @if (tableau.mien) {
                    <button type="button" class="ts-bouton ts-bouton--danger" (click)="supprimer(tableau)">
                      {{ t('ecran.tableaux-de-bord.supprimer', { tableau: tableau.nom }) }}
                    </button>
                  }
                </span>
              </li>
            } @empty {
              <li class="aide">{{ t('ecran.tableaux-de-bord.aucun-tableau-enregistre') }}</li>
            }
          </ul>
        </div>
      </section>
    } @else if (inactif()) {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.tableaux-de-bord.tableaux-non-actives') }}</strong>
        <span>{{ inactif() }}</span>
      </div>
    } @else if (erreur()) {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.tableaux-de-bord.catalogue-indisponible') }}</strong>
        <span>{{ t('ecran.tableaux-de-bord.les-vues-analytiques-n-ont-pas-pu-etre-lues') }}</span>
      </div>
    } @else {
      <div class="ts-squelette squelette"></div>
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--ts-espace-5); }
    .pile { display: flex; flex-direction: column; gap: var(--ts-espace-4); }
    .rangee { display: flex; flex-wrap: wrap; gap: var(--ts-espace-3); align-items: flex-start; }
    .rangee .ts-champ, .pile > .ts-champ { flex: 1 1 14rem; max-width: 32rem; min-width: 0; }
    .ts-champ__controle, .ts-bouton { min-height: 44px; }
    .groupe { border: 1px solid var(--ts-bordure); border-radius: var(--ts-rayon-m); padding: var(--ts-espace-3); margin: 0; min-width: 0; }
    legend { font-weight: var(--ts-graisse-moyenne); padding: 0 var(--ts-espace-1); }
    .choix { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2) var(--ts-espace-4); }
    .case { display: flex; align-items: center; gap: var(--ts-espace-2); min-height: 44px; cursor: pointer; }
    .case input { width: 24px; height: 24px; flex: none; margin: 0; }
    .actions { display: flex; flex-wrap: wrap; gap: var(--ts-espace-2); }
    .entete-tableau { display: flex; flex-wrap: wrap; justify-content: space-between; gap: var(--ts-espace-2); align-items: center; }
    .grille { list-style: none; margin: 0; padding: 0; display: grid; gap: var(--ts-espace-4);
      grid-template-columns: repeat(auto-fill, minmax(min(100%, 22rem), 1fr)); }
    .tuile { display: flex; flex-direction: column; gap: var(--ts-espace-3); min-width: 0; padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure); border-radius: var(--ts-rayon-m); background: var(--ts-surface); }
    .tuile h3 { margin: 0; font-size: var(--ts-taille-l); overflow-wrap: anywhere; }
    .tuile > .ts-bouton { align-self: flex-start; }
    .aide { margin: 0; color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); overflow-wrap: anywhere; }
    .erreur { margin: 0; color: var(--ts-critique); background: var(--ts-critique-fond); padding: var(--ts-espace-2); border-radius: var(--ts-rayon-s); overflow-wrap: anywhere; }
    .enregistres { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--ts-espace-2); }
    .enregistres li { display: flex; flex-wrap: wrap; justify-content: space-between; gap: var(--ts-espace-2); align-items: center; }
    .nom { display: flex; flex-direction: column; min-width: 0; overflow-wrap: anywhere; }
    .squelette { height: 12rem; }
    .ts-tableau-cadre { overflow-x: auto; max-width: 100%; }
  `,
})
export class TableauxDeBord implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_TABLEAUX_DE_BORD, ...LIBELLES_SERVICE_TABLEAUX_DE_BORD });
  private readonly comparaisons = LIBELLES_DES_COMPARAISONS(libellesDeLEcran(LIBELLES_SERVICE_CONSTRUCTEUR_DE_RAPPORTS));
  private readonly catalogues = inject(ServiceConstructeurDeRapports);
  private readonly service = inject(ServiceTableauxDeBord);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly types = TYPES;
  protected readonly granularites = GRANULARITES;
  protected readonly libellesDesTypes = LIBELLES_DES_TYPES(this.t);
  protected readonly libellesDesAgregats = LIBELLES_DES_AGREGATS(this.t);
  protected readonly libellesDesGranularites = LIBELLES_DES_GRANULARITES(this.t);

  protected readonly catalogue = signal<CatalogueAnalytique | null>(null);
  protected readonly erreur = signal(false);
  protected readonly inactif = signal<string | null>(null);
  protected readonly vue = signal('');
  protected readonly type = signal<TypeDeGraphique>('BARRES');
  protected readonly agregat = signal<Agregat>('COMPTE');
  protected readonly colonneMesuree = signal('');
  protected readonly colonneRegroupee = signal('');
  protected readonly granularite = signal<Granularite>('VALEUR');
  protected readonly titre = signal('');
  protected readonly filtres = signal<readonly FiltreSaisi[]>([]);
  protected readonly apercu = signal<TuileAffichee | null>(null);
  protected readonly tuiles = signal<readonly TuileAffichee[]>([]);
  protected readonly tableaux = signal<readonly TableauEnregistre[]>([]);
  protected readonly ouvert = signal<TableauEnregistre | null>(null);
  protected readonly nom = signal('');
  protected readonly partage = signal<Partage>('PERSONNELLE');
  protected readonly annonce = signal('');
  protected readonly detail = signal<DetailOuvert | null>(null);
  /** US-618 : les lignes d'un point, jusqu'à 500, par pages comme tout tableau (ADR-0198). */
  protected readonly pagesDuDetail = new PaginationLocale(() => this.detail()?.lu?.lignes);

  protected readonly vueChoisie = computed(() =>
    this.catalogue()?.vues.find((candidate) => candidate.nom === this.vue()) ?? null,
  );
  protected readonly numeriques = computed(() => this.colonnes().filter((colonne) => colonne.nature === 'NOMBRE'));
  protected readonly regroupables = computed(() =>
    this.type() === 'LIGNES' ? this.colonnes().filter((colonne) => colonne.nature !== 'TEXTE' && colonne.nature !== 'BOOLEEN')
      : this.colonnes(),
  );
  protected readonly agregatsPermis = computed<readonly Agregat[]>(() => {
    const permis = this.type() === 'ANNEAU' ? (['COMPTE', 'SOMME'] as const) : AGREGATS;
    return this.numeriques().length === 0 ? ['COMPTE'] : permis;
  });
  protected readonly regroupementDate = computed(() =>
    estDatee(this.colonnes().find((colonne) => colonne.nom === this.colonneRegroupee())?.nature),
  );
  protected readonly graphique = computed<SaisieDeGraphique>(() => ({
    vue: this.vue(),
    type: this.type(),
    mesure: { agregat: this.agregat(), colonne: this.agregat() === 'COMPTE' ? null : this.colonneMesuree() || null },
    regroupement: this.type() === 'INDICATEUR' || !this.colonneRegroupee() ? null
      : { colonne: this.colonneRegroupee(), granularite: this.regroupementDate() ? this.granularite() : 'VALEUR' },
    filtres: this.filtres(),
  }));
  protected readonly complet = computed(() => graphiqueComplet(this.graphique(), this.vueChoisie()));
  protected readonly titreAffiche = computed(() => this.titre().trim() || this.libellesDesTypes[this.type()]);
  protected readonly enregistrable = computed(() => this.tuiles().length > 0 && this.nom().trim() !== '');
  protected readonly peutPartager = computed(() =>
    this.contexte.possedeLaPermission('rapports.vues.partager', 'ROLE_TS_PILOTAGE'),
  );

  async ngOnInit(): Promise<void> {
    try {
      this.catalogue.set(await this.catalogues.catalogue());
      await this.rechargerLesTableaux();
    } catch (echec) {
      if (echec instanceof HttpErrorResponse && echec.status === 403) {
        this.inactif.set(String(echec.error?.detail ?? this.t('ecran.tableaux-de-bord.ne-vous-sont-pas-ouverts')));
      } else {
        this.erreur.set(true);
      }
    }
  }

  protected choisirLaVue(nom: string): void {
    this.vue.set(nom);
    this.colonneMesuree.set('');
    this.colonneRegroupee.set('');
    this.filtres.set([]);
    this.apercu.set(null);
    this.ajusterLAgregat();
  }

  protected choisirLeType(type: TypeDeGraphique): void {
    this.type.set(type);
    if (!this.regroupables().some((colonne) => colonne.nom === this.colonneRegroupee())) {
      this.colonneRegroupee.set('');
    }
    this.ajusterLAgregat();
  }

  protected choisirLAgregat(agregat: Agregat): void {
    this.agregat.set(agregat);
    if (agregat === 'COMPTE') {
      this.colonneMesuree.set('');
    }
  }

  protected choisirLeRegroupement(colonne: string): void {
    this.colonneRegroupee.set(colonne);
    this.granularite.set(this.regroupementDate() ? 'MOIS' : 'VALEUR');
  }

  /** Ce que la tuile retient des lignes de sa vue, lu sous son titre : « heures au moins 2 · annulee égal faux ». */
  protected resumeDesFiltres(tuile: Tuile): string {
    return tuile.graphique.filtres
      .map((filtre) => `${filtre.colonne} ${this.comparaisons[filtre.operateur]} ${filtre.valeur}`)
      .join(' · ');
  }

  protected libelleDeMesure(tuile: Tuile): string {
    const { agregat, colonne } = tuile.graphique.mesure;
    return colonne ? `${this.libellesDesAgregats[agregat]} — ${colonne}` : this.libellesDesAgregats[agregat];
  }

  protected async apercevoir(): Promise<void> {
    const tuile: Tuile = { titre: this.titreAffiche(), graphique: this.graphique() };
    this.apercu.set({ tuile, donnees: null, erreur: null });
    const lue = await this.lire(tuile);
    this.apercu.set(lue);
    if (lue.donnees) {
      this.annonce.set(this.t('ecran.tableaux-de-bord.apercu-affiche'));
      setTimeout(() => document.getElementById('titre-apercu')?.focus());
    }
  }

  protected async ajouter(): Promise<void> {
    const tuile: Tuile = { titre: this.titre().trim(), graphique: this.graphique() };
    const rang = this.tuiles().length;
    this.tuiles.update((tuiles) => [...tuiles, { tuile, donnees: null, erreur: null }]);
    this.annonce.set(this.t('ecran.tableaux-de-bord.tuile-ajoutee', { titre: tuile.titre }));
    this.titre.set('');
    await this.relire(rang);
  }

  protected retirer(rang: number): void {
    const retiree = this.tuiles()[rang];
    this.tuiles.update((tuiles) => tuiles.filter((_, indice) => indice !== rang));
    this.annonce.set(this.t('ecran.tableaux-de-bord.tuile-retiree', { titre: retiree?.tuile.titre ?? '' }));
  }

  protected async rafraichir(): Promise<void> {
    this.tuiles.update((tuiles) => tuiles.map((affichee) => ({ tuile: affichee.tuile, donnees: null, erreur: null })));
    await Promise.all(this.tuiles().map((_, rang) => this.relire(rang)));
    this.annonce.set(this.t('ecran.tableaux-de-bord.tableau-rafraichi'));
  }

  protected nouveau(): void {
    this.tuiles.set([]);
    this.ouvert.set(null);
    this.nom.set('');
    this.partage.set('PERSONNELLE');
    this.annonce.set(this.t('ecran.tableaux-de-bord.nouveau-tableau-vide'));
  }

  protected async ouvrir(tableau: TableauEnregistre): Promise<void> {
    this.ouvert.set(tableau);
    this.nom.set(tableau.nom);
    this.partage.set(tableau.partage);
    this.tuiles.set(tableau.tuiles.map((tuile) => ({ tuile, donnees: null, erreur: null })));
    await this.rafraichir();
    this.annonce.set(this.t('ecran.tableaux-de-bord.tableau-ouvert', { tableau: tableau.nom }));
  }

  protected async enregistrer(): Promise<void> {
    try {
      const tableau = await this.service.enregistrer(this.nom().trim(), this.definitions(), this.partage());
      this.ouvert.set(tableau);
      this.notifications.succes(this.t('ecran.tableaux-de-bord.tableau-enregistre'),
        this.t('ecran.tableaux-de-bord.se-rouvre-depuis-la-liste', { tableau: tableau.nom }));
      await this.rechargerLesTableaux();
    } catch {
      // Le refus du serveur (nom déjà pris, partage non permis, tuile illisible) est affiché par l'intercepteur.
    }
  }

  protected async mettreAJour(courant: TableauEnregistre): Promise<void> {
    try {
      const tableau = await this.service.modifier(courant.identifiant, this.nom().trim(), this.definitions(), this.partage());
      this.ouvert.set(tableau);
      this.notifications.succes(this.t('ecran.tableaux-de-bord.tableau-mis-a-jour'),
        this.t('ecran.tableaux-de-bord.est-enregistre', { tableau: tableau.nom }));
      await this.rechargerLesTableaux();
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async supprimer(tableau: TableauEnregistre): Promise<void> {
    try {
      await this.service.supprimer(tableau.identifiant);
      if (this.ouvert()?.identifiant === tableau.identifiant) {
        this.ouvert.set(null);
      }
      this.annonce.set(this.t('ecran.tableaux-de-bord.tableau-supprime', { tableau: tableau.nom }));
      await this.rechargerLesTableaux();
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  /** US-618 (critère 11.2) : ouvre les lignes de la vue qui composent ce point, puis y porte le focus. */
  protected async forer(tuile: Tuile, point: Point): Promise<void> {
    const groupe = point.etiquette || tuile.titre;
    this.detail.set({ titre: tuile.titre, groupe, lu: null, erreur: null });
    try {
      const lu = await this.service.detail(tuile.graphique, point);
      this.detail.set({ titre: tuile.titre, groupe, lu, erreur: null });
      this.annonce.set(this.t('ecran.tableaux-de-bord.detail-affiche', { lignes: lu.lignes.length }));
    } catch (echec) {
      const motif = echec instanceof HttpErrorResponse ? echec.error?.detail : undefined;
      this.detail.set({ titre: tuile.titre, groupe, lu: null,
        erreur: String(motif ?? this.t('ecran.tableaux-de-bord.la-vue-n-a-pas-pu-etre-lue')) });
    }
    setTimeout(() => document.getElementById('titre-detail-tuile')?.focus());
  }

  protected fermerLeDetail(): void {
    this.detail.set(null);
    this.annonce.set(this.t('ecran.tableaux-de-bord.detail-ferme'));
  }

  private colonnes(): readonly ColonneDuCatalogue[] {
    return this.vueChoisie()?.colonnes ?? [];
  }

  private ajusterLAgregat(): void {
    if (!this.agregatsPermis().includes(this.agregat())) {
      this.choisirLAgregat('COMPTE');
    }
  }

  private definitions(): readonly Tuile[] {
    return this.tuiles().map((affichee) => affichee.tuile);
  }

  private async relire(rang: number): Promise<void> {
    const affichee = this.tuiles()[rang];
    if (!affichee) {
      return;
    }
    const lue = await this.lire(affichee.tuile);
    this.tuiles.update((tuiles) => tuiles.map((courante, indice) =>
      indice === rang && courante.tuile === affichee.tuile ? lue : courante));
  }

  private async lire(tuile: Tuile): Promise<TuileAffichee> {
    try {
      return { tuile, donnees: await this.service.graphique(tuile.graphique), erreur: null };
    } catch (echec) {
      const detail = echec instanceof HttpErrorResponse ? echec.error?.detail : undefined;
      return { tuile, donnees: null, erreur: String(detail ?? this.t('ecran.tableaux-de-bord.la-vue-n-a-pas-pu-etre-lue')) };
    }
  }

  private async rechargerLesTableaux(): Promise<void> {
    this.tableaux.set(await this.service.tableaux());
  }
}
