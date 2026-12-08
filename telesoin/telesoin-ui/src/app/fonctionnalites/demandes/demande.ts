import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  effect,
  inject,
  input,
  signal,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { SaisieDansLeFlux } from '../../partage/saisie-dans-le-flux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Choix, Equipe } from '../organisation/service-organisation';
import {
  DetailDeDemande,
  Orientation,
  PREFIXE_PARTENAIRE,
  PRIORITE,
  PartenaireDestinataire,
  ServiceDemandes,
  TransitionOfferte,
  delaiEnClair,
  destinataireEnClair,
  natureEnClair,
} from './service-demandes';
import { STYLES_DES_DEMANDES } from './styles-demandes';
import { LIBELLES_DEMANDE } from './libelles-demande';
import { LIBELLES_SERVICE_DEMANDES } from './libelles-service-demandes';
import { HistoriqueDesEchanges } from '../partenaires/historique-des-echanges';
import { Pagination } from '../../partage/pagination';
import { PaginationLocale } from '../../partage/pagination-locale';

/** Le geste dont le formulaire est ouvert; un seul à la fois, dans le flux de la page. */
type Geste =
  | { readonly nature: 'transition'; readonly transition: TransitionOfferte }
  | { readonly nature: 'assignation' | 'priorite' | 'echeance' | 'completude' | 'intervention' | 'orientation' }
  | { readonly nature: 'reponse'; readonly orientation: Orientation; readonly statut: 'ACCEPTEE' | 'REFUSEE' | 'RETIREE' };

type NatureSimple = Exclude<Geste['nature'], 'transition' | 'reponse'>;

/** La transition que la barre propose en premier, en bouton principal (maquette E03 ③). */
const TRANSITION_PRINCIPALE = 'PRENDRE_EN_CHARGE';

/** Les dernières lignes de l'historique montrées d'emblée; « Voir tout l'historique » déplie le reste. */
const LIGNES_RECENTES = 3;

/** Le titre du panneau de chaque geste simple, et celui de son bouton. */
const TITRES_DES_GESTES: Readonly<Record<NatureSimple, keyof typeof LIBELLES_DEMANDE>> = {
  assignation: 'ecran.demande.assigner',
  priorite: 'ecran.demande.changer-la-priorite',
  echeance: 'ecran.demande.echeance',
  completude: 'ecran.demande.elements-manquants',
  intervention: 'ecran.demande.premiere-intervention',
  orientation: 'ecran.demande.orienter',
};

/**
 * Une demande de services et son traitement (critères 2.2 à 2.6 du Devis, ADR-0029; US-574, maquette E03) : les
 * gestes du cycle de vie de l'établissement, l'assignation, la priorité, l'échéance, la complétude, la première
 * intervention, l'orientation vers une équipe ou un partenaire et l'inscription en liste d'attente; les jalons et
 * délais, les orientations et l'historique, en ajout seul.
 *
 * <p>Le geste choisi s'ouvre <strong>dans le flux</strong> — à droite de la demande à partir de 1024 px, juste sous
 * la barre des gestes en deçà —, jamais en fenêtre superposée; le focus va à son titre, et « Annuler » le rend au
 * bouton qui l'avait ouvert. « Autres gestes » déplie, sous la barre, les transitions restantes que le cycle de vie
 * offre à la personne : le contenu est poussé, rien n'est recouvert.
 *
 * <p>L'écran ne propose que ce que le serveur offre et lui laisse la décision : un motif manquant, une personne hors
 * de l'équipe sont refusés là, et le refus est affiché par l'intercepteur, la saisie conservée.
 */
