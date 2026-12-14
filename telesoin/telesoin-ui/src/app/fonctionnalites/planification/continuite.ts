import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute } from '@angular/router';

import { Notifications } from '../../noyau/notifications';
import { ChampAutocompletion, Suggestion, suggererParmi } from '../../partage/champ-autocompletion';
import { Choix } from '../organisation/service-organisation';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import {
  ApercuDeTransfert,
  MOTIF_DE_SUSPENSION,
  MOTIF_DE_TRANSFERT,
  OccurrenceARemplacer,
  Remplacant,
  ServiceContinuite,
  Suspension,
  Transfert,
  avertissementsDeLApercu,
  periodeEnClair,
  refusDeContinuite,
} from './service-continuite';
import { Conflit, SERVICE_OFFERT, ServicePlanification, UsagerTrouve, participantsEnClair, refusDAssignation, texteOuRien } from './service-planification';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_CONTINUITE } from './libelles-continuite';
import { LIBELLES_SERVICE_PLANIFICATION } from './libelles-service-planification';
import { LIBELLES_SERVICE_CONTINUITE } from './libelles-service-continuite';
import { AnnonceDuRefus } from '../../noyau/annonce-du-refus';
import { JoursVises, PropositionsDeContinuite } from './propositions-de-continuite';

/** Paramètre d'adresse qui ouvre l'écran sur un intervenant absent (lien « Remplacer … » des absences). */
export const PARAMETRE_INTERVENANT = 'intervenant';

/**
 * Continuité des suivis (critères 2.7, 5.5, 5.11 et 5.12 du Devis, ADR-0044). Le pilotage y remplace un
 * intervenant absent sur ses interventions à venir, suspend puis reprend les services d'un usager, et transfère
 * la charge d'un intervenant à un autre après en avoir vu l'aperçu — pour un usager ou en bloc. Chaque geste
 * porte un motif choisi au référentiel; les conflits de l'assignation (critère 5.3) s'affichent dans le flux,
 * et un avertissement s'accepte en écrivant pourquoi.
 *
 * <p>Pour un intervenant choisi, ses absences s'affichent avec la voie que propose le seuil de leur type (US-584,
 * ADR-0186) : un transfert temporaire prérempli, ou la liste des interventions à réaffecter; un transfert temporaire
 * se rend ensuite à l'intervenant de retour, depuis la liste des transferts.
 */
