import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, ElementRef, OnInit, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import {
  EquipeDePartage,
  OPERATEURS,
  Operateur,
  PERIODES,
  Partage,
  ServiceRapports,
  VueEnregistree,
  estNumerique,
  etatDuTri,
  operateurEnClair,
} from './service-rapports';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_RAPPORTS } from './libelles-rapports';
import { LIBELLES_SERVICE_RAPPORTS } from './libelles-service-rapports';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

/**
 * Rapports — section 8 de l'avis (lot G), filtres, tri, vues enregistrées et détail (lot K1, critère
 * 11.2 du Devis, ADR-0034).
 *
 * <p>Chaque rapport affiche <strong>la description de ses colonnes</strong> à côté du tableau. Un
 * gestionnaire qui ne sait pas ce que compte une colonne fondera une décision sur une intuition ;
 * la description n'est donc pas une aide facultative, c'est une partie du résultat.
 *
 * <p>La période est toujours visible et toujours bornée : un rapport « depuis le début » ne se
 * compare pas d'une exécution à l'autre. Les en-têtes de colonne sont des boutons qui trient, et
 * annoncent leur état par {@code aria-sort}; le détail d'une ligne s'ouvre dans le flux de la page,
 * sous le tableau — aucun panneau ne recouvre le rapport.
 */
