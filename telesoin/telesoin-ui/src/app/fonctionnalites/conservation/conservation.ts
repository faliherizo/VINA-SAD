import { DateRegionale } from '../../noyau/formats-regionaux';
import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { Notifications } from '../../noyau/notifications';
import {
  CalendrierDeConservation,
  CategorieDeConservation,
  ActionALEcheance,
  ResumeDEpuration,
  ServiceConservation,
  VueArchive,
  VueEpuration,
  VueGel,
  bilanEnClair,
  effetDeLaRegle,
  tailleEnClair,
} from './service-conservation';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CONSERVATION } from './libelles-conservation';
import { LIBELLES_SERVICE_CONSERVATION } from './libelles-service-conservation';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';

type ModeDeDuree = 'A_FIXER' | 'MOIS' | 'PERMANENTE';

/** Forme d'un identifiant d'usager : l'écran le dit avant que le serveur ne le refuse. */
const IDENTIFIANT = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

/**
 * Conservation, gel et épuration (critère 16.19 du Devis, ADR-0036).
 *
 * <p>Trois temps : le calendrier dit, par catégorie, combien de temps on conserve et à partir de
 * quoi; un gel suspend toute épuration de ce qu'il vise; une épuration repère ce qui est échu, est
 * proposée, puis approuvée — par une autre personne que celle qui l'a proposée — avant toute
 * destruction, et laisse un rapport d'exécution. Sans règle fixée, rien n'est détruit.
 *
 * <p>Une version du dossier de l'usager peut dire « archiver » à l'échéance (ADR-0092) : le dossier approuvé est
 * scellé dans un paquet d'archive et passe en lecture seule; la section « Dossiers archivés » le liste et en
 * relit le paquet.
 */