@Component({
  selector: 'ts-continuite',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [AnnonceDuRefus, ChampAutocompletion, FormsModule, PropositionsDeContinuite],
  styles: [
    STYLES_DES_HORAIRES,
    `
      /* Le bouton clôt le formulaire : sans cette marge, il touchait le titre des absences affiché dessous. */
      .formulaire-en-tete {
        margin-bottom: var(--ts-espace-4);
      }

      .conflits {
        margin: 0;
        padding-left: var(--ts-espace-4);
        overflow-wrap: anywhere;
      }

      .conflits li + li {
        margin-top: var(--ts-espace-1);
      }

      textarea.ts-champ__controle {
        min-height: 4rem;
      }

      .services {
        border: 0;
        margin: 0;
        padding: 0;
        min-inline-size: 0;
      }

      .services legend {
        padding: 0;
        margin-bottom: var(--ts-espace-1);
        font-weight: 600;
      }

      .sous-liste {
        list-style: none;
        margin: var(--ts-espace-2) 0 0;
        padding: 0;
        display: flex;
        flex-direction: column;
        gap: var(--ts-espace-1);
        overflow-wrap: anywhere;
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.continuite.continuite-des-suivis') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.continuite.remplacer-un-intervenant-suspendre') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <section class="ts-carte" aria-labelledby="titre-remplacer">
      <div class="ts-carte__entete">
        <h2 id="titre-remplacer">{{ t('ecran.continuite.remplacer-un-intervenant') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="ts-formulaire formulaire-en-tete" (ngSubmit)="chercherARemplacer()" [attr.aria-label]="t('ecran.continuite.interventions-a-venir-d-un-intervenant')">
          <ts-champ-autocompletion
            class="ts-champ"
            identifiant="remplacer-sortant"
            nom="sortant"
            [intitule]="t('ecran.continuite.intervenant-a-remplacer')"
            [requis]="true"
            [rechercher]="chercherUnMembre"
            [(valeur)]="sortant"
          />
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="remplacer-du">{{ t('ecran.continuite.du') }}</label>
            <input id="remplacer-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="du" />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="remplacer-au">{{ t('ecran.continuite.au') }}</label>
            <input id="remplacer-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="au" />
          </div>
          <div class="ts-formulaire__actions">
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.continuite.afficher-ses-interventions') }}</button>
          </div>
        </form>
        @if (erreurARemplacer()) {
          <p class="erreur" role="alert" [tsRefusDuServeur]="erreurARemplacer()">{{ erreurARemplacer() }}</p>
        }
        @if (sortantAffiche()) {
          <ts-propositions-de-continuite [intervenant]="sortantAffiche()" (preparerLeTransfert)="preparerLeTransfert($event)"
                                         (reaffecter)="reaffecter($event)" />
        }
        @if (aRemplacer(); as liste) {
          <ul class="liste" [attr.aria-label]="t('ecran.continuite.interventions-a-venir', { sortantAffiche: sortantAffiche() })">
            @for (ligne of liste; track ligne.occurrence.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ t('ecran.continuite.a', { jour: ligne.occurrence.jour, debut: ligne.occurrence.debut, mode: ligne.occurrence.mode.libelle, usager: ligne.occurrence.usager ? t('ecran.continuite.chez', { usager: ligne.occurrence.usager.nom }) : '' }) }}
                  </p>
                  <p class="detail">
                    {{ t(ligne.indisponible ? 'ecran.continuite.indisponible-a-ce-moment-absence-horaire' : 'ecran.continuite.disponible-a-ce-moment-participants', { participants: participants(ligne) }) }}
                  </p>
                </div>
                <button type="button" class="ts-bouton" (click)="proposer(ligne)">
                  {{ t('ecran.continuite.remplacants', { jour: ligne.occurrence.jour, debut: ligne.occurrence.debut }) }}
                </button>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.continuite.aucune-intervention-a-venir-sur-cette-periode') }}</li>
            }
          </ul>
        }

        @if (choisie(); as ligne) {
          <form class="formulaire" (ngSubmit)="remplacer(ligne)" aria-labelledby="titre-remplacement">
            <h3 id="titre-remplacement">
              {{ t('ecran.continuite.remplacer', { sortantAffiche: sortantAffiche(), jour: ligne.occurrence.jour, debut: ligne.occurrence.debut }) }}
            </h3>
            <ul class="liste" [attr.aria-label]="t('ecran.continuite.remplacants-possibles')">
              @for (remplacant of remplacants(); track remplacant.intervenant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">
                      {{ remplacant.intervenant }} — {{ t(remplacant.proposable ? 'ecran.continuite.proposable' : 'ecran.continuite.bloque') }}
                    </p>
                    <p class="detail proximite">
                      {{ t(remplacant.memeTerritoire ? 'ecran.continuite.meme-territoire' : 'ecran.continuite.autre-territoire') }} ·
                      {{ remplacant.trajetMinutes === undefined ? t('ecran.continuite.trajet-inconnu') : t('ecran.continuite.trajet-estime', { minutes: remplacant.trajetMinutes }) }}
                    </p>
                    @if (remplacant.conflits.length) {
                      <ul class="conflits">
                        @for (conflit of remplacant.conflits; track $index) {
                          <li>{{ conflit.libelle }} : {{ conflit.detail }}</li>
                        }
                      </ul>
                    } @else {
                      <p class="detail">{{ t('ecran.continuite.aucun-conflit') }}</p>
                    }
                  </div>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.continuite.aucun-remplacant-dans-vos-equipes') }}</li>
              }
            </ul>
            <div class="ts-formulaire">
              <ts-champ-autocompletion
                class="ts-champ"
                identifiant="remplacement-entrant"
                nom="entrant"
                [intitule]="t('ecran.continuite.remplacant')"
                [requis]="true"
                [rechercher]="chercherUnRemplacant"
                [(valeur)]="entrant"
              />
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="remplacement-motif">{{ t('ecran.continuite.motif') }}</label>
                <select id="remplacement-motif" class="ts-champ__controle" name="motif" [(ngModel)]="motifDeRemplacement"
                        required>
                  <option value="">{{ t('ecran.continuite.choisir') }}</option>
                  @for (choix of motifsDeTransfert(); track choix.id) {
                    <option [value]="choix.id">{{ choix.libelle }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="remplacement-precision">{{ t('ecran.continuite.precision-facultative') }}</label>
                <input id="remplacement-precision" class="ts-champ__controle" name="precision" maxlength="500"
                       [(ngModel)]="precisionDeRemplacement" />
              </div>
            </div>
            <label class="case" for="remplacement-suivantes">
              <input id="remplacement-suivantes" type="checkbox" name="suivantes" [(ngModel)]="suivantes" />
              {{ t('ecran.continuite.cette-occurrence-et-les-suivantes-de-la-serie') }}
            </label>
            @if (conflitsDeRemplacement().length) {
              <ul class="conflits" [attr.aria-label]="t('ecran.continuite.conflits-du-remplacement')">
                @for (conflit of conflitsDeRemplacement(); track $index) {
                  <li>{{ conflit.libelle }} : {{ conflit.detail }}</li>
                }
              </ul>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="remplacement-acceptation">
                  {{ t(remplacementDerogeable() ? 'ecran.continuite.motif-de-la-derogation' : 'ecran.continuite.motif-d-acceptation-des-avertissements') }}
                </label>
                <textarea id="remplacement-acceptation" class="ts-champ__controle" name="acceptation" maxlength="500"
                          [(ngModel)]="acceptationDeRemplacement"
                          [attr.aria-describedby]="remplacementDerogeable() ? 'aide-derogation-remplacement' : null"></textarea>
                @if (remplacementDerogeable()) {
                  <p id="aide-derogation-remplacement" class="detail">{{ t('ecran.continuite.derogation-possible') }}</p>
                }
              </div>
            }
            @if (erreurDeRemplacement()) {
              <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeRemplacement()">{{ erreurDeRemplacement() }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.continuite.remplacer-2') }}</button>
              @if (remplacementDerogeable()) {
                <button type="button" class="ts-bouton" (click)="remplacer(ligne, true)">
                  {{ t('ecran.continuite.deroger-et-remplacer') }}
                </button>
              }
            </div>
          </form>
        }
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-suspendre">
      <div class="ts-carte__entete">
        <h2 id="titre-suspendre">{{ t('ecran.continuite.suspendre-les-services-d-un-usager') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="barre" (ngSubmit)="rechercher()" [attr.aria-label]="t('ecran.continuite.rechercher-un-usager-au-registre')">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="continuite-terme">{{ t('ecran.continuite.nom-de-l-usager') }}</label>
            <input id="continuite-terme" class="ts-champ__controle" name="terme" [(ngModel)]="terme"
                   autocomplete="off" />
          </div>
          <button type="submit" class="ts-bouton">{{ t('ecran.continuite.rechercher') }}</button>
        </form>
        @if (trouves().length) {
          <ul class="liste" [attr.aria-label]="t('ecran.continuite.usagers-trouves')">
            @for (usager of trouves(); track usager.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ usager.nomAffichage }}</p>
                </div>
                <button type="button" class="ts-bouton" (click)="ouvrir(usager)">
                  {{ t('ecran.continuite.choisir-2', { nomAffichage: usager.nomAffichage }) }}
                </button>
              </li>
            }
          </ul>
        } @else if (rechercheFaite()) {
          <p class="vide">{{ t('ecran.continuite.aucun-usager-ne-repond-a-ce-nom') }}</p>
        }

        @if (usager(); as u) {
          <form class="formulaire" (ngSubmit)="suspendre(u)" aria-labelledby="titre-suspension">
            <h3 id="titre-suspension">{{ t('ecran.continuite.suspendre-les-services', { nomAffichage: u.nomAffichage }) }}</h3>
            <div class="ts-formulaire">
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="suspension-motif">{{ t('ecran.continuite.motif') }}</label>
                <select id="suspension-motif" class="ts-champ__controle" name="motif" [(ngModel)]="motifDeSuspension"
                        required>
                  <option value="">{{ t('ecran.continuite.choisir') }}</option>
                  @for (choix of motifsDeSuspension(); track choix.id) {
                    <option [value]="choix.id">{{ choix.libelle }}</option>
                  }
                </select>
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="suspension-du">{{ t('ecran.continuite.a-compter') }}</label>
                <input id="suspension-du" class="ts-champ__controle" type="date" name="du" [(ngModel)]="suspenduDu"
                       required />
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="suspension-au">{{ t('ecran.continuite.jusqu-au-facultatif') }}</label>
                <input id="suspension-au" class="ts-champ__controle" type="date" name="au" [(ngModel)]="suspenduAu" />
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="suspension-precision">{{ t('ecran.continuite.precision-facultative') }}</label>
                <input id="suspension-precision" class="ts-champ__controle" name="precision" maxlength="500"
                       [(ngModel)]="precisionDeSuspension" />
              </div>
            </div>
            <fieldset class="services">
              <legend>{{ t('ecran.continuite.services-vises-aucun-coche-tous-les-services') }}</legend>
              @for (service of servicesOfferts(); track service.id) {
                <label class="case" [for]="'suspension-service-' + service.id">
                  <input [id]="'suspension-service-' + service.id" type="checkbox" [name]="'service-' + service.id"
                         [checked]="servicesVises().includes(service.id)" (change)="basculer(service.id)" />
                  {{ service.libelle }}
                </label>
              }
            </fieldset>
            <p class="note">{{ t('ecran.continuite.les-interventions-de-la-periode-pour-ces') }}</p>
            @if (erreurDeSuspension()) {
              <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeSuspension()">{{ erreurDeSuspension() }}</p>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.continuite.suspendre-les-services-2') }}</button>
            </div>
          </form>

          <ul class="liste" [attr.aria-label]="t('ecran.continuite.suspensions-des-services', { nomAffichage: u.nomAffichage })">
            @for (suspension of suspensions(); track suspension.identifiant) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">
                    {{ suspension.motif.libelle }}{{ suspension.precision ? ' — ' + suspension.precision : '' }} — {{ periode(suspension) }}
                    — {{ suspension.services.length ? servicesEnClair(suspension) : t('ecran.continuite.tous-les-services') }}
                    {{ t(suspension.enCours ? 'ecran.continuite.en-cours' : 'ecran.continuite.reprise') }}
                  </p>
                  <p class="detail">
                    {{ t('ecran.continuite.suspendue-par-intervention-s-tenue', { par: suspension.par, nombreSuspendues: suspension.nombreSuspendues }) }}
                    @if (suspension.reprise; as reprise) {
                      {{ t('ecran.continuite.reprise-le-par-intervention-s-rendue', { le: reprise.le, par: reprise.par, note: reprise.note ? ' : ' + reprise.note : '', nombreReprises: suspension.nombreReprises }) }}
                    }
                  </p>
                </div>
                @if (suspension.enCours) {
                  <form class="formulaire" (ngSubmit)="reprendre(suspension)"
                        [attr.aria-label]="t('ecran.continuite.reprendre-les-services-suspendus', { du: suspension.du })">
                    <div class="ts-formulaire">
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'reprise-le-' + suspension.identifiant">{{ t('ecran.continuite.reprise-2') }}</label>
                        <input [id]="'reprise-le-' + suspension.identifiant" class="ts-champ__controle" type="date"
                               name="le" [(ngModel)]="reprises[suspension.identifiant]" [min]="suspension.du" />
                      </div>
                      <div class="ts-champ">
                        <label class="ts-champ__intitule" [for]="'reprise-note-' + suspension.identifiant">{{ t('ecran.continuite.note-facultative') }}</label>
                        <input [id]="'reprise-note-' + suspension.identifiant" class="ts-champ__controle" name="note"
                               maxlength="500" [(ngModel)]="notes[suspension.identifiant]" />
                      </div>
                    </div>
                    @if (erreursDeReprise()[suspension.identifiant]; as erreurDeReprise) {
                      <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeReprise">{{ erreurDeReprise }}</p>
                    }
                    <div class="actions">
                      <button type="submit" class="ts-bouton">{{ t('ecran.continuite.reprendre-les-services') }}</button>
                    </div>
                  </form>
                }
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.continuite.aucune-suspension-pour-cet-usager') }}</li>
            }
          </ul>
        }
      </div>
    </section>

    <section class="ts-carte" aria-labelledby="titre-transferer">
      <div class="ts-carte__entete">
        <h2 id="titre-transferer">{{ t('ecran.continuite.transferer-une-charge') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <form class="formulaire" (ngSubmit)="apercevoir()" [attr.aria-label]="t('ecran.continuite.preparer-un-transfert-de-charge')">
          <div class="ts-formulaire">
            <ts-champ-autocompletion
              class="ts-champ"
              identifiant="transfert-sortant"
              nom="sortant"
              [intitule]="t('ecran.continuite.intervenant-qui-part')"
              [requis]="true"
              [rechercher]="chercherUnMembre"
              [(valeur)]="cedant"
            />
            <ts-champ-autocompletion
              class="ts-champ"
              identifiant="transfert-entrant"
              nom="entrant"
              [intitule]="t('ecran.continuite.intervenant-qui-recoit')"
              [requis]="true"
              [rechercher]="chercherUnMembre"
              [(valeur)]="recevant"
            />
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="transfert-date">{{ t('ecran.continuite.a-compter') }}</label>
              <input id="transfert-date" class="ts-champ__controle" type="date" name="date" [(ngModel)]="dateDEffet"
                     required />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="transfert-jusqu-au">{{ t('ecran.continuite.jusqu-au-temporaire') }}</label>
              <input id="transfert-jusqu-au" class="ts-champ__controle" type="date" name="jusquAu" [(ngModel)]="jusquAu" />
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="transfert-motif">{{ t('ecran.continuite.motif') }}</label>
              <select id="transfert-motif" class="ts-champ__controle" name="motif" [(ngModel)]="motifDeTransfert"
                      required>
                <option value="">{{ t('ecran.continuite.choisir') }}</option>
                @for (choix of motifsDeTransfert(); track choix.id) {
                  <option [value]="choix.id">{{ choix.libelle }}</option>
                }
              </select>
            </div>
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="transfert-precision">{{ t('ecran.continuite.precision-facultative') }}</label>
              <input id="transfert-precision" class="ts-champ__controle" name="precision" maxlength="500"
                     [(ngModel)]="precisionDeTransfert" />
            </div>
          </div>
          @if (usager(); as u) {
            <label class="case" for="transfert-usager">
              <input id="transfert-usager" type="checkbox" name="seulementLUsager" [(ngModel)]="seulementLUsager" />
              {{ t('ecran.continuite.seulement-le-suivi', { nomAffichage: u.nomAffichage }) }}
            </label>
          } @else {
            <p class="note">{{ t('ecran.continuite.sans-usager-choisi-plus-haut-le-transfert') }}</p>
          }
          @if (erreurDeTransfert()) {
            <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeTransfert()">{{ erreurDeTransfert() }}</p>
          }
          <div class="actions">
            <button type="submit" class="ts-bouton">{{ t('ecran.continuite.voir-l-apercu') }}</button>
          </div>
        </form>

        @if (apercu(); as a) {
          <form class="formulaire" (ngSubmit)="transferer()" aria-labelledby="titre-apercu">
            <h3 id="titre-apercu">
              {{ t(a.enBloc ? 'ecran.continuite.apercu-transfert-en-bloc-de-a-a-compter' : 'ecran.continuite.apercu-suivi-d-un-usager-de-a-a-compter', { sortant: a.sortant, entrant: a.entrant, dateDEffet: a.dateDEffet }) }}
            </h3>
            @if (a.jusquAu) {
              <p class="detail">{{ t('ecran.continuite.temporaire-jusqu-au', { jusquAu: a.jusquAu }) }}</p>
            }
            <p class="detail">
              {{ t('ecran.continuite.element-s-passent-reste-nt-en-place', { transferables: a.transferables, laissesEnPlace: a.laissesEnPlace, avertissements: a.avertissements }) }}
            </p>
            <ul class="liste" [attr.aria-label]="t('ecran.continuite.elements-de-la-charge')">
              @for (element of a.elements; track element.identifiant) {
                <li class="ligne">
                  <div class="ligne__principal">
                    <p class="ligne__titre">{{ element.libelleNature }} — {{ element.libelle }}</p>
                    <p class="detail">
                      {{ element.transferable ? t('ecran.continuite.passe', { entrant: a.entrant }) : t('ecran.continuite.reste-en-place', { empechement: element.empechement }) }}
                    </p>
                    @if (element.avertissements.length) {
                      <ul class="conflits">
                        @for (conflit of element.avertissements; track $index) {
                          <li>{{ conflit.libelle }} : {{ conflit.detail }}</li>
                        }
                      </ul>
                    }
                  </div>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.continuite.aucune-charge-a-transferer') }}</li>
              }
            </ul>
            @if (a.naturesNonOffertes.length) {
              <p class="note">{{ t('ecran.continuite.ne-peut-pas-etre-deplace-ici', { naturesNonOffertes: a.naturesNonOffertes.join(', ') }) }}</p>
            }
            @if (a.derogeable) {
              <label class="case" for="transfert-derogation">
                <input id="transfert-derogation" type="checkbox" name="derogation" [checked]="derogationDeTransfert()"
                       (change)="basculerLaDerogation($any($event.target).checked)"
                       aria-describedby="aide-derogation-transfert" />
                {{ t('ecran.continuite.deroger-aux-conflits-bloquants') }}
              </label>
              <p id="aide-derogation-transfert" class="detail">{{ t('ecran.continuite.derogation-au-transfert') }}</p>
            }
            @if (avertissements().length) {
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="transfert-acceptation">
                  {{ t(derogationDeTransfert() ? 'ecran.continuite.motif-de-la-derogation' : 'ecran.continuite.motif-d-acceptation-des-avertissements') }}
                </label>
                <textarea id="transfert-acceptation" class="ts-champ__controle" name="acceptation" maxlength="500"
                          [(ngModel)]="acceptationDeTransfert" required></textarea>
              </div>
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal" [disabled]="a.transferables === 0">
                {{ t('ecran.continuite.transferer') }}
              </button>
            </div>
          </form>
        }

        <h3 id="titre-transferts">{{ t('ecran.continuite.transferts-recents') }}</h3>
        <ul class="liste" aria-labelledby="titre-transferts">
          @for (fait of transferts(); track fait.identifiant) {
            <li class="ligne">
              <div class="ligne__principal">
                <p class="ligne__titre">
                  {{ t(fait.enBloc ? 'ecran.continuite.a-compter-du-en-bloc' : 'ecran.continuite.a-compter-du-suivi-d-un-usager', { sortant: fait.sortant, entrant: fait.entrant, dateDEffet: fait.dateDEffet }) }}
                </p>
                <p class="detail">
                  {{ t('ecran.continuite.par-element-s-transfere-s-laisse-s-en-place', { motif: fait.motif.libelle, precision: fait.precision ? ' — ' + fait.precision : '', par: fait.par, transferes: fait.transferes, laissesEnPlace: fait.laissesEnPlace }) }}
                </p>
                @if (fait.retourDe) {
                  <p class="detail">{{ t('ecran.continuite.retour-d-un-transfert-temporaire') }}</p>
                } @else if (fait.jusquAu) {
                  <p class="detail">{{ t(fait.rendu ? 'ecran.continuite.temporaire-rendu' : 'ecran.continuite.temporaire-jusqu-au', { jusquAu: fait.jusquAu }) }}</p>
                }
              </div>
              @if (rendable(fait)) {
                <button type="button" class="ts-bouton" [attr.aria-expanded]="aRendre() === fait.identifiant"
                        [attr.aria-controls]="'retour-' + fait.identifiant" (click)="ouvrirLeRetour(fait)">
                  {{ t('ecran.continuite.rendre-la-charge', { sortant: fait.sortant, entrant: fait.entrant }) }}
                </button>
              }
            </li>
            @if (aRendre() === fait.identifiant) {
              <li class="ligne">
                <form [id]="'retour-' + fait.identifiant" class="formulaire" (ngSubmit)="rendre(fait)"
                      [attr.aria-label]="t('ecran.continuite.rendre-la-charge', { sortant: fait.sortant, entrant: fait.entrant })">
                  <div class="ts-formulaire">
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" for="retour-motif">{{ t('ecran.continuite.motif') }}</label>
                      <select id="retour-motif" class="ts-champ__controle" name="motifDeRetour" [(ngModel)]="motifDeRetour" required>
                        <option value="">{{ t('ecran.continuite.choisir') }}</option>
                        @for (choix of motifsDeTransfert(); track choix.id) {
                          <option [value]="choix.id">{{ choix.libelle }}</option>
                        }
                      </select>
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" for="retour-precision">{{ t('ecran.continuite.precision-facultative') }}</label>
                      <input id="retour-precision" class="ts-champ__controle" name="precisionDeRetour" maxlength="500"
                             [(ngModel)]="precisionDeRetour" />
                    </div>
                    <div class="ts-champ">
                      <label class="ts-champ__intitule" for="retour-acceptation">{{ t('ecran.continuite.motif-d-acceptation-s-il-y-a-des-avertissements') }}</label>
                      <input id="retour-acceptation" class="ts-champ__controle" name="acceptationDeRetour" maxlength="500"
                             [(ngModel)]="acceptationDeRetour" />
                    </div>
                  </div>
                  @if (erreurDeRetour()) {
                    <p class="erreur" role="alert" [tsRefusDuServeur]="erreurDeRetour()">{{ erreurDeRetour() }}</p>
                  }
                  <div class="actions">
                    <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.continuite.rendre') }}</button>
                    @if (retourDerogeable()) {
                      <button type="button" class="ts-bouton" (click)="rendre(fait, true)">
                        {{ t('ecran.continuite.deroger-et-rendre') }}
                      </button>
                    }
                  </div>
                </form>
              </li>
            }
          } @empty {
            <li class="vide">{{ t('ecran.continuite.aucun-transfert') }}</li>
          }
        </ul>
      </div>
    </section>
  `,
})
export class Continuite {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_CONTINUITE, ...LIBELLES_SERVICE_PLANIFICATION, ...LIBELLES_SERVICE_CONTINUITE });
  private readonly service = inject(ServiceContinuite);
  private readonly planification = inject(ServicePlanification);
  private readonly notifications = inject(Notifications);

  protected readonly annonce = signal('');
  protected readonly membres = signal<readonly string[]>([]);
  protected readonly motifsDeTransfert = signal<readonly Choix[]>([]);
  protected readonly motifsDeSuspension = signal<readonly Choix[]>([]);
  protected readonly servicesOfferts = signal<readonly Choix[]>([]);
  protected readonly servicesVises = signal<readonly string[]>([]);

  protected readonly aRemplacer = signal<readonly OccurrenceARemplacer[] | null>(null);
  protected readonly sortantAffiche = signal('');
  protected readonly erreurARemplacer = signal('');
  protected readonly choisie = signal<OccurrenceARemplacer | null>(null);
  protected readonly remplacants = signal<readonly Remplacant[]>([]);
  protected readonly conflitsDeRemplacement = signal<readonly Conflit[]>([]);
  protected readonly erreurDeRemplacement = signal('');
  /** Les remplaçants bloqués : choisis, seule une dérogation motivée les fait passer (US-585). */

  /** Les membres des équipes de la personne, déjà lus : la recherche ne sort pas de sa portée (ADR-0239). */
  protected readonly chercherUnMembre = (saisie: string): Promise<readonly Suggestion[]> =>
    Promise.resolve(suggererParmi(this.membres().map((membre) => ({ valeur: membre, libelle: membre })), saisie));

  /**
   * Les remplaçants possibles, les proposables d'abord; un remplaçant bloqué reste choisissable par dérogation, et
   * le dit (il était rangé sous son propre groupe dans l'ancienne liste déroulante).
   */
  protected readonly chercherUnRemplacant = (saisie: string): Promise<readonly Suggestion[]> =>
    Promise.resolve(suggererParmi(
      [...this.remplacants()]
        .sort((a, b) => Number(b.proposable) - Number(a.proposable))
        .map((remplacant) => ({
          valeur: remplacant.intervenant,
          libelle: remplacant.intervenant,
          details: this.t(remplacant.proposable ? 'ecran.continuite.proposable' : 'ecran.continuite.bloque'),
        })),
      saisie,
    ));
  /** Vrai si le serveur a refusé le remplacement pour un blocage que la personne peut lever (US-585). */
  protected readonly remplacementDerogeable = signal(false);

  protected readonly trouves = signal<readonly UsagerTrouve[]>([]);
  protected readonly rechercheFaite = signal(false);
  protected readonly usager = signal<UsagerTrouve | null>(null);
  protected readonly suspensions = signal<readonly Suspension[]>([]);
  protected readonly erreurDeSuspension = signal('');
  protected readonly erreursDeReprise = signal<Readonly<Record<string, string>>>({});

  protected readonly apercu = signal<ApercuDeTransfert | null>(null);
  protected readonly avertissements = computed(() => {
    const apercu = this.apercu();
    return apercu ? avertissementsDeLApercu(apercu) : [];
  });
  protected readonly erreurDeTransfert = signal('');
  /** Vrai si la personne a demandé, à l'aperçu, de faire passer les occurrences bloquées (US-585). */
  protected readonly derogationDeTransfert = signal(false);
  protected readonly transferts = signal<readonly Transfert[]>([]);
  /** Le transfert temporaire dont le formulaire de retour est ouvert, ou rien. */
  protected readonly aRendre = signal<string | null>(null);
  protected readonly erreurDeRetour = signal('');
  /** Vrai si le serveur a refusé le retour pour un blocage que la personne peut lever (US-585). */
  protected readonly retourDerogeable = signal(false);
  private readonly route = inject(ActivatedRoute);

  protected sortant = '';
  protected du = '';
  protected au = '';
  protected entrant = '';
  protected motifDeRemplacement = '';
  protected precisionDeRemplacement = '';
  protected suivantes = false;
  protected acceptationDeRemplacement = '';

  protected terme = '';
  protected motifDeSuspension = '';
  protected suspenduDu = '';
  protected suspenduAu = '';
  protected precisionDeSuspension = '';
  protected reprises: Record<string, string> = {};
  protected notes: Record<string, string> = {};

  protected cedant = '';
  protected recevant = '';
  protected dateDEffet = '';
  protected motifDeTransfert = '';
  protected precisionDeTransfert = '';
  protected seulementLUsager = false;
  protected acceptationDeTransfert = '';
  protected jusquAu = '';

  protected motifDeRetour = '';
  protected precisionDeRetour = '';
  protected acceptationDeRetour = '';

  constructor() {
    void this.preparer();
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe((parametres) => {
      const intervenant = parametres.get(PARAMETRE_INTERVENANT);
      if (intervenant) {
        this.sortant = intervenant;
        void this.chercherARemplacer();
      }
    });
  }

  /** Le transfert temporaire proposé : le formulaire de transfert rempli, le pilotage choisit qui reçoit. */
  protected preparerLeTransfert(jours: JoursVises): void {
    this.cedant = jours.intervenant;
    this.dateDEffet = jours.du;
    this.jusquAu = jours.au;
    this.apercu.set(null);
    this.annonce.set(this.t('ecran.continuite.transfert-temporaire-prepare', { du: jours.du, au: jours.au }));
    document.getElementById('transfert-entrant')?.focus();
  }

  /** La réaffectation proposée : les interventions de la période, à confier une à une. */
  protected async reaffecter(jours: JoursVises): Promise<void> {
    this.du = jours.du;
    this.au = jours.au;
    await this.chercherARemplacer();
  }

  /** Seul un transfert temporaire, ni rendu ni lui-même un retour, se rend. */
  protected rendable(transfert: Transfert): boolean {
    return transfert.jusquAu !== null && !transfert.rendu && transfert.retourDe === null;
  }

  protected ouvrirLeRetour(transfert: Transfert): void {
    this.erreurDeRetour.set('');
    this.retourDerogeable.set(false);
    this.aRendre.set(this.aRendre() === transfert.identifiant ? null : transfert.identifiant);
  }

  protected async rendre(transfert: Transfert, derogation = false): Promise<void> {
    this.erreurDeRetour.set('');
    if (derogation && !texteOuRien(this.acceptationDeRetour)) {
      this.erreurDeRetour.set(this.t('ecran.continuite.motif-de-derogation-obligatoire'));
      return;
    }
    try {
      const retour = await this.service.rendre(transfert.identifiant, {
        motif: this.motifDeRetour, precision: texteOuRien(this.precisionDeRetour),
        motifDAcceptation: texteOuRien(this.acceptationDeRetour), derogation,
      });
      this.retourDerogeable.set(false);
      this.notifications.succes(this.t('ecran.continuite.charge-rendue'));
      this.annonce.set(this.t('ecran.continuite.element-s-rendu-s', { transferes: retour.transferes, entrant: retour.entrant }));
      this.aRendre.set(null);
      this.precisionDeRetour = '';
      this.acceptationDeRetour = '';
      await this.relireLesTransferts();
    } catch (erreur) {
      this.retourDerogeable.set(refusDAssignation(erreur)?.derogeable === true);
      this.erreurDeRetour.set(refusDeContinuite(erreur, this.t));
    }
  }

  protected participants(ligne: OccurrenceARemplacer): string {
    return participantsEnClair(ligne.occurrence, this.t);
  }

  protected servicesEnClair(suspension: Suspension): string {
    return suspension.services.map((service) => service.libelle).join(', ');
  }

  protected basculer(service: string): void {
    const vises = this.servicesVises();
    this.servicesVises.set(vises.includes(service) ? vises.filter((id) => id !== service) : [...vises, service]);
  }

  protected periode(suspension: Suspension): string {
    return periodeEnClair(suspension, this.t);
  }

  private async preparer(): Promise<void> {
    const [equipes, transfert, suspension, services] = await Promise.all([
      this.planification.equipes().catch(() => []),
      this.planification.referentiel(MOTIF_DE_TRANSFERT).catch(() => []),
      this.planification.referentiel(MOTIF_DE_SUSPENSION).catch(() => []),
      this.planification.referentiel(SERVICE_OFFERT).catch(() => []),
    ]);
    this.servicesOfferts.set(services.filter((choix) => choix.active !== false));
    this.membres.set([...new Set(equipes.flatMap((equipe) => equipe.membres))].sort());
    this.motifsDeTransfert.set(transfert.filter((choix) => choix.active !== false));
    this.motifsDeSuspension.set(suspension.filter((choix) => choix.active !== false));
    await this.relireLesTransferts();
  }

  protected async chercherARemplacer(): Promise<void> {
    this.erreurARemplacer.set('');
    this.choisie.set(null);
    if (!this.sortant) {
      this.erreurARemplacer.set(this.t('ecran.continuite.choisissez-l-intervenant-a-remplacer'));
      return;
    }
    try {
      this.aRemplacer.set(await this.service.aRemplacer(this.sortant, this.du || null, this.au || null));
      this.sortantAffiche.set(this.sortant);
      this.annonce.set(this.t('ecran.continuite.interventions-a-venir-de-affichees', { sortant: this.sortant }));
    } catch (erreur) {
      this.aRemplacer.set(null);
      this.erreurARemplacer.set(refusDeContinuite(erreur, this.t));
    }
  }

  protected async proposer(ligne: OccurrenceARemplacer): Promise<void> {
    this.erreurDeRemplacement.set('');
    this.conflitsDeRemplacement.set([]);
    this.remplacementDerogeable.set(false);
    this.entrant = '';
    try {
      this.remplacants.set(await this.service.remplacants(ligne.occurrence.identifiant, this.sortantAffiche()));
      this.choisie.set(ligne);
      this.annonce.set(this.t('ecran.continuite.remplacants-possibles-affiches'));
    } catch (erreur) {
      this.erreurARemplacer.set(refusDeContinuite(erreur, this.t));
    }
  }

  protected async remplacer(ligne: OccurrenceARemplacer, derogation = false): Promise<void> {
    this.erreurDeRemplacement.set('');
    if (derogation && !texteOuRien(this.acceptationDeRemplacement)) {
      this.erreurDeRemplacement.set(this.t('ecran.continuite.motif-de-derogation-obligatoire'));
      return;
    }
    try {
      await this.service.remplacer(ligne.occurrence.identifiant, {
        sortant: this.sortantAffiche(), entrant: this.entrant, motif: this.motifDeRemplacement,
        precision: texteOuRien(this.precisionDeRemplacement), toutesLesOccurrencesAVenir: this.suivantes,
        motifDAcceptation: texteOuRien(this.acceptationDeRemplacement), derogation,
      });
      this.remplacementDerogeable.set(false);
      this.notifications.succes(this.t('ecran.continuite.intervenant-remplace'));
      this.annonce.set(this.t('ecran.continuite.remplace', { entrant: this.entrant, sortantAffiche: this.sortantAffiche() }));
      this.choisie.set(null);
      this.conflitsDeRemplacement.set([]);
      this.acceptationDeRemplacement = '';
      this.aRemplacer.set(await this.service.aRemplacer(this.sortantAffiche(), this.du || null, this.au || null));
    } catch (erreur) {
      const refus = refusDAssignation(erreur);
      this.conflitsDeRemplacement.set(refus?.conflits ?? []);
      this.remplacementDerogeable.set(refus?.derogeable === true);
      this.erreurDeRemplacement.set(refusDeContinuite(erreur, this.t));
    }
  }

  protected async rechercher(): Promise<void> {
    const terme = this.terme.trim();
    if (!terme) {
      return;
    }
    try {
      this.trouves.set(await this.planification.rechercherDesUsagers(terme));
    } catch {
      this.trouves.set([]);
    }
    this.rechercheFaite.set(true);
  }

  protected async ouvrir(usager: UsagerTrouve): Promise<void> {
    this.erreurDeSuspension.set('');
    try {
      this.suspensions.set(await this.service.suspensions(usager.identifiant));
      this.usager.set(usager);
      this.trouves.set([]);
      this.rechercheFaite.set(false);
      this.annonce.set(this.t('ecran.continuite.suspensions-de-affichees', { nomAffichage: usager.nomAffichage }));
    } catch (erreur) {
      this.erreurDeSuspension.set(refusDeContinuite(erreur, this.t));
    }
  }

  protected async suspendre(usager: UsagerTrouve): Promise<void> {
    this.erreurDeSuspension.set('');
    try {
      await this.service.suspendre(usager.identifiant, {
        motif: this.motifDeSuspension, precision: texteOuRien(this.precisionDeSuspension), du: this.suspenduDu,
        au: this.suspenduAu || null, services: this.servicesVises(),
      });
      this.notifications.succes(this.t('ecran.continuite.services-suspendus'));
      this.annonce.set(this.t('ecran.continuite.les-services-de-sont-suspendus', { nomAffichage: usager.nomAffichage }));
      this.suspensions.set(await this.service.suspensions(usager.identifiant));
    } catch (erreur) {
      this.erreurDeSuspension.set(refusDeContinuite(erreur, this.t));
    }
  }

  protected async reprendre(suspension: Suspension): Promise<void> {
    const cle = suspension.identifiant;
    this.erreursDeReprise.set({ ...this.erreursDeReprise(), [cle]: '' });
    try {
      await this.service.reprendre(cle, this.reprises[cle] ?? '', texteOuRien(this.notes[cle]));
      this.notifications.succes(this.t('ecran.continuite.services-repris'));
      this.annonce.set(this.t('ecran.continuite.les-services-sont-repris'));
      this.suspensions.set(await this.service.suspensions(suspension.usager));
    } catch (erreur) {
      this.erreursDeReprise.set({ ...this.erreursDeReprise(), [cle]: refusDeContinuite(erreur, this.t) });
    }
  }

  protected async apercevoir(): Promise<void> {
    this.erreurDeTransfert.set('');
    this.derogationDeTransfert.set(false);
    this.apercu.set(null);
    try {
      this.apercu.set(await this.service.apercu(this.commandeDeTransfert()));
      this.annonce.set(this.t('ecran.continuite.apercu-du-transfert-affiche-rien-n-est-encore'));
    } catch (erreur) {
      this.erreurDeTransfert.set(refusDeContinuite(erreur, this.t));
    }
  }

  /**
   * Demander, ou retirer, la dérogation aux conflits bloquants (US-585) : l'aperçu est refait en place, pour montrer
   * ce qui passerait; rien n'est écrit. L'aperçu affiché reste en place pendant la relecture : le focus ne se perd pas.
   */
  protected async basculerLaDerogation(active: boolean): Promise<void> {
    this.erreurDeTransfert.set('');
    this.derogationDeTransfert.set(active);
    try {
      this.apercu.set(await this.service.apercu(this.commandeDeTransfert()));
      this.annonce.set(this.t(active ? 'ecran.continuite.apercu-par-derogation' : 'ecran.continuite.apercu-du-transfert-affiche-rien-n-est-encore'));
    } catch (erreur) {
      this.erreurDeTransfert.set(refusDeContinuite(erreur, this.t));
    }
  }

  protected async transferer(): Promise<void> {
    this.erreurDeTransfert.set('');
    try {
      const fait = await this.service.transferer(this.commandeDeTransfert());
      this.notifications.succes(this.t('ecran.continuite.charge-transferee'));
      this.annonce.set(this.t('ecran.continuite.element-s-transfere', { transferes: fait.transferes, entrant: fait.entrant }));
      this.apercu.set(null);
      this.derogationDeTransfert.set(false);
      this.acceptationDeTransfert = '';
      await this.relireLesTransferts();
    } catch (erreur) {
      this.erreurDeTransfert.set(refusDeContinuite(erreur, this.t));
    }
  }

  private commandeDeTransfert() {
    const usager = this.usager();
    return {
      sortant: this.cedant, entrant: this.recevant,
      usager: usager && this.seulementLUsager ? usager.identifiant : null, dateDEffet: this.dateDEffet,
      motif: this.motifDeTransfert, precision: texteOuRien(this.precisionDeTransfert),
      motifDAcceptation: texteOuRien(this.acceptationDeTransfert), jusquAu: this.jusquAu || null,
      derogation: this.derogationDeTransfert(),
    };
  }

  private async relireLesTransferts(): Promise<void> {
    try {
      this.transferts.set(await this.service.transferts());
    } catch {
      this.transferts.set([]);
    }
  }
}