@Component({
  selector: 'ts-demande',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [Pagination, AnnonceDuRefus, DateRegionale, FormsModule, HistoriqueDesEchanges, RouterLink, SaisieDansLeFlux],
  styles: [
    STYLES_DES_DEMANDES,
    `
      /* Le cadre du tableau se joint au clavier : un contrôle de plus, qui ne doit pas toucher le bouton suivant. */
      .historique__bascule {
        margin-top: var(--ts-espace-2);
      }

      .fil ol {
        display: flex;
        flex-wrap: wrap;
        gap: var(--ts-espace-1);
        margin: 0 0 var(--ts-espace-2);
        padding: 0;
        list-style: none;
        font-size: var(--ts-taille-s);
      }

      .fil li + li::before {
        content: '›';
        margin-right: var(--ts-espace-1);
        color: var(--ts-texte-attenue);
      }

      .fil a {
        display: inline-flex;
        align-items: center;
        min-height: var(--ts-cible-min);
      }

      .fil [aria-current] {
        display: inline-flex;
        align-items: center;
        min-height: var(--ts-cible-min);
        overflow-wrap: anywhere;
      }

      /* Le nom, l'objet et les pastilles viennent du dossier : un mot sans espace ne doit pas élargir la page. */
      .ts-entete-page__titre {
        min-width: 0;
        overflow-wrap: anywhere;
      }

      .pastilles .ts-badge {
        white-space: normal;
        overflow-wrap: anywhere;
      }

      /* Trois colonnes courtes : partagées à parts égales, elles passent à la ligne plutôt que d'élargir la page. */
      .jalons {
        table-layout: fixed;
        width: 100%;
      }

      .jalons th,
      .jalons td {
        white-space: normal;
        overflow-wrap: anywhere;
      }

      .pastilles {
        display: flex;
        flex-wrap: wrap;
        gap: var(--ts-espace-2);
        margin: var(--ts-espace-2) 0 0;
        padding: 0;
        list-style: none;
      }

      .demande {
        display: grid;
        grid-template-columns: minmax(0, 1fr);
        gap: var(--ts-espace-5);
        align-items: start;
        margin-top: var(--ts-espace-4);
      }

      .demande > * {
        min-width: 0;
      }

      .demande .ts-carte + .ts-carte {
        margin-top: 0;
      }

      .colonne {
        display: flex;
        flex-direction: column;
        gap: var(--ts-espace-5);
        min-width: 0;
      }

      .titre-du-geste:focus {
        outline: 2px solid var(--ts-accent);
        outline-offset: 2px;
      }

      .autres-gestes {
        display: flex;
        flex-wrap: wrap;
        gap: var(--ts-espace-2);
        margin: var(--ts-espace-3) 0 0;
        padding: var(--ts-espace-3);
        list-style: none;
        border: 1px solid var(--ts-bordure);
        border-radius: var(--ts-rayon-m);
        background: var(--ts-surface-attenuee);
      }

      @media (min-width: 64rem) {
        .demande {
          grid-template-columns: minmax(0, 3fr) minmax(0, 2fr);
          grid-template-areas:
            'barre barre'
            'gauche panneau'
            'gauche droite';
          grid-template-rows: auto auto 1fr;
        }

        .barre-des-gestes {
          grid-area: barre;
        }

        .panneau-du-geste {
          grid-area: panneau;
        }

        .colonne--gauche {
          grid-area: gauche;
        }

        .colonne--droite {
          grid-area: droite;
        }
      }

      @media (max-width: 37.5rem) {
        .barre-des-gestes .actions .ts-bouton,
        .autres-gestes li,
        .autres-gestes .ts-bouton {
          width: 100%;
        }
      }
    `,
  ],
  template: `
    <nav class="fil" [attr.aria-label]="t('ecran.demande.fil-d-ariane')">
      <ol>
        <li><a routerLink="/demandes">{{ t('ecran.demande.demandes-de-services') }}</a></li>
        @if (detail(); as vue) {
          <li>
            <span aria-current="page">{{ t('ecran.demande.page-courante', { nomUsager: vue.demande.nomUsager, service: vue.demande.service.libelle }) }}</span>
          </li>
        }
      </ol>
    </nav>
    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    @if (detail(); as vue) {
      <header class="ts-entete-page">
        <div class="ts-entete-page__titre">
          <h1 tabindex="-1" id="titre-de-la-demande">{{ t('ecran.demande.demande', { nomUsager: vue.demande.nomUsager }) }}</h1>
          <p class="ts-entete-page__precision">{{ vue.demande.objet }}</p>
          <ul class="pastilles" [attr.aria-label]="t('ecran.demande.pastilles')">
            @if (vue.demande.urgente) {
              <li class="ts-badge ts-badge--urgente">{{ t('ecran.demande.pastille-urgente', { priorite: vue.demande.priorite.libelle }) }}</li>
            } @else {
              <li class="ts-badge ts-badge--neutre">{{ t('ecran.demande.pastille-priorite', { priorite: vue.demande.priorite.libelle }) }}</li>
            }
            <li class="ts-badge ts-badge--information">{{ vue.demande.libelleEtat }}</li>
            <li class="ts-badge ts-badge--neutre">{{ assignation() }}</li>
            @if (vue.demande.echue) {
              <li class="ts-badge ts-badge--vigilance">{{ t('ecran.demande.echue') }}</li>
            }
          </ul>
        </div>
      </header>

      <div class="demande">
        @if (peutTraiter()) {
          <section class="ts-carte barre-des-gestes" aria-labelledby="titre-gestes">
            <div class="ts-carte__entete">
              <h2 id="titre-gestes">{{ t('ecran.demande.traiter-la-demande') }}</h2>
            </div>
            <div class="ts-carte__corps">
              <div class="actions" role="toolbar" [attr.aria-label]="t('ecran.demande.traiter-la-demande')">
                @if (transitionPrincipale(); as principale) {
                  <button type="button" class="ts-bouton ts-bouton--principal" [attr.aria-expanded]="estOuvert('transition', principale.code)"
                          aria-controls="panneau-du-geste" (click)="ouvrir({ nature: 'transition', transition: principale }, $event)">{{ principale.libelle }}</button>
                }
                <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('assignation')" aria-controls="panneau-du-geste"
                        (click)="ouvrir({ nature: 'assignation' }, $event)">{{ t('ecran.demande.assigner') }}</button>
                <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('priorite')" aria-controls="panneau-du-geste"
                        (click)="ouvrir({ nature: 'priorite' }, $event)">{{ t('ecran.demande.changer-la-priorite') }}</button>
                @if (peutOrienter()) {
                  <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('orientation')" aria-controls="panneau-du-geste"
                          (click)="ouvrir({ nature: 'orientation' }, $event)">{{ t('ecran.demande.orienter') }}</button>
                }
                @if (peutInscrire()) {
                  <button type="button" class="ts-bouton" (click)="inscrire()">{{ t('ecran.demande.inscrire-en-liste-d-attente') }}</button>
                }
                <button type="button" class="ts-bouton" [attr.aria-expanded]="autresOuverts()" aria-controls="autres-gestes"
                        (click)="autresOuverts.set(!autresOuverts())">{{ t('ecran.demande.autres-gestes') }}</button>
              </div>
              @if (autresOuverts()) {
                <ul class="autres-gestes" id="autres-gestes" [attr.aria-label]="t('ecran.demande.autres-gestes')">
                  @for (transition of autresTransitions(); track transition.code) {
                    <li>
                      <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('transition', transition.code)" aria-controls="panneau-du-geste"
                              (click)="ouvrir({ nature: 'transition', transition }, $event)">{{ transition.libelle }}</button>
                    </li>
                  }
                  <li>
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('echeance')" aria-controls="panneau-du-geste"
                            (click)="ouvrir({ nature: 'echeance' }, $event)">{{ t('ecran.demande.echeance') }}</button>
                  </li>
                  <li>
                    <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('completude')" aria-controls="panneau-du-geste"
                            (click)="ouvrir({ nature: 'completude' }, $event)">{{ t('ecran.demande.elements-manquants') }}</button>
                  </li>
                  @if (!vue.demande.premiereInterventionA) {
                    <li>
                      <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert('intervention')" aria-controls="panneau-du-geste"
                              (click)="ouvrir({ nature: 'intervention' }, $event)">{{ t('ecran.demande.premiere-intervention') }}</button>
                    </li>
                  }
                </ul>
              }
            </div>
          </section>
        }

        <div id="panneau-du-geste" class="panneau-du-geste">
          @if (gesteSurLaDemande(); as ouvert) {
            <section class="ts-carte" aria-labelledby="titre-du-geste">
              <div class="ts-carte__entete">
                <h2 id="titre-du-geste" class="titre-du-geste" tabindex="-1">{{ titreDuGeste(ouvert) }}</h2>
              </div>
              <div class="ts-carte__corps">
                @if (gesteEnAttente()) {
                  <ts-saisie-dans-le-flux
                    identifiant="quitter-le-geste"
                    [titre]="t('ecran.demande.quitter-ce-geste')"
                    [confirmer]="t('ecran.demande.quitter-le-geste')"
                    [annuler]="t('ecran.demande.poursuivre-la-saisie')"
                    [destructif]="true"
                    [origine]="origineEnAttente"
                    (confirme)="quitterLeGeste()"
                    (annule)="gesteEnAttente.set(null)"
                  />
                }
                <form class="formulaire" (ngSubmit)="confirmer(ouvert)">
                  @switch (ouvert.nature) {
                    @case ('assignation') {
                      <div class="champ">
                        <label for="geste-intervenant">{{ t('ecran.demande.intervenant-de-l-equipe') }}</label>
                        <select id="geste-intervenant" class="ts-champ__controle" name="intervenant" [(ngModel)]="valeur">
                          <option value="">{{ t('ecran.demande.rendre-a-l-equipe') }}</option>
                          @for (membre of membres(); track membre) {
                            <option [value]="membre">{{ membre }}</option>
                          }
                        </select>
                      </div>
                    }
                    @case ('priorite') {
                      <div class="champ">
                        <label for="geste-priorite">{{ t('ecran.demande.nouvelle-priorite') }}</label>
                        <select id="geste-priorite" class="ts-champ__controle" name="priorite" [(ngModel)]="valeur" required>
                          <option value=""></option>
                          @for (priorite of priorites(); track priorite.id) {
                            <option [value]="priorite.id">{{ priorite.libelle }}</option>
                          }
                        </select>
                      </div>
                    }
                    @case ('echeance') {
                      <div class="champ">
                        <label for="geste-echeance">{{ t('ecran.demande.nouvelle-echeance-vide-aucune') }}</label>
                        <input id="geste-echeance" type="datetime-local" class="ts-champ__controle" name="echeance" [(ngModel)]="valeur" />
                      </div>
                    }
                    @case ('completude') {
                      <div class="champ">
                        <label for="geste-manquants">{{ t('ecran.demande.elements-manquants-vide-la-demande') }}</label>
                        <textarea id="geste-manquants" class="ts-champ__controle" name="manquants" maxlength="1000" [(ngModel)]="valeur"></textarea>
                      </div>
                    }
                    @case ('intervention') {
                      <div class="champ">
                        <label for="geste-intervention">{{ t('ecran.demande.date-et-heure-de-la-premiere-intervention') }}</label>
                        <input id="geste-intervention" type="datetime-local" class="ts-champ__controle" name="intervention" [(ngModel)]="valeur" required />
                      </div>
                    }
                    @case ('orientation') {
                      <div class="champ">
                        <label for="geste-equipe">{{ t('ecran.demande.equipe-destinataire-ou-partenaire-du-reseau') }}</label>
                        <select id="geste-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="valeur" required>
                          <option value=""></option>
                          <optgroup [attr.label]="t('ecran.demande.equipes')">
                            @for (equipe of autresEquipes(); track equipe.identifiant) {
                              <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                            }
                          </optgroup>
                          @if (partenaires().length > 0) {
                            <optgroup [attr.label]="t('ecran.demande.partenaires-du-reseau')">
                              @for (partenaire of partenaires(); track partenaire.identifiant) {
                                <option [value]="prefixePartenaire + partenaire.identifiant">{{ partenaire.nom }}</option>
                              }
                            </optgroup>
                          }
                        </select>
                      </div>
                    }
                  }
                  @if (demandeUnMotif(ouvert)) {
                    <div class="champ">
                      <label for="geste-motif">{{ libelleDuMotif(ouvert) }}</label>
                      <input id="geste-motif" class="ts-champ__controle" name="motif" maxlength="512" [(ngModel)]="motif" [required]="motifExige(ouvert)" />
                    </div>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.demande.confirmer') }}</button>
                    <button type="button" class="ts-bouton ts-bouton--discret" (click)="annuler()">{{ t('ecran.demande.annuler') }}</button>
                  </div>
                </form>
              </div>
            </section>
          }
        </div>

        <div class="colonne colonne--gauche">
          <section class="ts-carte" aria-labelledby="titre-demande">
            <div class="ts-carte__entete">
              <h2 id="titre-demande">{{ t('ecran.demande.la-demande') }}</h2>
            </div>
            <div class="ts-carte__corps">
              <dl class="proprietes">
                <div><dt>{{ t('ecran.demande.service') }}</dt><dd>{{ vue.demande.service.libelle }}</dd></div>
                <div><dt>{{ t('ecran.demande.priorite') }}</dt><dd>{{ vue.demande.priorite.libelle }}{{ vue.demande.urgente ? ' ' + t('ecran.demande.urgente') : '' }}</dd></div>
                <div><dt>{{ t('ecran.demande.provenance') }}</dt><dd>{{ vue.demande.provenance.libelle }}</dd></div>
                <div><dt>{{ t('ecran.demande.programme') }}</dt><dd>{{ vue.demande.programme?.libelle ?? t('ecran.demande.non-precise') }}</dd></div>
                <div><dt>{{ t('ecran.demande.territoire') }}</dt><dd>{{ vue.demande.territoire ?? t('ecran.demande.non-rattachee') }}</dd></div>
                <div><dt>{{ t('ecran.demande.equipe') }}</dt><dd>{{ vue.demande.equipe.libelle }}</dd></div>
                <div><dt>{{ t('ecran.demande.intervenant') }}</dt><dd>{{ vue.demande.intervenant ?? t('ecran.demande.non-assignee') }}</dd></div>
                <div>
                  <dt>{{ t('ecran.demande.echeance') }}</dt>
                  <dd>
                    {{ vue.demande.echeance ? (vue.demande.echeance | date: 'short') : t('ecran.demande.aucune') }}
                    @if (vue.demande.echue) {
                      <span class="signal">{{ t('ecran.demande.echue') }}</span>
                    }
                  </dd>
                </div>
                <div><dt>{{ t('ecran.demande.elements-manquants') }}</dt><dd>{{ vue.demande.elementsManquants ?? t('ecran.demande.aucun-la-demande-est-complete') }}</dd></div>
              </dl>
            </div>
          </section>

          <section class="ts-carte" aria-labelledby="titre-delais">
            <div class="ts-carte__entete">
              <h2 id="titre-delais">{{ t('ecran.demande.jalons-et-delais') }}</h2>
            </div>
            <div class="ts-carte__corps">
              <table class="ts-tableau jalons">
                <caption class="ts-lecteur-ecran">{{ t('ecran.demande.jalons-et-delais') }}</caption>
                <thead>
                  <tr>
                    <th scope="col">{{ t('ecran.demande.jalon') }}</th>
                    <th scope="col">{{ t('ecran.demande.date') }}</th>
                    <th scope="col">{{ t('ecran.demande.delai') }}</th>
                  </tr>
                </thead>
                <tbody>
                  <tr>
                    <th scope="row">{{ t('ecran.demande.reception') }}</th>
                    <td>{{ vue.jalons.reception | date: 'short' }}</td>
                    <td>{{ delai(0) }}</td>
                  </tr>
                  <tr>
                    <th scope="row">{{ t('ecran.demande.premiere-assignation') }}</th>
                    <td>{{ vue.jalons.assignation ? (vue.jalons.assignation | date: 'short') : t('ecran.demande.aucune') }}</td>
                    <td>{{ delai(vue.jalons.minutesAvantAssignation) }}</td>
                  </tr>
                  <tr>
                    <th scope="row">{{ t('ecran.demande.premiere-intervention') }}</th>
                    <td>{{ vue.jalons.premiereIntervention ? (vue.jalons.premiereIntervention | date: 'short') : t('ecran.demande.aucune') }}</td>
                    <td>{{ delai(vue.jalons.minutesAvantPremiereIntervention) }}</td>
                  </tr>
                  <tr>
                    <th scope="row">{{ t('ecran.demande.prise-en-charge') }}</th>
                    <td>{{ vue.jalons.priseEnCharge ? (vue.jalons.priseEnCharge | date: 'short') : t('ecran.demande.aucune') }}</td>
                    <td>{{ delai(vue.jalons.minutesAvantPriseEnCharge) }}</td>
                  </tr>
                </tbody>
              </table>
            </div>
          </section>
        </div>

        <div class="colonne colonne--droite">
          <section class="ts-carte" aria-labelledby="titre-orientations-demande">
            <div class="ts-carte__entete">
              <h2 id="titre-orientations-demande">{{ t('ecran.demande.orientations') }}</h2>
            </div>
            <div class="ts-carte__corps">
              <ul class="liste">
                @for (orientation of orientations(); track orientation.identifiant) {
                  <li class="ligne">
                    <div class="ligne__principal">
                      <p class="ligne__titre">{{ t('ecran.demande.vers', { libelleStatut: orientation.libelleStatut, versQui: versQui(orientation) }) }}</p>
                      <p class="ligne__meta">
                        {{ t('ecran.demande.par', { proposeePar: orientation.proposeePar, proposeeA: (orientation.proposeeA | date: 'short'), motif: orientation.motif }) }}
                      </p>
                      @if (orientation.reponduePar) {
                        <p class="ligne__meta">
                          {{ t('ecran.demande.reponse', { reponduePar: orientation.reponduePar, reponduA: (orientation.reponduA | date: 'short'), motifDeReponse: orientation.motifDeReponse ? ' : ' + orientation.motifDeReponse : '' }) }}
                        </p>
                      }
                      @if (orientation.commentaires.length > 0) {
                        <ul class="commentaires" [attr.aria-label]="t('ecran.demande.commentaires-sur-l-orientation-vers', { versQui: versQui(orientation) })">
                          @for (commentaire of orientation.commentaires; track $index) {
                            <li>{{ t('ecran.demande.commentaire-de', { auteur: commentaire.auteur, ecritA: (commentaire.ecritA | date: 'short'), texte: commentaire.texte }) }}</li>
                          }
                        </ul>
                      }
                      @if (peutOrienter()) {
                        <form class="barre" (ngSubmit)="commenter(orientation)">
                          <div class="champ">
                            <label [for]="'commentaire-' + orientation.identifiant">{{ t('ecran.demande.commentaire') }}</label>
                            <input [id]="'commentaire-' + orientation.identifiant" class="ts-champ__controle" name="commentaire"
                                   maxlength="1000" [(ngModel)]="commentaires[orientation.identifiant]" />
                          </div>
                          <button type="submit" class="ts-bouton">{{ t('ecran.demande.commenter') }}</button>
                        </form>
                      }
                    </div>
                    <div class="actions">
                      @if (orientation.peutRepondre) {
                        <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.demande.accepter-l-orientation-vers', { versQui: versQui(orientation) })"
                                (click)="ouvrir({ nature: 'reponse', orientation, statut: 'ACCEPTEE' }, $event)">{{ t('ecran.demande.accepter') }}</button>
                        <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.demande.refuser-l-orientation-vers', { versQui: versQui(orientation) })"
                                (click)="ouvrir({ nature: 'reponse', orientation, statut: 'REFUSEE' }, $event)">{{ t('ecran.demande.refuser') }}</button>
                      }
                      @if (orientation.peutRetirer) {
                        <button type="button" class="ts-bouton" [attr.aria-label]="t('ecran.demande.retirer-l-orientation-vers', { versQui: versQui(orientation) })"
                                (click)="ouvrir({ nature: 'reponse', orientation, statut: 'RETIREE' }, $event)">{{ t('ecran.demande.retirer') }}</button>
                      }
                    </div>
                    @if (reponseA(orientation); as ouvert) {
                      @if (gesteEnAttente()) {
                        <ts-saisie-dans-le-flux
                          identifiant="quitter-le-geste"
                          [titre]="t('ecran.demande.quitter-ce-geste')"
                          [confirmer]="t('ecran.demande.quitter-le-geste')"
                          [annuler]="t('ecran.demande.poursuivre-la-saisie')"
                          [destructif]="true"
                          [origine]="origineEnAttente"
                          (confirme)="quitterLeGeste()"
                          (annule)="gesteEnAttente.set(null)"
                        />
                      }
                      <form class="formulaire" (ngSubmit)="confirmer(ouvert)">
                        <p class="aide">{{ t('ecran.demande.l-orientation-vers', { libelleReponse: libelleReponse(ouvert.statut), versQui: versQui(orientation) }) }}</p>
                        <div class="champ">
                          <label [for]="'reponse-motif-' + orientation.identifiant">{{ t('ecran.demande.motif') }}</label>
                          <input [id]="'reponse-motif-' + orientation.identifiant" class="ts-champ__controle" name="motif"
                                 maxlength="512" [(ngModel)]="motif" />
                        </div>
                        <div class="actions">
                          <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.demande.confirmer-la-reponse') }}</button>
                          <button type="button" class="ts-bouton ts-bouton--discret" (click)="annuler()">{{ t('ecran.demande.annuler') }}</button>
                        </div>
                      </form>
                    }
                  </li>
                } @empty {
                  <li class="vide">{{ t('ecran.demande.cette-demande-n-a-pas-ete-orientee') }}</li>
                }
              </ul>
            </div>
          </section>

          @if (orienteeVersUnPartenaire()) {
            <ts-historique-des-echanges [demande]="identifiant()" />
          }

          <section class="ts-carte" aria-labelledby="titre-historique">
            <div class="ts-carte__entete">
              <h2 id="titre-historique">{{ t('ecran.demande.historique') }}</h2>
            </div>
            <div class="ts-carte__corps">
              <p class="aide">{{ t('ecran.demande.chaque-geste-dans-l-ordre-l-historique') }}</p>
              <!-- Le cadre défile sur un écran étroit : il se joint au clavier, nommé par la légende du tableau (WCAG 2.1.1). -->
              <div class="ts-tableau-cadre" tabindex="0" role="region" [attr.aria-label]="t('ecran.demande.historique-de-la-demande')">
                <table class="ts-tableau">
                  <caption class="ts-lecteur-ecran">{{ t('ecran.demande.historique-de-la-demande') }}</caption>
                  <thead>
                    <tr>
                      <th scope="col">{{ t('ecran.demande.date') }}</th>
                      <th scope="col">{{ t('ecran.demande.geste') }}</th>
                      <th scope="col">{{ t('ecran.demande.etat') }}</th>
                      <th scope="col">{{ t('ecran.demande.avant') }}</th>
                      <th scope="col">{{ t('ecran.demande.apres') }}</th>
                      <th scope="col">{{ t('ecran.demande.motif') }}</th>
                      <th scope="col">{{ t('ecran.demande.par-2') }}</th>
                    </tr>
                  </thead>
                  <tbody>
                    @for (evenement of pagesDeLHistorique.elements(); track $index) {
                      <tr>
                        <td>{{ evenement.survenueA | date: 'short' }}</td>
                        <td>{{ nature(evenement) }}</td>
                        <td>{{ evenement.libelleEtat }}</td>
                        <td>{{ evenement.avant ?? t('ecran.demande.sans-valeur') }}</td>
                        <td>{{ evenement.apres ?? t('ecran.demande.sans-valeur') }}</td>
                        <td>{{ evenement.motif ?? t('ecran.demande.sans-valeur') }}</td>
                        <td>{{ evenement.auteur }}</td>
                      </tr>
                    }
                  </tbody>
                </table>
              </div>
              <ts-pagination [pagination]="pagesDeLHistorique" [objet]="t('ecran.demande.historique-de-la-demande')" />
              @if (vue.historique.length > lignesRecentes) {
                <button type="button" class="ts-bouton ts-bouton--discret historique__bascule" [attr.aria-expanded]="historiqueComplet()"
                        (click)="historiqueComplet.set(!historiqueComplet())">
                  {{ historiqueComplet() ? t('ecran.demande.voir-les-dernieres-lignes') : t('ecran.demande.voir-tout-l-historique', { nombre: vue.historique.length }) }}
                </button>
              }
            </div>
          </section>

          <section class="ts-carte" aria-labelledby="titre-plans-issus">
            <div class="ts-carte__entete">
              <h2 id="titre-plans-issus">{{ t('ecran.demande.plans-d-intervention-issus') }}</h2>
            </div>
            <div class="ts-carte__corps">
              @if (vue.plans?.length) {
                <ul class="plans-issus">
                  @for (plan of vue.plans; track plan.identifiant) {
                    <li>
                      <a [routerLink]="['/usagers', plan.usager, 'plans']" [queryParams]="{ plan: plan.identifiant }">{{ t('ecran.demande.plan-issu', { type: plan.type, titre: plan.titre }) }}</a>
                    </li>
                  }
                </ul>
              } @else {
                <p class="vide">{{ t('ecran.demande.aucun-plan-issu') }}</p>
              }
            </div>
          </section>
        </div>
      </div>
    } @else if (refus()) {
      <p class="vide" [tsRefusDuServeur]="refus()">{{ refus() }}</p>
      <p><a routerLink="/demandes">{{ t('ecran.demande.retour-a-la-file') }}</a></p>
    } @else {
      <div class="ts-squelette" aria-hidden="true"></div>
    }
  `,
})
export class DemandeDeServices {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_DEMANDE, ...LIBELLES_SERVICE_DEMANDES });
  protected readonly pagesDeLHistorique = new PaginationLocale(() => this.historiqueAffiche());
  private readonly service = inject(ServiceDemandes);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);
  private readonly injecteur = inject(Injector);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  /** Identifiant de la demande, tiré de l'adresse. */
  readonly identifiant = input.required<string>();

  protected readonly detail = signal<DetailDeDemande | null>(null);
  protected readonly refus = signal<string | null>(null);
  protected readonly orientations = signal<readonly Orientation[]>([]);
  protected readonly equipes = signal<readonly Equipe[]>([]);
  protected readonly priorites = signal<readonly Choix[]>([]);
  /** Les partenaires qui reçoivent une orientation pour le service de la demande (ADR-0047). */
  protected readonly partenaires = signal<readonly PartenaireDestinataire[]>([]);
  protected readonly prefixePartenaire = PREFIXE_PARTENAIRE;
  protected readonly lignesRecentes = LIGNES_RECENTES;
  protected readonly versQui = (valeur: Parameters<typeof destinataireEnClair>[0]) => destinataireEnClair(valeur, this.t);
  protected readonly geste = signal<Geste | null>(null);
  protected readonly autresOuverts = signal(false);
  protected readonly historiqueComplet = signal(false);
  protected readonly annonce = signal('');
  protected valeur = '';
  protected motif = '';
  protected commentaires: Record<string, string> = {};
  /** Le bouton qui a ouvert le geste en cours : « Annuler » y rend le focus. */
  private origine: HTMLElement | null = null;
  /** Le geste demandé pendant une saisie non confirmée, en attente de la confirmation de sortie. */
  protected readonly gesteEnAttente = signal<Geste | null>(null);
  protected origineEnAttente: HTMLElement | null = null;

  protected readonly peutTraiter = computed(() =>
    this.contexte.possedeLaPermission('demandes.demandes.traiter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );
  protected readonly peutOrienter = computed(() =>
    this.contexte.possedeLaPermission('demandes.orientations.gerer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );
  /** Vrai si la demande a été orientée vers un partenaire : son historique des échanges se lit alors ici (US-599). */
  protected readonly orienteeVersUnPartenaire = computed(() =>
    this.orientations().some((orientation) => orientation.typeDeDestinataire === 'PARTENAIRE'),
  );
  protected readonly peutInscrire = computed(() =>
    this.contexte.possedeLaPermission('demandes.listes-d-attente.gerer', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  /** Les membres de l'équipe qui porte la demande : on ne confie une demande qu'à l'un d'eux. */
  protected readonly membres = computed(() => {
    const equipe = this.detail()?.demande.equipe.identifiant;
    return this.equipes().find((e) => e.identifiant === equipe)?.membres ?? [];
  });

  /** Les équipes actives autres que celle qui porte la demande. */
  protected readonly autresEquipes = computed(() => {
    const equipe = this.detail()?.demande.equipe.identifiant;
    return this.equipes().filter((e) => e.active && e.identifiant !== equipe);
  });

  /** « Prendre en charge », si le cycle de vie l'offre à la personne : le geste principal de la barre. */
  protected readonly transitionPrincipale = computed(
    () => this.detail()?.demande.transitions.find((transition) => transition.code === TRANSITION_PRINCIPALE) ?? null,
  );

  /** Les autres transitions offertes — suspendre, reprendre, refuser, fermer, rouvrir, annuler —, sous « Autres gestes ». */
  protected readonly autresTransitions = computed(
    () => this.detail()?.demande.transitions.filter((transition) => transition.code !== TRANSITION_PRINCIPALE) ?? [],
  );

  /** L'assignation en mots, pour la pastille du titre. */
  protected readonly assignation = computed(() => {
    const intervenant = this.detail()?.demande.intervenant;
    return intervenant ? this.t('ecran.demande.assignee-a', { intervenant }) : this.t('ecran.demande.non-assignee');
  });

  /** Les dernières lignes de l'historique, ou toutes une fois dépliées. */
  protected readonly historiqueAffiche = computed(() => {
    const historique = this.detail()?.historique ?? [];
    return this.historiqueComplet() ? historique : historique.slice(-LIGNES_RECENTES);
  });

  constructor() {
    effect(() => {
      void this.charger(this.identifiant());
    });
  }

  protected delai = (valeur: Parameters<typeof delaiEnClair>[0]) => delaiEnClair(valeur, this.t);
  protected nature = (valeur: Parameters<typeof natureEnClair>[0]) => natureEnClair(valeur, this.t);

  protected estOuvert(nature: string, transition?: string): boolean {
    const ouvert = this.geste();
    if (!ouvert || ouvert.nature !== nature) {
      return false;
    }
    return transition === undefined || (ouvert.nature === 'transition' && ouvert.transition.code === transition);
  }

  /**
   * Ouvre un geste dans le flux; un seul à la fois. Quitter un geste dont la saisie n'est pas confirmée se confirme
   * d'abord, dans le flux elle aussi, au-dessus de la saisie qui serait perdue (ADR-0181, note 15).
   */
  protected ouvrir(geste: Geste, evenement?: Event): void {
    const declencheur = (evenement?.currentTarget as HTMLElement | null | undefined) ?? null;
    if (this.saisieEnCours()) {
      this.origineEnAttente = declencheur;
      this.gesteEnAttente.set(geste);
      return;
    }
    this.basculerVers(geste, declencheur);
  }

  /** La sortie confirmée : la saisie en cours est abandonnée pour le geste demandé. */
  protected quitterLeGeste(): void {
    const geste = this.gesteEnAttente();
    if (geste) {
      this.basculerVers(geste, this.origineEnAttente);
    }
  }

  private basculerVers(geste: Geste, declencheur: HTMLElement | null): void {
    this.gesteEnAttente.set(null);
    this.origine = declencheur;
    this.valeur = geste.nature === 'assignation' ? (this.detail()?.demande.intervenant ?? '') : '';
    this.motif = '';
    this.geste.set(geste);
    const cible = geste.nature === 'reponse' ? `#reponse-motif-${CSS.escape(geste.orientation.identifiant)}` : '#titre-du-geste';
    this.placerLeFocus(cible);
  }

  /** Referme le geste sans rien enregistrer; le focus revient au bouton qui l'avait ouvert. */
  protected annuler(): void {
    this.gesteEnAttente.set(null);
    this.geste.set(null);
    this.rendreLeFocus();
  }

  /** Le titre du panneau d'un geste sur la demande (une réponse à une orientation s'ouvre sous celle-ci). */
  protected titreDuGeste(geste: Geste): string {
    return geste.nature === 'transition' ? geste.transition.libelle : this.t(TITRES_DES_GESTES[geste.nature as NatureSimple]);
  }

  protected motifExige(geste: Geste): boolean {
    return geste.nature === 'transition' && geste.transition.motifExige;
  }

  /** L'étiquette dit si le motif est obligatoire : jamais un astérisque seul (maquette E03). */
  protected libelleDuMotif(geste: Geste): string {
    if (geste.nature !== 'transition') {
      return this.t('ecran.demande.motif');
    }
    return this.t(geste.transition.motifExige ? 'ecran.demande.motif-obligatoire' : 'ecran.demande.motif-facultatif');
  }

  protected libelleReponse(statut: 'ACCEPTEE' | 'REFUSEE' | 'RETIREE'): string {
    return { ACCEPTEE: this.t('ecran.demande.accepter'), REFUSEE: this.t('ecran.demande.refuser'), RETIREE: this.t('ecran.demande.retirer') }[statut];
  }

  /** Le geste ouvert, s'il porte sur la demande elle-même et non sur l'une de ses orientations. */
  protected gesteSurLaDemande(): Geste | null {
    const ouvert = this.geste();
    return ouvert && ouvert.nature !== 'reponse' ? ouvert : null;
  }

  /** La réponse en cours de saisie pour cette orientation, s'il y en a une. */
  protected reponseA(orientation: Orientation): Extract<Geste, { nature: 'reponse' }> | null {
    const ouvert = this.geste();
    return ouvert?.nature === 'reponse' && ouvert.orientation.identifiant === orientation.identifiant ? ouvert : null;
  }

  /** Les gestes qui portent un motif : le serveur dit s'il est exigé, l'écran l'offre toujours. */
  protected demandeUnMotif(geste: Geste): boolean {
    return !['completude', 'intervention'].includes(geste.nature);
  }

  protected async confirmer(geste: Geste): Promise<void> {
    await this.agir(() => this.executer(geste));
  }

  protected async commenter(orientation: Orientation): Promise<void> {
    const texte = this.commentaires[orientation.identifiant] ?? '';
    await this.agir(async () => {
      await this.service.commenter(orientation.identifiant, texte);
      this.commentaires[orientation.identifiant] = '';
      return this.t('ecran.demande.commentaire-ajoute');
    });
  }

  protected async inscrire(): Promise<void> {
    await this.agir(async () => {
      await this.service.inscrire(this.identifiant());
      return this.t('ecran.demande.demande-inscrite-en-liste-d-attente');
    });
  }

  private async executer(geste: Geste): Promise<string> {
    const demande = this.identifiant();
    switch (geste.nature) {
      case 'transition':
        await this.service.transiter(demande, geste.transition.code, this.motif);
        return this.t('ecran.demande.enregistre', { transition: geste.transition.libelle });
      case 'assignation':
        await this.service.assigner(demande, this.valeur, this.motif);
        return this.t('ecran.demande.assignation-enregistree');
      case 'priorite':
        await this.service.prioriser(demande, this.valeur, this.motif);
        return this.t('ecran.demande.priorite-changee');
      case 'echeance':
        await this.service.reporter(demande, this.valeur, this.motif);
        return this.t('ecran.demande.echeance-enregistree');
      case 'completude':
        await this.service.completer(demande, this.valeur);
        return this.t('ecran.demande.elements-manquants-enregistres');
      case 'intervention':
        await this.service.declarerPremiereIntervention(demande, this.valeur);
        return this.t('ecran.demande.premiere-intervention-declaree');
      case 'orientation':
        await this.service.orienter(demande, this.valeur, this.motif);
        // Critère 8.6 : un partenaire est avisé par son portail — l'écran le dit après l'envoi.
        return this.t(this.valeur.startsWith(PREFIXE_PARTENAIRE) ? 'ecran.demande.demande-orientee-partenaire' : 'ecran.demande.demande-orientee');
      default:
        await this.service.repondre(geste.orientation.identifiant, geste.statut, this.motif);
        return this.t('ecran.demande.reponse-a-l-orientation-enregistree');
    }
  }

  private saisieEnCours(): boolean {
    return this.geste() !== null && (this.valeur.trim() !== '' || this.motif.trim() !== '');
  }

  private async agir(action: () => Promise<string>): Promise<void> {
    try {
      const message = await action();
      this.gesteEnAttente.set(null);
      this.geste.set(null);
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.charger(this.identifiant());
      this.rendreLeFocus();
    } catch {
      // Le refus du serveur — motif exigé, personne hors de l'équipe, réponse déjà donnée — est
      // affiché par l'intercepteur; le formulaire reste ouvert pour corriger.
    }
  }

  /** Au bouton d'origine s'il est encore là, sinon au titre de la demande. */
  private rendreLeFocus(): void {
    const origine = this.origine;
    this.origine = null;
    afterNextRender(
      () => (origine?.isConnected ? origine : this.hote.nativeElement.querySelector<HTMLElement>('#titre-de-la-demande'))?.focus(),
      { injector: this.injecteur },
    );
  }

  private placerLeFocus(selecteur: string): void {
    afterNextRender(() => this.hote.nativeElement.querySelector<HTMLElement>(selecteur)?.focus(), {
      injector: this.injecteur,
    });
  }

  private async charger(identifiant: string): Promise<void> {
    try {
      const [detail, orientations] = await Promise.all([
        this.service.consulter(identifiant),
        this.service.orientations(identifiant),
      ]);
      this.detail.set(detail);
      this.orientations.set(orientations);
      this.refus.set(null);
    } catch {
      this.refus.set(this.t('ecran.demande.cette-demande-est-introuvable-ou-releve'));
      return;
    }
    if (this.peutTraiter() && this.equipes().length === 0) {
      try {
        const [equipes, priorites, partenaires] = await Promise.all([this.service.equipes(),
          this.service.options(PRIORITE), this.service.partenairesPour(this.detail()?.demande.service.id ?? '')]);
        this.equipes.set(equipes);
        this.priorites.set(priorites);
        this.partenaires.set(partenaires);
      } catch {
        // Sans les équipes, l'assignation et l'orientation proposent des listes vides; le reste suit.
      }
    }
  }
}