@Component({
  selector: 'ts-conservation',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, DateRegionale, FormsModule, RouterLink],
  styles: `
    .ts-carte + .ts-carte {
      margin-top: var(--ts-espace-5);
    }

    .liste,
    .historique {
      list-style: none;
      margin: 0;
      padding: 0;
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    .ligne {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2) var(--ts-espace-4);
      align-items: flex-start;
      justify-content: space-between;
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
      min-width: 0;
    }

    .ligne--attenuee {
      background: var(--ts-surface-attenuee);
    }

    .ligne__principal {
      flex: 1 1 16rem;
      min-width: 0;
    }

    .ligne__titre {
      margin: 0 0 var(--ts-espace-1);
      font-size: var(--ts-taille-m);
      font-weight: var(--ts-graisse-forte);
      overflow-wrap: anywhere;
    }

    .ligne__meta,
    .vide,
    .aide {
      margin: 0;
      color: var(--ts-texte-attenue);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .effaces {
      margin: 0;
      padding-left: var(--ts-espace-5);
    }

    .effet {
      margin: var(--ts-espace-1) 0 0;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
      overflow-wrap: anywhere;
    }

    .champ {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 0;
    }

    .champ > label {
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .formulaire {
      display: grid;
      gap: var(--ts-espace-3);
      flex: 1 1 100%;
      padding: var(--ts-espace-4);
      border: 1px dashed var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface-attenuee);
      min-width: 0;
    }

    .cases {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
      padding: 0;
      border: 0;
      min-width: 0;
    }

    .cases legend {
      padding: 0;
      margin-bottom: var(--ts-espace-1);
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .case {
      display: inline-flex;
      align-items: center;
      gap: var(--ts-espace-1);
      min-height: 44px;
      font-size: var(--ts-taille-s);
    }

    /* La pastille garde 24 px; la boîte occupe toute la hauteur de la cible (44 px). */
    .case input {
      width: 24px;
      height: 44px;
      margin: 0;
      flex: 0 0 auto;
    }

    .erreur {
      margin: 0;
      color: var(--ts-critique);
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .traces {
      flex: 1 1 100%;
      min-width: 0;
    }

    .traces > summary {
      display: flex;
      align-items: center;
      min-height: 44px;
      cursor: pointer;
      font-size: var(--ts-taille-s);
      font-weight: var(--ts-graisse-moyenne);
    }

    .historique > li {
      padding: var(--ts-espace-2) 0;
      border-top: 1px solid var(--ts-bordure);
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .reglages {
      display: grid;
      grid-template-columns: minmax(0, max-content) minmax(0, 1fr);
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0 0 var(--ts-espace-3);
    }

    .reglages dt {
      font-weight: 600;
    }

    .reglages dd {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .entete-actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin-bottom: var(--ts-espace-4);
    }

    /* L'aide qui précède les gestes d'une carte : son texte touchait le bouton (ADR-0146). */
    .aide + .entete-actions {
      margin-top: var(--ts-espace-3);
    }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.conservation.conservation-et-epuration') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.conservation.le-calendrier-de-conservation-approuve') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-calendrier">
      <div class="ts-carte__entete">
        <h2 id="titre-calendrier">{{ t('ecran.conservation.calendrier-de-conservation') }}</h2>
      </div>
      <div class="ts-carte__corps">
        @if (calendrier(); as cal) {
          <p class="aide">
            {{ t('ecran.conservation.dates-lues-au-fuseau-de-l-etablissement', { fuseau: cal.fuseau, aujourdhui: cal.aujourdhui }) }}
          </p>
          <ul class="liste">
            @for (categorie of cal.categories; track categorie.identifiant) {
              <li class="ligne" [class.ligne--attenuee]="!categorie.active">
                <div class="ligne__principal">
                  <h3 class="ligne__titre">
                    {{ categorie.libelle }}
                    @if (!categorie.active) {
                      <span class="ts-etiquette">{{ t('ecran.conservation.retiree-de-la-liste') }}</span>
                    }
                  </h3>
                  <p class="ligne__meta">
                    {{ categorie.objetEnClair }}
                    @if (categorie.categorieDePiece) {
                      {{ t('ecran.conservation.categorie-de-piece-jointe', { categorieDePiece: categorie.categorieDePiece }) }}
                    }
                  </p>
                  @if (categorie.enVigueur; as regle) {
                    <p class="ligne__meta">
                      {{ t('ecran.conservation.version-en-vigueur-depuis', { version: regle.version, enVigueurLe: regle.enVigueurLe, dureeEnClair: regle.dureeEnClair, pointDeDepartEnClair: regle.pointDeDepartEnClair, referenceDApprobation: regle.referenceDApprobation }) }}
                      @if (regle.aLEcheance === 'ARCHIVER') {
                        · {{ regle.aLEcheanceEnClair }}
                      }
                    </p>
                  }
                  <p class="effet">{{ effet(categorie) }}</p>
                  @if (categorie.lEmporteSurLeDossier) {
                    <p class="ligne__meta">{{ t('ecran.conservation.l-emporte-sur-le-dossier') }}</p>
                  }
                </div>
                @if (peutAdministrer()) {
                  <button
                    type="button"
                    class="ts-bouton"
                    [attr.aria-expanded]="edition() === categorie.identifiant"
                    [attr.aria-label]="t('ecran.conservation.consigner-une-nouvelle-version', { categorie: categorie.libelle })"
                    (click)="ouvrirLaRegle(categorie)"
                  >
                    {{ t('ecran.conservation.nouvelle-version') }}
                  </button>
                }
                @if (edition() === categorie.identifiant) {
                  <form class="formulaire" novalidate (ngSubmit)="consignerLaRegle(categorie)">
                    <fieldset class="cases">
                      <legend>{{ t('ecran.conservation.duree-de-conservation') }}</legend>
                      <label class="case">
                        <input type="radio" name="mode" value="A_FIXER" [(ngModel)]="regle.mode" />
                        {{ t('ecran.conservation.a-fixer-rien-n-est-detruit') }}
                      </label>
                      <label class="case">
                        <input type="radio" name="mode" value="MOIS" [(ngModel)]="regle.mode" />
                        {{ t('ecran.conservation.duree-en-mois') }}
                      </label>
                      <label class="case">
                        <input type="radio" name="mode" value="PERMANENTE" [(ngModel)]="regle.mode" />
                        {{ t('ecran.conservation.conservation-permanente') }}
                      </label>
                    </fieldset>
                    @if (regle.mode === 'MOIS') {
                      <div class="champ">
                        <label for="regle-mois">{{ t('ecran.conservation.nombre-de-mois-1-a-1200') }}</label>
                        <input
                          id="regle-mois"
                          class="ts-champ__controle"
                          type="number"
                          name="mois"
                          min="1"
                          max="1200"
                          [(ngModel)]="regle.mois"
                        />
                      </div>
                    }
                    <div class="champ">
                      <label for="regle-depart">{{ t('ecran.conservation.point-de-depart') }}</label>
                      <select id="regle-depart" class="ts-champ__controle" name="depart" [(ngModel)]="regle.pointDeDepart">
                        <option value="">—</option>
                        @for (point of pointsAdmis(categorie); track point.code) {
                          <option [value]="point.code">{{ point.libelle }}</option>
                        }
                      </select>
                    </div>
                    @if (categorie.objet === 'DOSSIER_DE_L_USAGER') {
                      <div class="champ">
                        <label for="regle-echeance">{{ t('ecran.conservation.a-l-echeance') }}</label>
                        <select
                          id="regle-echeance"
                          class="ts-champ__controle"
                          name="echeance"
                          aria-describedby="regle-echeance-aide"
                          [(ngModel)]="regle.aLEcheance"
                        >
                          @for (action of actions(); track action.code) {
                            <option [value]="action.code">{{ action.libelle }}</option>
                          }
                        </select>
                        <p class="aide" id="regle-echeance-aide">
                          {{ t('ecran.conservation.archiver-scelle-le-dossier-dans-un-paquet') }}
                        </p>
                      </div>
                    }
                    <div class="champ">
                      <label for="regle-vigueur">{{ t('ecran.conservation.en-vigueur') }}</label>
                      <input id="regle-vigueur" class="ts-champ__controle" type="date" name="vigueur" [(ngModel)]="regle.enVigueurLe" />
                    </div>
                    <div class="champ">
                      <label for="regle-reference">{{ t('ecran.conservation.reference-de-l-approbation-du-calendrier') }}</label>
                      <input
                        id="regle-reference"
                        class="ts-champ__controle"
                        name="reference"
                        maxlength="300"
                        aria-describedby="regle-reference-aide"
                        [(ngModel)]="regle.reference"
                      />
                      <p class="aide" id="regle-reference-aide">
                        {{ t('ecran.conservation.numero-de-la-regle-au-calendrier-approuve') }}
                      </p>
                    </div>
                    @if (erreurRegle()) {
                      <p class="erreur" role="alert" [tsRefusDuServeur]="erreurRegle()">{{ erreurRegle() }}</p>
                    }
                    <div class="actions">
                      <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.conservation.consigner-la-version') }}</button>
                      <button type="button" class="ts-bouton ts-bouton--discret" (click)="edition.set(null)">{{ t('ecran.conservation.annuler') }}</button>
                    </div>
                  </form>
                }
                @if (categorie.versions.length > 0) {
                  <details class="traces">
                    <summary>{{ t('ecran.conservation.versions', { categorie: categorie.libelle, versions: categorie.versions.length }) }}</summary>
                    <ol class="historique">
                      @for (version of categorie.versions; track version.identifiant) {
                        <li>
                          <strong>{{ t('ecran.conservation.version', { version: version.version }) }}</strong>{{ t('ecran.conservation.en-vigueur-2', { enVigueurLe: version.enVigueurLe, dureeEnClair: version.dureeEnClair, pointDeDepartEnClair: version.pointDeDepartEnClair, referenceDApprobation: version.referenceDApprobation }) }}
                          @if (version.aLEcheance === 'ARCHIVER') {
                            · {{ version.aLEcheanceEnClair }}
                          }
                          {{ t('ecran.conservation.consignee', { consigneePar: version.consigneePar, consigneeA: (version.consigneeA | date: 'medium') }) }}
                        </li>
                      }
                    </ol>
                  </details>
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.conservation.aucune-categorie-de-conservation-completez') }}</li>
            }
          </ul>
        } @else {
          <p class="vide">{{ t('ecran.conservation.le-calendrier-n-a-pas-pu-etre-lu') }}</p>
        }
      </div>
    </section>

    @if (calendrier()?.archivage; as reglages) {
      <section class="ts-carte" aria-labelledby="titre-reglages-archivage">
        <div class="ts-carte__entete">
          <h2 id="titre-reglages-archivage">{{ t('ecran.conservation.reglages-d-archivage') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <dl class="reglages">
            <dt>{{ t('ecran.conservation.duree-de-l-archive') }}</dt>
            <dd>{{ reglages.dureeEnClair }}</dd>
            <dt>{{ t('ecran.conservation.lieu-d-archivage') }}</dt>
            <dd>{{ reglages.lieuEnClair }}</dd>
            @if (reglages.destination) {
              <dt>{{ t('ecran.conservation.destination') }}</dt>
              <dd>{{ reglages.destination }}</dd>
            }
          </dl>
          @if (reglages.completes) {
            <p class="aide">{{ t('ecran.conservation.archivage-admis') }}</p>
          } @else {
            <p class="ts-avis ts-avis--avertissement">{{ t('ecran.conservation.archivage-refuse-tant-que', { manques: reglages.manques.join('; ') }) }}</p>
          }
          <p class="aide">
            {{ t('ecran.conservation.reglages-fixes-a-l-ecran') }}
            <a routerLink="/parametres">{{ t('ecran.conservation.parametres-module-conservation') }}</a>
          </p>
        </div>
      </section>
    }

    <section class="ts-carte" aria-labelledby="titre-gels">
      <div class="ts-carte__entete">
        <h2 id="titre-gels">{{ t('ecran.conservation.gels') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="aide">
          {{ t('ecran.conservation.un-gel-suspend-toute-epuration-de-l-usager') }}
        </p>
        @if (peutGerer()) {
          <div class="entete-actions">
            <button type="button" class="ts-bouton" [attr.aria-expanded]="gelOuvert()" (click)="ouvrirLeGel()">
              {{ t('ecran.conservation.poser-un-gel') }}
            </button>
          </div>
          @if (gelOuvert()) {
            <form class="formulaire" novalidate (ngSubmit)="poserLeGel()">
              <fieldset class="cases">
                <legend>{{ t('ecran.conservation.ce-que-le-gel-vise') }}</legend>
                <label class="case">
                  <input type="radio" name="portee" value="USAGER" [(ngModel)]="gel.portee" />
                  {{ t('ecran.conservation.un-usager') }}
                </label>
                <label class="case">
                  <input type="radio" name="portee" value="CATEGORIE" [(ngModel)]="gel.portee" />
                  {{ t('ecran.conservation.une-categorie') }}
                </label>
              </fieldset>
              @if (gel.portee === 'USAGER') {
                <div class="champ">
                  <label for="gel-usager">{{ t('ecran.conservation.identifiant-de-l-usager') }}</label>
                  <input
                    id="gel-usager"
                    class="ts-champ__controle"
                    name="usager"
                    aria-describedby="gel-usager-aide"
                    [(ngModel)]="gel.usager"
                  />
                  <p class="aide" id="gel-usager-aide">{{ t('ecran.conservation.l-identifiant-affiche-a-la-fiche-de-l-usager') }}</p>
                </div>
              } @else {
                <div class="champ">
                  <label for="gel-categorie">{{ t('ecran.conservation.categorie') }}</label>
                  <select id="gel-categorie" class="ts-champ__controle" name="categorie" [(ngModel)]="gel.categorie">
                    <option value="">—</option>
                    @for (categorie of categories(); track categorie.identifiant) {
                      <option [value]="categorie.identifiant">{{ categorie.libelle }}</option>
                    }
                  </select>
                </div>
              }
              <div class="champ">
                <label for="gel-motif">{{ t('ecran.conservation.motif-du-gel') }}</label>
                <textarea id="gel-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="1000" [(ngModel)]="gel.motif"></textarea>
              </div>
              <div class="champ">
                <label for="gel-autorite">{{ t('ecran.conservation.autorite-qui-l-ordonne') }}</label>
                <input id="gel-autorite" class="ts-champ__controle" name="autorite" maxlength="300" [(ngModel)]="gel.autorite" />
              </div>
              @if (erreurGel()) {
                <p class="erreur" role="alert" [tsRefusDuServeur]="erreurGel()">{{ erreurGel() }}</p>
              }
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.conservation.poser-le-gel') }}</button>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="gelOuvert.set(false)">{{ t('ecran.conservation.annuler') }}</button>
              </div>
            </form>
          }
        }
        <ul class="liste">
          @for (unGel of gels(); track unGel.identifiant) {
            <li class="ligne" [class.ligne--attenuee]="!unGel.actif">
              <div class="ligne__principal">
                <h3 class="ligne__titre">
                  {{ cibleDuGel(unGel) }} — {{ t(unGel.actif ? 'ecran.conservation.actif' : 'ecran.conservation.leve') }}
                </h3>
                <p class="ligne__meta">
                  {{ t('ecran.conservation.pose-par-le-autorite', { posePar: unGel.posePar, poseA: (unGel.poseA | date: 'medium'), autorite: unGel.autorite }) }}
                </p>
                <p class="ligne__meta">{{ t('ecran.conservation.motif', { motif: unGel.motif }) }}</p>
                @if (unGel.levee; as levee) {
                  <p class="ligne__meta">
                    {{ t('ecran.conservation.leve-par-le-autorite-motif', { par: levee.par, a: (levee.a | date: 'medium'), autorite: levee.autorite, motif: levee.motif }) }}
                  </p>
                }
              </div>
              @if (unGel.actif && peutGerer()) {
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-expanded]="leveeOuverte() === unGel.identifiant"
                  [attr.aria-label]="t('ecran.conservation.lever-le-gel-visant', { cibleDuGel: cibleDuGel(unGel) })"
                  (click)="ouvrirLaLevee(unGel)"
                >
                  {{ t('ecran.conservation.lever') }}
                </button>
              }
              @if (leveeOuverte() === unGel.identifiant) {
                <form class="formulaire" novalidate (ngSubmit)="leverLeGel(unGel)">
                  <div class="champ">
                    <label for="levee-motif">{{ t('ecran.conservation.motif-de-la-levee') }}</label>
                    <textarea id="levee-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="1000" [(ngModel)]="formulaireLevee.motif"></textarea>
                  </div>
                  <div class="champ">
                    <label for="levee-autorite">{{ t('ecran.conservation.autorite-qui-la-decide') }}</label>
                    <input id="levee-autorite" class="ts-champ__controle" name="autorite" maxlength="300" [(ngModel)]="formulaireLevee.autorite" />
                  </div>
                  @if (erreurLevee()) {
                    <p class="erreur" role="alert" [tsRefusDuServeur]="erreurLevee()">{{ erreurLevee() }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.conservation.lever-le-gel') }}</button>
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="leveeOuverte.set(null)">{{ t('ecran.conservation.annuler') }}</button>
                  </div>
                </form>
              }
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.conservation.aucun-gel-n-a-ete-pose') }}</li>
          }
        </ul>
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-epurations">
      <div class="ts-carte__entete">
        <h2 id="titre-epurations">{{ t('ecran.conservation.epurations') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <p class="aide">
          {{ t('ecran.conservation.l-ordonnanceur-repere-chaque-jour') }}
        </p>
        @if (peutProposer()) {
          <div class="entete-actions">
            <button type="button" class="ts-bouton" (click)="proposer()">{{ t('ecran.conservation.proposer-une-epuration') }}</button>
          </div>
        }
        <ul class="liste">
          @for (resume of epurations(); track resume.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <h3 class="ligne__titre">
                  {{ t('ecran.conservation.proposee', { proposeeA: (resume.proposeeA | date: 'medium'), situationEnClair: resume.situationEnClair }) }}
                </h3>
                <p class="ligne__meta">
                  {{ t('ecran.conservation.par-element', { proposeePar: resume.proposeePar, elements: resume.elements }) }}
                  @if (resume.decideePar) {
                    {{ t('ecran.conservation.decidee', { decideePar: resume.decideePar, decideeA: (resume.decideeA | date: 'medium') }) }}
                  }
                </p>
                @if (resume.situation === 'APPROUVEE') {
                  <p class="ligne__meta">{{ bilan(resume) }}</p>
                }
              </div>
              <button
                type="button"
                class="ts-bouton"
                [attr.aria-pressed]="detail()?.identifiant === resume.identifiant"
                [attr.aria-label]="t('ecran.conservation.voir-le-detail-de-l-epuration-proposee', { proposeePar: resume.proposeePar })"
                (click)="voir(resume)"
              >
                {{ t('ecran.conservation.voir-le-detail') }}
              </button>
            </li>
          } @empty {
            <li class="vide">{{ t('ecran.conservation.aucune-epuration-n-a-ete-proposee') }}</li>
          }
        </ul>
      </div>
    </section>

    @if (detail(); as epuration) {
      <section class="ts-carte" aria-labelledby="titre-detail">
        <div class="ts-carte__entete">
          <h2 id="titre-detail" tabindex="-1">{{ t('ecran.conservation.epuration-proposee', { proposeePar: epuration.proposeePar, situationEnClair: epuration.situationEnClair }) }}</h2>
        </div>
        <div class="ts-carte__corps">
          <h3 class="ligne__titre">{{ t('ecran.conservation.ce-qui-est-echu') }}</h3>
          <ul class="liste">
            @for (element of epuration.elements; track element.rang) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ element.rang }}. {{ element.objetEnClair }}
                    @if (element.usager) {
                      {{ t('ecran.conservation.usager', { usager: element.usager }) }}
                    }
                  </p>
                  @if (element.aLEcheance === 'ARCHIVER') {
                    <p class="ligne__meta">
                      {{ t('ecran.conservation.echu-depuis-le-a-archiver-le-dossier-sera', { echeance: element.echeance }) }}
                    </p>
                  } @else if (element.objet === 'PIECES_JOINTES') {
                    <p class="ligne__meta">
                      {{ t('ecran.conservation.pieces-deposees-avant-le-piece-s-seules-ces', { echeance: element.echeance, volume: element.volume }) }}
                    </p>
                  } @else {
                    <p class="ligne__meta">{{ t('ecran.conservation.echu-depuis-le-volume', { echeance: element.echeance, volume: element.volume }) }}</p>
                  }
                  <p class="ligne__meta">{{ element.fondement }}</p>
                </div>
              </li>
            }
          </ul>

          @if (epuration.situation === 'EN_ATTENTE' && peutApprouver()) {
            <div class="ts-avis ts-avis--avertissement" role="note">
              {{ t('ecran.conservation.l-approbation-detruit-aussitot-de-facon') }}
            </div>
            <form class="formulaire" novalidate (ngSubmit)="approuver(epuration)">
              <label class="case">
                <input type="checkbox" name="compris" [(ngModel)]="decision.compris" />
                {{ t('ecran.conservation.je-comprends-que-cette-destruction') }}
              </label>
              <div class="champ">
                <label for="decision-motif">{{ t('ecran.conservation.motif-de-la-decision-obligatoire-pour-refuser') }}</label>
                <textarea id="decision-motif" class="ts-champ__controle" name="motif" rows="2" maxlength="1000" [(ngModel)]="decision.motif"></textarea>
              </div>
              @if (erreurDecision()) {
                <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDecision()">{{ erreurDecision() }}</p>
              }
              <div class="actions">
                <button type="submit" class="ts-bouton ts-bouton--danger">{{ t('ecran.conservation.approuver-et-detruire') }}</button>
                <button type="button" class="ts-bouton" (click)="refuser(epuration)">{{ t('ecran.conservation.refuser-l-epuration') }}</button>
              </div>
            </form>
          }

          @if (epuration.decision; as decidee) {
            <p class="ligne__meta">
              {{ t(decidee.approuvee ? 'ecran.conservation.approuvee' : 'ecran.conservation.refusee', { par: decidee.par, a: (decidee.a | date: 'medium') }) }}
              @if (decidee.motif) {
                {{ t('ecran.conservation.motif-2', { motif: decidee.motif }) }}
              }
            </p>
          }

          @if (epuration.rapport; as rapport) {
            <h3 class="ligne__titre">{{ t('ecran.conservation.rapport-d-execution') }}</h3>
            <p class="ligne__meta">
              {{ t('ecran.conservation.executee', { executeePar: rapport.executeePar, debut: (rapport.debut | date: 'medium'), fin: (rapport.fin | date: 'medium'), bilan: bilan(rapport) }) }}
            </p>
            <ul class="liste">
              @for (resultat of rapport.resultats; track resultat.rang) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ resultat.rang }}. {{ resultat.issueEnClair }}</p>
                    <p class="ligne__meta">{{ resultat.detail }}</p>
                    @if (resultat.instruction) {
                      <p class="ligne__meta">{{ t('ecran.conservation.instruction-de-destruction', { instruction: resultat.instruction }) }}</p>
                    }
                    @if ((resultat.volume ?? null) !== null) {
                      <p class="ligne__meta">{{ t('ecran.conservation.volume', { volume: resultat.volume }) }}</p>
                    }
                    @if (resultat.paquet; as paquet) {
                      <p class="ligne__meta">
                        {{ t(paquet.chiffre ? 'ecran.conservation.paquet-d-archive-chiffre-pour-la-cle' : 'ecran.conservation.paquet-d-archive-non-chiffre', { nomDuFichier: paquet.nomDuFichier, taille: taille(paquet.taille) }) }}
                      </p>
                      <p class="ligne__meta">{{ t('ecran.conservation.empreinte-sha-256', { empreinte: paquet.empreinte }) }}</p>
                    }
                    @if (resultat.effaces?.length) {
                      <p class="ligne__meta" [id]="'effaces-' + resultat.rang">{{ t('ecran.conservation.elements-effaces', { effaces: resultat.effaces?.length }) }}</p>
                      <ul class="effaces" [attr.aria-labelledby]="'effaces-' + resultat.rang">
                        @for (efface of resultat.effaces; track efface) {
                          <li class="ligne__meta">{{ t('ecran.conservation.piece-jointe', { efface }) }}</li>
                        }
                      </ul>
                    }
                  </div>
                </li>
              }
            </ul>
          }
        </div>
      </section>
    }

    @if (peutConsulterLesArchives()) {
      <section class="ts-carte" aria-labelledby="titre-archives">
        <div class="ts-carte__entete">
          <h2 id="titre-archives">{{ t('ecran.conservation.dossiers-archives') }}</h2>
        </div>
        <div class="ts-carte__corps">
          <p class="aide">
            {{ t('ecran.conservation.conservation-semi-active-un-dossier-archive') }}
          </p>
          <ul class="liste">
            @for (archive of archives(); track archive.usager) {
              <li class="ligne">
                <div class="ligne__principal">
                  <h3 class="ligne__titre">{{ archive.nomAffichage ?? t('ecran.conservation.usager-2', { usager: archive.usager }) }}</h3>
                  <p class="ligne__meta">
                    {{ t('ecran.conservation.archive', { archiveLe: (archive.archiveLe | date: 'medium'), archivePar: archive.archivePar, formatEnClair: archive.formatEnClair, taille: taille(archive.taille), chiffrePour: archive.chiffrePour ? t('ecran.conservation.chiffre-pour-la-cle', { chiffrePour: archive.chiffrePour }) : t('ecran.conservation.non-chiffre') }) }}
                  </p>
                  <p class="ligne__meta">{{ t('ecran.conservation.usager-empreinte-sha-256', { usager: archive.usager, empreinte: archive.empreinte }) }}</p>
                  <p class="ligne__meta">{{ archive.conservation?.enClair ?? t('ecran.conservation.archive-sans-conditions') }}</p>
                </div>
                <button
                  type="button"
                  class="ts-bouton"
                  [attr.aria-label]="t('ecran.conservation.telecharger-le-paquet-d-archive', { usager: (archive.nomAffichage ?? archive.usager) })"
                  (click)="telecharger(archive)"
                >
                  {{ t('ecran.conservation.telecharger-le-paquet') }}
                </button>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.conservation.aucun-dossier-n-est-archive') }}</li>
            }
          </ul>
        </div>
      </section>
    }
  `,
})
export class Conservation {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_CONSERVATION, ...LIBELLES_SERVICE_CONSERVATION });
  private readonly service = inject(ServiceConservation);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly calendrier = signal<CalendrierDeConservation | null>(null);
  protected readonly gels = signal<readonly VueGel[]>([]);
  protected readonly epurations = signal<readonly ResumeDEpuration[]>([]);
  protected readonly detail = signal<VueEpuration | null>(null);
  protected readonly archives = signal<readonly VueArchive[]>([]);
  protected readonly edition = signal<string | null>(null);
  protected readonly gelOuvert = signal(false);
  protected readonly leveeOuverte = signal<string | null>(null);
  protected readonly erreurRegle = signal<string | null>(null);
  protected readonly erreurGel = signal<string | null>(null);
  protected readonly erreurLevee = signal<string | null>(null);
  protected readonly erreurDecision = signal<string | null>(null);
  protected readonly annonce = signal('');

  protected readonly categories = computed(() => this.calendrier()?.categories ?? []);
  protected readonly actions = computed(() => this.calendrier()?.actionsALEcheance ?? []);
  protected readonly peutConsulterLesArchives = computed(() =>
    this.contexte.possedeLaPermission('conservation.archives.consulter', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly peutAdministrer = computed(() =>
    this.contexte.possedeLaPermission('conservation.calendrier.administrer', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly peutGerer = computed(() =>
    this.contexte.possedeLaPermission('conservation.gels.gerer', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly peutProposer = computed(() =>
    this.contexte.possedeLaPermission('conservation.epurations.proposer', 'ROLE_TS_ADMINISTRATION'),
  );
  protected readonly peutApprouver = computed(() =>
    this.contexte.possedeLaPermission('conservation.epurations.approuver', 'ROLE_TS_ADMINISTRATION'),
  );

  protected regle: {
    mode: ModeDeDuree;
    mois: number | null;
    pointDeDepart: string;
    enVigueurLe: string;
    reference: string;
    aLEcheance: ActionALEcheance;
  } = { mode: 'A_FIXER', mois: null, pointDeDepart: '', enVigueurLe: '', reference: '', aLEcheance: 'DETRUIRE' };
  protected gel: { portee: 'USAGER' | 'CATEGORIE'; usager: string; categorie: string; motif: string; autorite: string } =
    { portee: 'USAGER', usager: '', categorie: '', motif: '', autorite: '' };
  protected formulaireLevee = { motif: '', autorite: '' };
  protected decision = { compris: false, motif: '' };

  constructor() {
    void this.toutCharger();
  }

  protected effet(categorie: CategorieDeConservation): string {
    return effetDeLaRegle(categorie, this.t);
  }

  protected bilan(resume: { detruits: number; archives?: number; epargnes: number; echecs: number }): string {
    return bilanEnClair(resume, this.t);
  }

  protected taille(octets: number): string {
    return tailleEnClair(octets);
  }

  protected pointsAdmis(categorie: CategorieDeConservation) {
    const tous = this.calendrier()?.pointsDeDepart ?? [];
    return tous.filter((point) => categorie.pointsDeDepartAdmis.includes(point.code));
  }

  protected cibleDuGel(gel: VueGel): string {
    return gel.portee === 'USAGER' ? this.t('ecran.conservation.usager-2', { usager: gel.usager }) : this.t('ecran.conservation.categorie-2', { categorie: gel.categorieLibelle ?? gel.categorie });
  }

  protected ouvrirLaRegle(categorie: CategorieDeConservation): void {
    if (this.edition() === categorie.identifiant) {
      this.edition.set(null);
      return;
    }
    const enVigueur = categorie.enVigueur;
    this.regle = {
      mode: enVigueur?.permanente ? 'PERMANENTE' : enVigueur?.dureeMois ? 'MOIS' : 'A_FIXER',
      mois: enVigueur?.dureeMois ?? null,
      pointDeDepart: enVigueur?.pointDeDepart ?? categorie.pointsDeDepartAdmis[0] ?? '',
      enVigueurLe: this.calendrier()?.aujourdhui ?? '',
      reference: '',
      aLEcheance: enVigueur?.aLEcheance ?? 'DETRUIRE',
    };
    this.erreurRegle.set(null);
    this.edition.set(categorie.identifiant);
  }

  protected async consignerLaRegle(categorie: CategorieDeConservation): Promise<void> {
    const erreur = this.erreurDeLaRegle();
    this.erreurRegle.set(erreur);
    if (erreur) {
      return;
    }
    try {
      await this.service.consignerUneRegle({
        categorie: categorie.identifiant,
        dureeMois: this.regle.mode === 'MOIS' ? Number(this.regle.mois) : null,
        permanente: this.regle.mode === 'PERMANENTE',
        pointDeDepart: this.regle.pointDeDepart,
        enVigueurLe: this.regle.enVigueurLe,
        referenceDApprobation: this.regle.reference.trim(),
        aLEcheance: categorie.objet === 'DOSSIER_DE_L_USAGER' ? this.regle.aLEcheance : 'DETRUIRE',
      });
    } catch {
      // Le refus du serveur (journal sous 12 mois, date antérieure…) est présenté par l'intercepteur;
      // le formulaire reste ouvert pour corriger.
      return;
    }
    this.edition.set(null);
    this.signaler(this.t('ecran.conservation.nouvelle-version-consignee', { categorie: categorie.libelle }));
    await this.chargerLeCalendrier();
  }

  protected ouvrirLeGel(): void {
    this.gel = { portee: 'USAGER', usager: '', categorie: '', motif: '', autorite: '' };
    this.erreurGel.set(null);
    this.gelOuvert.set(!this.gelOuvert());
  }

  protected async poserLeGel(): Promise<void> {
    const erreur = this.erreurDuGel();
    this.erreurGel.set(erreur);
    if (erreur) {
      return;
    }
    const surUsager = this.gel.portee === 'USAGER';
    try {
      await this.service.poserUnGel({
        usager: surUsager ? this.gel.usager.trim() : null,
        categorie: surUsager ? null : this.gel.categorie,
        motif: this.gel.motif.trim(),
        autorite: this.gel.autorite.trim(),
      });
    } catch {
      return;
    }
    this.gelOuvert.set(false);
    this.signaler(this.t('ecran.conservation.gel-pose-toute-epuration-de-ce-qu-il-vise'));
    await this.chargerLesGels();
  }

  protected ouvrirLaLevee(gel: VueGel): void {
    this.formulaireLevee = { motif: '', autorite: '' };
    this.erreurLevee.set(null);
    this.leveeOuverte.set(this.leveeOuverte() === gel.identifiant ? null : gel.identifiant);
  }

  protected async leverLeGel(gel: VueGel): Promise<void> {
    const erreur = this.erreurMotifEtAutorite(this.formulaireLevee, this.t('ecran.conservation.de-la-levee'), this.t('ecran.conservation.la-levee'));
    this.erreurLevee.set(erreur);
    if (erreur) {
      return;
    }
    try {
      await this.service.leverUnGel(gel.identifiant, {
        motif: this.formulaireLevee.motif.trim(),
        autorite: this.formulaireLevee.autorite.trim(),
      });
    } catch {
      return;
    }
    this.leveeOuverte.set(null);
    this.signaler(this.t('ecran.conservation.gel-leve'));
    await this.chargerLesGels();
  }

  protected async proposer(): Promise<void> {
    try {
      const proposee = await this.service.proposer();
      this.afficher(proposee);
    } catch {
      // « Rien n'est échu » ou « une proposition attend déjà » : l'intercepteur le dit.
      return;
    }
    this.signaler(this.t('ecran.conservation.epuration-proposee-elle-attend-l-approbation'));
    await this.chargerLesEpurations();
  }

  protected async voir(resume: ResumeDEpuration): Promise<void> {
    try {
      this.afficher(await this.service.epuration(resume.identifiant));
    } catch {
      this.detail.set(null);
    }
  }

  protected async approuver(epuration: VueEpuration): Promise<void> {
    if (!this.decision.compris) {
      this.erreurDecision.set(this.t('ecran.conservation.cochez-je-comprends-que-cette-destruction'));
      return;
    }
    const executee = await this.decider(
      () => this.service.approuver(epuration.identifiant, this.decision.motif.trim() || null),
      this.t('ecran.conservation.epuration-approuvee-et-executee-le-rapport'),
    );
    if (executee) {
      await this.chargerLesArchives();
    }
  }

  protected async refuser(epuration: VueEpuration): Promise<void> {
    if (!this.decision.motif.trim()) {
      this.erreurDecision.set(this.t('ecran.conservation.indiquez-le-motif-du-refus'));
      return;
    }
    await this.decider(() => this.service.refuser(epuration.identifiant, this.decision.motif.trim()),
      this.t('ecran.conservation.epuration-refusee-rien-n-a-ete-detruit'));
  }

  /** Rend vrai si la décision a été prise : un refus du serveur garde la proposition affichée. */
  private async decider(geste: () => Promise<VueEpuration>, message: string): Promise<boolean> {
    this.erreurDecision.set(null);
    try {
      this.afficher(await geste());
    } catch {
      return false;
    }
    this.signaler(message);
    await this.chargerLesEpurations();
    return true;
  }

  /** Le paquet tel qu'il a été scellé, enregistré sous son nom (ADR-0092). */
  protected async telecharger(archive: VueArchive): Promise<void> {
    let paquet: Blob;
    try {
      paquet = await this.service.paquet(archive.usager);
    } catch {
      // Refus ou paquet altéré : l'intercepteur le dit.
      return;
    }
    const adresse = URL.createObjectURL(paquet);
    const lien = document.createElement('a');
    lien.href = adresse;
    lien.download = archive.nomDuFichier;
    lien.click();
    URL.revokeObjectURL(adresse);
    this.signaler(this.t('ecran.conservation.paquet-d-archive-telecharge', { nomDuFichier: archive.nomDuFichier }));
  }

  private afficher(epuration: VueEpuration): void {
    this.decision = { compris: false, motif: '' };
    this.erreurDecision.set(null);
    this.detail.set(epuration);
  }

  private erreurDeLaRegle(): string | null {
    const mois = Number(this.regle.mois);
    if (this.regle.mode === 'MOIS' && (!Number.isInteger(mois) || mois < 1 || mois > 1200)) {
      return this.t('ecran.conservation.indiquez-une-duree-entiere-de-1-a-1200-mois');
    }
    if (!this.regle.pointDeDepart) {
      return this.t('ecran.conservation.choisissez-le-point-de-depart-de-la-duree');
    }
    if (!this.regle.enVigueurLe) {
      return this.t('ecran.conservation.indiquez-la-date-d-entree-en-vigueur');
    }
    if (!this.regle.reference.trim()) {
      return this.t('ecran.conservation.indiquez-la-reference-de-l-approbation');
    }
    return null;
  }

  private erreurDuGel(): string | null {
    if (this.gel.portee === 'USAGER' && !IDENTIFIANT.test(this.gel.usager.trim())) {
      return this.t('ecran.conservation.indiquez-l-identifiant-de-l-usager-tel-qu-il');
    }
    if (this.gel.portee === 'CATEGORIE' && !this.gel.categorie) {
      return this.t('ecran.conservation.choisissez-la-categorie-a-geler');
    }
    return this.erreurMotifEtAutorite(this.gel, this.t('ecran.conservation.du-gel'), this.t('ecran.conservation.le-gel'));
  }

  private erreurMotifEtAutorite(saisie: { motif: string; autorite: string }, de: string, quoi: string): string | null {
    if (!saisie.motif.trim()) {
      return this.t('ecran.conservation.indiquez-le-motif', { de });
    }
    if (!saisie.autorite.trim()) {
      return this.t('ecran.conservation.indiquez-l-autorite-qui-ordonne', { quoi });
    }
    return null;
  }

  private signaler(message: string): void {
    this.notifications.succes(message);
    this.annonce.set(message);
  }

  private async toutCharger(): Promise<void> {
    await Promise.all([this.chargerLeCalendrier(), this.chargerLesGels(), this.chargerLesEpurations(),
      this.chargerLesArchives()]);
  }

  private async chargerLeCalendrier(): Promise<void> {
    try {
      this.calendrier.set(await this.service.calendrier());
    } catch {
      this.calendrier.set(null);
    }
  }

  private async chargerLesGels(): Promise<void> {
    try {
      this.gels.set(await this.service.gels());
    } catch {
      this.gels.set([]);
    }
  }

  private async chargerLesArchives(): Promise<void> {
    if (!this.peutConsulterLesArchives()) {
      return;
    }
    try {
      this.archives.set(await this.service.archives());
    } catch {
      this.archives.set([]);
    }
  }

  private async chargerLesEpurations(): Promise<void> {
    try {
      this.epurations.set(await this.service.epurations());
    } catch {
      this.epurations.set([]);
    }
  }
}