@Component({
  selector: 'ts-rapports',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, DateRegionale, FormsModule, RouterLink],
  template: `
    <section class="entete">
      <div>
        <h1>{{ t('ecran.rapports.rapports') }}</h1>
        <p class="sous-titre">
          {{ t('ecran.rapports.agregations-des-memes-faits-que-l-extraction') }}
        </p>
      </div>

      <div class="groupe" role="group" [attr.aria-label]="t('ecran.rapports.periode-du-rapport')">
        @for (periode of periodes; track periode.jours) {
          <button
            type="button"
            class="ts-bouton ts-bouton--compact"
            [attr.aria-pressed]="service.jours() === periode.jours"
            (click)="service.changerLaPeriode(periode.jours)"
          >
            {{ periode.libelle }}
          </button>
        }
      </div>
    </section>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="catalogue" [attr.aria-label]="t('ecran.rapports.rapports-offerts')">
      @for (type of service.catalogue(); track type.code) {
        <button
          type="button"
          class="ts-carte carte-rapport"
          [class.actif]="service.rapport()?.code === type.code"
          [attr.aria-pressed]="service.rapport()?.code === type.code"
          (click)="service.choisir(type.code)"
        >
          <strong>{{ type.titre }}</strong>
          <span>{{ type.description }}</span>
        </button>
      } @empty {
        <div class="ts-carte ts-etat-vide">
          <strong>{{ t('ecran.rapports.catalogue-indisponible') }}</strong>
          <span>{{ t('ecran.rapports.aucun-rapport-n-a-pu-etre-charge') }}</span>
        </div>
      }
    </section>

    <section class="ts-carte" aria-labelledby="titre-vues">
      <div class="ts-carte__entete">
        <h2 id="titre-vues">{{ t('ecran.rapports.vues-enregistrees') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <ul class="vues" [attr.aria-label]="t('ecran.rapports.vues-enregistrees')">
          @for (vue of service.vues(); track vue.identifiant) {
            <li class="vue">
              <div class="vue__texte">
                <strong>{{ vue.nom }}</strong>
                <span>
                  {{ t('ecran.rapports.jours-filtre', { titreRapport: vue.titreRapport, periodeJours: vue.periodeJours, filtres: vue.filtres.length, partageEnClair: partageEnClair(vue) }) }}
                </span>
              </div>
              <div class="actions">
                <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.rapports.ouvrir-la-vue', { vue: vue.nom })" (click)="ouvrir(vue)">
                  {{ t('ecran.rapports.ouvrir') }}
                </button>
                @if (vue.mienne) {
                  <button type="button" class="ts-bouton ts-bouton--discret" [attr.aria-label]="t('ecran.rapports.supprimer-la-vue', { vue: vue.nom })"
                          (click)="supprimer(vue)">
                    {{ t('ecran.rapports.supprimer') }}
                  </button>
                }
              </div>
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.rapports.aucune-vue-enregistree-affichez-un-rapport') }}</li>
          }
        </ul>
      </div>
    </section>

    @if (service.enChargement()) {
      <div class="ts-squelette squelette-tableau"></div>
    } @else if (service.rapport(); as rapport) {
      <section class="ts-carte" [attr.aria-label]="t('ecran.rapports.resultat-du-rapport')">
        <div class="ts-carte__entete">
          <div>
            <h2 id="titre-resultat">{{ rapport.titre }}</h2>
            <p class="periode">
              {{ t('ecran.rapports.du-au-produit', { debut: (rapport.debut | date: 'longDate'), fin: (rapport.fin | date: 'longDate'), produitA: (rapport.produitA | date: 'medium') }) }}
            </p>
          </div>
          <a class="ts-bouton ts-bouton--compact" [href]="adresseCsv(rapport.code)">
            {{ t('ecran.rapports.exporter-en-csv') }}
            <span class="ts-lecteur-ecran">{{ t('ecran.rapports.rapport-tel-qu-affiche', { rapport: rapport.titre }) }}</span>
          </a>
        </div>

        <div class="ts-carte__corps">
          <form class="filtre" aria-labelledby="titre-filtre" (ngSubmit)="ajouterLeFiltre()">
            <h3 id="titre-filtre">{{ t('ecran.rapports.filtrer-le-rapport') }}</h3>
            <div class="filtre__champs">
              <div class="champ">
                <label for="filtre-colonne">{{ t('ecran.rapports.colonne') }}</label>
                <select id="filtre-colonne" class="ts-champ__controle" name="colonne" [(ngModel)]="colonne"
                        (ngModelChange)="operateur = 'CONTIENT'">
                  @for (nom of rapport.colonnes; track nom) {
                    <option [value]="nom">{{ nom }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="filtre-operateur">{{ t('ecran.rapports.comparaison') }}</label>
                <select id="filtre-operateur" class="ts-champ__controle" name="operateur" [(ngModel)]="operateur">
                  @for (choix of operateursPossibles(); track choix.code) {
                    <option [value]="choix.code">{{ choix.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="filtre-valeur">{{ t('ecran.rapports.valeur') }}</label>
                <input id="filtre-valeur" class="ts-champ__controle" name="valeur" maxlength="200" [(ngModel)]="valeur"
                       [attr.inputmode]="colonneNumerique() ? 'decimal' : null" />
              </div>
              <button type="submit" class="ts-bouton">{{ t('ecran.rapports.ajouter-le-filtre') }}</button>
            </div>
            @if (service.filtres().length > 0) {
              <ul class="filtres-actifs" [attr.aria-label]="t('ecran.rapports.filtres-appliques')">
                @for (filtre of service.filtres(); track $index; let rang = $index) {
                  <li>
                    <button type="button" class="ts-bouton ts-bouton--compact" (click)="retirer(rang)"
                            [attr.aria-label]="t('ecran.rapports.retirer-le-filtre', { colonne: filtre.colonne, enClair: enClair(filtre.operateur), valeur: filtre.valeur })">
                      {{ filtre.colonne }} {{ enClair(filtre.operateur) }} « {{ filtre.valeur }} » <span aria-hidden="true">×</span>
                    </button>
                  </li>
                }
              </ul>
            }
          </form>

          @if (rapport.vide) {
            <p class="vide">
              @if (service.filtres().length > 0) {
                {{ t('ecran.rapports.aucune-ligne-ne-correspond-aux-filtres-retirez') }}
              } @else {
                {{ t('ecran.rapports.aucune-donnee-sur-cette-periode-ce-n-est-pas') }}
              }
            </p>
          } @else {
            <div class="tableau-defilant" tabindex="0" role="region" [attr.aria-label]="t('ecran.rapports.tableau', { rapport: rapport.titre })">
              <table>
                <caption class="ts-lecteur-ecran">
                  {{ t('ecran.rapports.lignes-les-en-tetes-de-colonne-trient', { rapport: rapport.titre, lignes: rapport.lignes.length }) }}
                </caption>
                <thead>
                  <tr>
                    @for (colonne of rapport.colonnes; track colonne; let index = $index) {
                      <th scope="col" [attr.aria-sort]="etat(colonne)">
                        <button type="button" class="tri" [attr.title]="rapport.descriptionsColonnes[index]" (click)="trier(colonne)">
                          {{ colonne }}
                          <span class="tri__indice" aria-hidden="true">{{ indice(colonne) }}</span>
                        </button>
                      </th>
                    }
                    @if (offreUnDetail()) {
                      <th scope="col">{{ t('ecran.rapports.detail') }}</th>
                    }
                  </tr>
                </thead>
                <tbody>
                  @for (ligne of pagesDuDetail.elements(); track $index) {
                    <tr>
                      @for (cellule of ligne; track $index) {
                        <td class="ts-chiffres">{{ cellule }}</td>
                      }
                      @if (offreUnDetail()) {
                        <td>
                          <button type="button" class="ts-bouton ts-bouton--compact" (click)="ouvrirLeDetail(ligne)"
                                  [attr.aria-label]="t('ecran.rapports.voir-le-detail', { designation: designation(ligne) })">
                            {{ t('ecran.rapports.detail') }}
                          </button>
                        </td>
                      }
                    </tr>
                  }
                </tbody>
              </table>
              <ts-pagination [pagination]="pagesDuDetail" [objet]="t('ecran.rapports.detail')" />
            </div>

            <details class="dictionnaire">
              <summary>{{ t('ecran.rapports.que-compte-chaque-colonne') }}</summary>
              <dl>
                @for (colonne of rapport.colonnes; track colonne; let index = $index) {
                  <div>
                    <dt>{{ colonne }}</dt>
                    <dd>{{ rapport.descriptionsColonnes[index] }}</dd>
                  </div>
                }
              </dl>
            </details>
          }

          <form class="enregistrer" aria-labelledby="titre-enregistrer" (ngSubmit)="enregistrer()">
            <h3 id="titre-enregistrer">{{ t('ecran.rapports.enregistrer-cette-vue') }}</h3>
            <p class="aide">{{ t('ecran.rapports.le-rapport-la-periode-les-filtres-et-le-tri') }}</p>
            <div class="filtre__champs">
              <div class="champ">
                <label for="vue-nom">{{ t('ecran.rapports.nom-de-la-vue') }}</label>
                <input id="vue-nom" class="ts-champ__controle" name="nom" maxlength="120" required [(ngModel)]="nomDeVue" />
              </div>
              @if (peutPartager()) {
                <div class="champ">
                  <label for="vue-partage">{{ t('ecran.rapports.partager') }}</label>
                  <select id="vue-partage" class="ts-champ__controle" name="partage" [(ngModel)]="partage">
                    <option value="PERSONNELLE">{{ t('ecran.rapports.personne-d-autre') }}</option>
                    @for (equipe of equipes(); track equipe.identifiant) {
                      <option [value]="'EQUIPE:' + equipe.identifiant">{{ t('ecran.rapports.l-equipe', { equipe: equipe.libelle }) }}</option>
                    }
                    <option value="ETABLISSEMENT">{{ t('ecran.rapports.tout-l-etablissement') }}</option>
                  </select>
                </div>
              }
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.rapports.enregistrer-cette-vue') }}</button>
            </div>
          </form>
        </div>
      </section>

      @if (service.detail(); as detail) {
        <section class="ts-carte" aria-labelledby="titre-detail">
          <div class="ts-carte__entete">
            <div>
              <h2 id="titre-detail" tabindex="-1">{{ t('ecran.rapports.detail-2', { detail: detail.titre }) }}</h2>
              <p class="periode">{{ t('ecran.rapports.element', { ligneEnClair: ligneEnClair(detail.ligne), elements: detail.elements.length }) }}</p>
            </div>
            <button type="button" class="ts-bouton ts-bouton--compact" (click)="fermerLeDetail()">{{ t('ecran.rapports.fermer-le-detail') }}</button>
          </div>
          <div class="ts-carte__corps">
            @if (detail.tronque) {
              <p class="aide">{{ t('ecran.rapports.seuls-les-premiers-elements-sont-montres', { elements: detail.elements.length }) }}</p>
            }
            @if (detail.elements.length === 0) {
              <p class="vide">{{ t('ecran.rapports.aucun-element-que-vous-puissiez-consulter') }}</p>
            } @else {
              <div class="tableau-defilant" tabindex="0" role="region" [attr.aria-label]="t('ecran.rapports.tableau-du-detail')">
                <table>
                  <caption class="ts-lecteur-ecran">{{ t('ecran.rapports.elements-comptes-par-la-ligne', { ligneEnClair: ligneEnClair(detail.ligne) }) }}</caption>
                  <thead>
                    <tr>
                      @for (colonne of detail.colonnes; track colonne.nom) {
                        <th scope="col" [attr.title]="colonne.description">{{ colonne.nom }}</th>
                      }
                    </tr>
                  </thead>
                  <tbody>
                    @for (element of pagesDesElements.elements(); track $index) {
                      <tr>
                        @for (cellule of element.cellules; track $index; let premiere = $first) {
                          <td>
                            @if (premiere && element.lien) {
                              <a class="lien" [routerLink]="element.lien">{{ cellule }}</a>
                            } @else {
                              {{ cellule }}
                            }
                          </td>
                        }
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
              <ts-pagination [pagination]="pagesDesElements" [objet]="t('ecran.rapports.tableau-du-detail')" />
            }
          </div>
        </section>
      }
    } @else {
      <div class="ts-carte ts-etat-vide">
        <strong>{{ t('ecran.rapports.aucun-rapport-selectionne') }}</strong>
        <span>{{ t('ecran.rapports.choisissez-un-rapport-ci-dessus') }}</span>
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
    }

    .entete {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-start;
      justify-content: space-between;
      gap: var(--ts-espace-5);
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      max-width: 48ch;
    }

    .groupe {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .groupe .ts-bouton,
    .actions .ts-bouton,
    .filtres-actifs .ts-bouton,
    td .ts-bouton,
    .ts-carte__entete .ts-bouton {
      min-height: 44px;
    }

    .catalogue {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(15rem, 100%), 1fr));
      gap: var(--ts-espace-3);
    }

    .carte-rapport {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      padding: var(--ts-espace-4);
      text-align: left;
      font: inherit;
      color: inherit;
      cursor: pointer;
      /* Le cadre est la limite du bouton : 3:1 au moins (1.4.11, ADR-0146). */
      border: 1px solid var(--ts-bordure-forte);
    }

    .carte-rapport.actif {
      border-color: var(--ts-accent);
      box-shadow: inset 0 0 0 1px var(--ts-accent);
    }

    .carte-rapport span {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .periode {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .vues {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .vue {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      justify-content: space-between;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      padding: var(--ts-espace-3);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      min-width: 0;
    }

    .vue__texte {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      flex: 1 1 16rem;
      min-width: 0;
      overflow-wrap: anywhere;
    }

    .vue__texte span {
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .filtre,
    .enregistrer {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
      margin: 0 0 var(--ts-espace-4);
    }

    .enregistrer {
      margin: var(--ts-espace-5) 0 0;
      padding-top: var(--ts-espace-4);
      border-top: 1px solid var(--ts-bordure);
    }

    .filtre h3,
    .enregistrer h3 {
      margin: 0;
      font-size: var(--ts-taille-m);
    }

    .filtre__champs {
      display: flex;
      flex-wrap: wrap;
      align-items: flex-end;
      gap: var(--ts-espace-3);
    }

    .filtre__champs > .ts-bouton {
      min-height: 44px;
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      flex: 1 1 12rem;
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .champ .ts-champ__controle {
      min-height: 44px;
    }

    .filtres-actifs {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .filtres-actifs .ts-bouton {
      max-width: 100%;
      white-space: normal;
      overflow-wrap: anywhere;
      text-align: left;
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

    .tableau-defilant:focus-visible {
      outline: 3px solid var(--ts-accent);
      outline-offset: 2px;
    }

    table {
      width: 100%;
      border-collapse: collapse;
      font-size: var(--ts-taille-s);
    }

    th,
    td {
      padding: var(--ts-espace-2) var(--ts-espace-3);
      text-align: left;
      border-bottom: 1px solid var(--ts-bordure);
      white-space: nowrap;
    }

    th {
      padding: 0;
    }

    th:not(:has(.tri)) {
      padding: var(--ts-espace-2) var(--ts-espace-3);
    }

    .tri {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-1);
      width: 100%;
      min-height: 44px;
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border: 0;
      background: transparent;
      color: inherit;
      font: inherit;
      font-weight: var(--ts-graisse-forte);
      text-align: left;
      cursor: pointer;
    }

    .tri:focus-visible {
      outline: 3px solid var(--ts-accent);
      outline-offset: -3px;
    }

    .tri__indice {
      min-width: 1ch;
    }

    .lien {
      display: inline-flex;
      align-items: center;
      min-height: 44px;
    }

    .dictionnaire {
      margin-top: var(--ts-espace-4);
    }

    .dictionnaire summary {
      display: flex;
      align-items: center;
      min-height: 44px;
      cursor: pointer;
    }

    .dictionnaire dl {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(18rem, 100%), 1fr));
      gap: var(--ts-espace-3);
      margin: var(--ts-espace-3) 0 0;
    }

    .dictionnaire dt {
      font-weight: 600;
    }

    .dictionnaire dd {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
    }

    .vide,
    .aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      max-width: 60ch;
    }

    .squelette-tableau {
      height: 16rem;
    }
  `,
})
export class Rapports implements OnInit {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_RAPPORTS, ...LIBELLES_SERVICE_RAPPORTS });
  protected readonly pagesDuDetail = new PaginationLocale(() => this.service.rapport()?.lignes);
  /** US-618 : les éléments derrière une ligne, jusqu'à 500, par pages comme tout tableau (ADR-0198). */
  protected readonly pagesDesElements = new PaginationLocale(() => this.service.detail()?.elements);
  protected readonly service = inject(ServiceRapports);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly periodes = PERIODES;
  protected readonly annonce = signal('');
  protected readonly equipes = signal<readonly EquipeDePartage[]>([]);

  protected colonne = '';
  protected operateur: Operateur = 'CONTIENT';
  protected valeur = '';
  protected nomDeVue = '';
  protected partage = 'PERSONNELLE';

  protected readonly peutPartager = computed(() =>
    this.contexte.possedeLaPermission('rapports.vues.partager', 'ROLE_TS_PILOTAGE'),
  );
  protected readonly offreUnDetail = computed(
    () => (this.service.typeCourant()?.dimensionsDuDetail ?? []).length > 0,
  );

  ngOnInit(): void {
    void this.service.chargerLeCatalogue();
    void this.service.chargerLesVues();
    if (this.peutPartager()) {
      void this.service.mesEquipes().then((equipes) => this.equipes.set(equipes));
    }
  }

  protected adresseCsv(code: string): string {
    return this.service.adresseCsv(code);
  }

  protected colonneNumerique(): boolean {
    const type = this.service.typeCourant()?.colonnes.find((colonne) => colonne.nom === this.colonneChoisie());
    return estNumerique(type?.type);
  }

  /** Une colonne de texte ne se compare pas en nombre : seules « contient » et « égal » y sont offertes. */
  protected operateursPossibles(): ReturnType<typeof OPERATEURS> {
    return this.colonneNumerique() ? OPERATEURS(this.t) : OPERATEURS(this.t).filter((operateur) => !operateur.numerique);
  }

  protected enClair(operateur: Operateur): string {
    return operateurEnClair(operateur, this.t);
  }

  protected etat(colonne: string): string {
    return etatDuTri(this.service.tri(), colonne);
  }

  protected indice(colonne: string): string {
    const etat = this.etat(colonne);
    return etat === 'ascending' ? '▲' : etat === 'descending' ? '▼' : '';
  }

  protected trier(colonne: string): void {
    this.service.trierPar(colonne);
    const tri = this.service.tri();
    this.annonce.set(this.t(tri?.sens === 'DECROISSANT' ? 'ecran.rapports.rapport-trie-par-ordre-decroissant' : 'ecran.rapports.rapport-trie-par-ordre-croissant', { colonne }));
  }

  protected ajouterLeFiltre(): void {
    const colonne = this.colonneChoisie();
    if (!colonne || !this.valeur.trim()) {
      this.notifications.erreur(this.t('ecran.rapports.choisissez-une-colonne-et-saisissez-une-valeur'));
      return;
    }
    this.service.ajouterUnFiltre({ colonne, operateur: this.operateur, valeur: this.valeur });
    this.annonce.set(this.t('ecran.rapports.filtre-ajoute', { colonne, operateurEnClair: operateurEnClair(this.operateur, this.t), valeur: this.valeur.trim() }));
    this.valeur = '';
  }

  protected retirer(rang: number): void {
    this.service.retirerLeFiltre(rang);
    this.annonce.set(this.t('ecran.rapports.filtre-retire'));
  }

  protected async enregistrer(): Promise<void> {
    if (!this.nomDeVue.trim()) {
      this.notifications.erreur(this.t('ecran.rapports.donnez-un-nom-a-la-vue-pour-l-enregistrer'));
      return;
    }
    const [portee, equipe] = this.partage.split(':') as [Partage, string | undefined];
    try {
      const vue = await this.service.enregistrerLaVue(this.nomDeVue, portee, equipe ?? null);
      this.notifications.succes(this.t('ecran.rapports.vue-enregistree', { vue: vue.nom }));
      this.annonce.set(this.t('ecran.rapports.vue-enregistree', { vue: vue.nom }));
      this.nomDeVue = '';
    } catch {
      // Le refus du serveur — nom déjà pris, partage refusé — est présenté par l'intercepteur.
    }
  }

  protected async ouvrir(vue: VueEnregistree): Promise<void> {
    await this.service.ouvrirLaVue(vue);
    this.annonce.set(this.t('ecran.rapports.vue-ouverte', { vue: vue.nom }));
  }

  protected async supprimer(vue: VueEnregistree): Promise<void> {
    try {
      await this.service.supprimerLaVue(vue);
      this.notifications.succes(this.t('ecran.rapports.vue-supprimee', { vue: vue.nom }));
      this.annonce.set(this.t('ecran.rapports.vue-supprimee', { vue: vue.nom }));
    } catch {
      // L'intercepteur a présenté le refus.
    }
  }

  protected async ouvrirLeDetail(ligne: readonly string[]): Promise<void> {
    try {
      await this.service.ouvrirLeDetail(ligne);
      // Le détail s'ouvre sous le tableau : le focus y va, pour qu'un lecteur d'écran le trouve.
      setTimeout(() => this.hote.nativeElement.querySelector<HTMLElement>('#titre-detail')?.focus());
    } catch {
      // L'intercepteur a présenté le refus.
    }
  }

  protected fermerLeDetail(): void {
    this.service.fermerLeDetail();
    this.annonce.set(this.t('ecran.rapports.detail-ferme'));
  }

  protected designation(ligne: readonly string[]): string {
    const rapport = this.service.rapport();
    const dimensions = this.service.typeCourant()?.dimensionsDuDetail ?? [];
    return dimensions
      .map((dimension) => ligne[rapport?.colonnes.indexOf(dimension) ?? -1] || '(vide)')
      .join(' · ');
  }

  protected ligneEnClair(ligne: Readonly<Record<string, string>>): string {
    return Object.entries(ligne)
      .map(([colonne, valeur]) => `${colonne} : ${valeur || '(vide)'}`)
      .join(' · ');
  }

  protected partageEnClair(vue: VueEnregistree): string {
    const auteur = (vue.mienne ? '' : ' ' + this.t('ecran.rapports.partagee-avec-vous'));
    switch (vue.partage) {
      case 'EQUIPE':
        return this.t('ecran.rapports.equipe', { libelleEquipe: vue.libelleEquipe ?? '', auteur });
      case 'ETABLISSEMENT':
        return this.t('ecran.rapports.tout-l-etablissement-2', { auteur });
      default:
        return 'personnelle';
    }
  }

  private colonneChoisie(): string {
    return this.colonne || this.service.rapport()?.colonnes[0] || '';
  }
}
