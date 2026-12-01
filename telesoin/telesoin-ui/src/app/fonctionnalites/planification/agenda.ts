import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { Notifications } from '../../noyau/notifications';
import { AvisDAffectationEncart } from './avis-d-affectation';
import { ConsignesSignalees } from '../../partage/consignes-signalees';
import { Choix } from '../organisation/service-organisation';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import {
  Agenda as VueAgenda,
  COMPETENCE,
  CompetencesDeLIntervenant,
  Conflit,
  EquipeDePlanification,
  Etendue,
  LieuParDefaut,
  MODE_D_INTERVENTION,
  Occurrence,
  PRIORITE_D_INTERVENTION,
  SERVICE_OFFERT,
  ServicePlanification,
  UsagerTrouve,
  decaler,
  participantsEnClair,
  refusDAssignation,
  texteOuRien,
} from './service-planification';
import { libellesDeLEcran, Traduction } from '../../noyau/libelles';
import { LIBELLES_AGENDA } from './libelles-agenda';
import { LIBELLES_SERVICE_PLANIFICATION } from './libelles-service-planification';

type Portee = 'moi' | 'intervenant' | 'equipe';
type Geste = 'assigner' | 'deplacer' | 'annuler';

const JOURS_DE_LA_SEMAINE = (traduire: Traduction<keyof typeof LIBELLES_AGENDA>) => ([
  { code: 'MONDAY', get libelle() { return traduire('ecran.agenda.lundi'); } },
  { code: 'TUESDAY', get libelle() { return traduire('ecran.agenda.mardi'); } },
  { code: 'WEDNESDAY', get libelle() { return traduire('ecran.agenda.mercredi'); } },
  { code: 'THURSDAY', get libelle() { return traduire('ecran.agenda.jeudi'); } },
  { code: 'FRIDAY', get libelle() { return traduire('ecran.agenda.vendredi'); } },
  { code: 'SATURDAY', get libelle() { return traduire('ecran.agenda.samedi'); } },
  { code: 'SUNDAY', get libelle() { return traduire('ecran.agenda.dimanche'); } },
] as const);

/**
 * Agenda unifié et planification des interventions (critères 5.2, 5.3 et 5.8 du Devis, ADR-0040) : sur un
 * jour ou une semaine, toutes les activités — visites, appels, téléconsultations, rencontres,
 * interventions conjointes, coordination — dans une seule liste par jour, chacune avec son mode écrit en
 * toutes lettres. Le pilotage y planifie, assigne, déplace et annule; les conflits de l'assignation
 * s'affichent dans le flux, jamais dans un panneau qui recouvrirait la liste.
 */
@Component({
  selector: 'ts-agenda',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DateRegionale, FormsModule, RouterLink, ConsignesSignalees, AvisDAffectationEncart],
  styles: [
    STYLES_DES_HORAIRES,
    `
      .occurrence[data-statut='ANNULEE'] .ligne__titre {
        text-decoration: line-through;
      }

      .occurrence[data-statut='ANNULEE'] {
        border-left-style: double;
      }

      .occurrence[data-statut='DEPLACEE'] {
        border-left-style: dashed;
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
        min-height: 5rem;
      }

      /* Critère 7.1 (ADR-0043) : la confirmation du service rendu s'ouvre de l'occurrence. */
      .lien-service {
        display: inline-flex;
        align-items: center;
        min-height: 44px;
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.agenda.agenda') }}</h1>
        <p class="ts-entete-page__precision">
          {{ t('ecran.agenda.visites-appels-teleconsultations-rencontres') }}
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <ts-avis-d-affectation />

    <section class="ts-carte" aria-labelledby="titre-agenda">
      <div class="ts-carte__entete">
        <h2 id="titre-agenda">{{ agenda()?.portee ?? t('ecran.agenda.agenda') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="barre">
          <div class="champ">
            <label for="agenda-vue">{{ t('ecran.agenda.affichage') }}</label>
            <select id="agenda-vue" class="ts-champ__controle" name="vue" [ngModel]="vue()"
                    (ngModelChange)="changerDeVue($event)">
              <option value="JOUR">{{ t('ecran.agenda.jour') }}</option>
              <option value="SEMAINE">{{ t('ecran.agenda.semaine') }}</option>
            </select>
          </div>
          @if (voitLesEquipes) {
            <div class="champ">
              <label for="agenda-portee">{{ t('ecran.agenda.agenda-2') }}</label>
              <select id="agenda-portee" class="ts-champ__controle" name="portee" [ngModel]="portee()"
                      (ngModelChange)="changerDePortee($event)">
                <option value="moi">{{ t('ecran.agenda.moi') }}</option>
                <option value="intervenant">{{ t('ecran.agenda.un-intervenant') }}</option>
                <option value="equipe">{{ t('ecran.agenda.une-equipe') }}</option>
              </select>
            </div>
            @if (portee() === 'intervenant') {
              <div class="champ">
                <label for="agenda-intervenant">{{ t('ecran.agenda.intervenant') }}</label>
                <select id="agenda-intervenant" class="ts-champ__controle" name="intervenant" [ngModel]="cible()"
                        (ngModelChange)="choisirLaCible($event)">
                  <option value="">{{ t('ecran.agenda.choisissez-un-intervenant') }}</option>
                  @for (membre of membres(); track membre) {
                    <option [value]="membre">{{ membre }}</option>
                  }
                </select>
              </div>
            }
            @if (portee() === 'equipe') {
              <div class="champ">
                <label for="agenda-equipe">{{ t('ecran.agenda.equipe') }}</label>
                <select id="agenda-equipe" class="ts-champ__controle" name="equipe" [ngModel]="cible()"
                        (ngModelChange)="choisirLaCible($event)">
                  <option value="">{{ t('ecran.agenda.choisissez-une-equipe') }}</option>
                  @for (equipe of equipes(); track equipe.identifiant) {
                    <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                  }
                </select>
              </div>
            }
          }
          <button type="button" class="ts-bouton" (click)="parcourir(-1)">{{ t('ecran.agenda.precedent') }}</button>
          <button type="button" class="ts-bouton" (click)="parcourir(0)">{{ t('ecran.agenda.aujourd-hui') }}</button>
          <button type="button" class="ts-bouton" (click)="parcourir(1)">{{ t('ecran.agenda.suivant') }}</button>
          @if (planifie) {
            <button type="button" class="ts-bouton ts-bouton--principal" [attr.aria-expanded]="planification()"
                    (click)="basculerLaPlanification()">{{ t('ecran.agenda.planifier-une-intervention') }}</button>
          }
        </div>

        @if (planification()) {
          <form class="formulaire" (ngSubmit)="planifier()" [attr.aria-label]="t('ecran.agenda.planifier-une-intervention')">
            <div class="grille">
              <div class="champ">
                <label for="plan-equipe">{{ t('ecran.agenda.equipe-responsable') }}</label>
                <select id="plan-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="saisie.equipe" required>
                  <option value="">{{ t('ecran.agenda.choisissez') }}</option>
                  @for (equipe of equipes(); track equipe.identifiant) {
                    <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="plan-mode">{{ t('ecran.agenda.mode') }}</label>
                <select id="plan-mode" class="ts-champ__controle" name="mode" [(ngModel)]="saisie.mode" required>
                  @for (mode of modes(); track mode.id) {
                    <option [value]="mode.id">{{ mode.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="plan-service">{{ t('ecran.agenda.service') }}</label>
                <select id="plan-service" class="ts-champ__controle" name="service" [(ngModel)]="saisie.service" required>
                  @for (service of services(); track service.id) {
                    <option [value]="service.id">{{ service.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="plan-priorite">{{ t('ecran.agenda.priorite') }}</label>
                <select id="plan-priorite" class="ts-champ__controle" name="priorite" [(ngModel)]="saisie.priorite" required>
                  @for (priorite of priorites(); track priorite.id) {
                    <option [value]="priorite.id">{{ priorite.libelle }}</option>
                  }
                </select>
              </div>
            </div>
            <div class="grille">
              <div class="champ">
                <label for="plan-recherche">{{ t('ecran.agenda.usager-facultatif-debut-du-nom') }}</label>
                <input id="plan-recherche" class="ts-champ__controle" type="search" name="recherche"
                       [(ngModel)]="recherche" (ngModelChange)="rechercher($event)" />
              </div>
              <div class="champ">
                <label for="plan-usager">{{ t('ecran.agenda.usager') }}</label>
                <select id="plan-usager" class="ts-champ__controle" name="usager" [(ngModel)]="saisie.usager"
                        (ngModelChange)="proposerLeLieu()">
                  <option value="">{{ t('ecran.agenda.aucun-rencontre-ou-coordination') }}</option>
                  @for (usager of usagers(); track usager.identifiant) {
                    <option [value]="usager.identifiant">{{ usager.nomAffichage }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="plan-lieu">{{ t('ecran.agenda.lieu') }}</label>
                <input id="plan-lieu" class="ts-champ__controle" type="text" name="lieu" [(ngModel)]="saisie.lieu"
                       required maxlength="300" [attr.aria-describedby]="lieuPropose() ? 'aide-plan-lieu' : null" />
                @if (lieuPropose(); as propose) {
                  <span id="aide-plan-lieu" class="ts-champ__aide">
                    {{ t('ecran.agenda.lieu-propose', { milieu: propose.milieu ?? '', depuis: (propose.depuis | date: 'longDate') }) }}
                  </span>
                }
              </div>
            </div>
            <div class="grille">
              <div class="champ">
                <label for="plan-jour">{{ t('ecran.agenda.premier-jour') }}</label>
                <input id="plan-jour" class="ts-champ__controle" type="date" name="premierJour"
                       [(ngModel)]="saisie.premierJour" (ngModelChange)="proposerLeLieu()" required />
              </div>
              <div class="champ">
                <label for="plan-fenetre-debut">{{ t('ecran.agenda.fenetre') }}</label>
                <input id="plan-fenetre-debut" class="ts-champ__controle" type="time" name="fenetreDebut"
                       [(ngModel)]="saisie.fenetreDebut" required />
              </div>
              <div class="champ">
                <label for="plan-fenetre-fin">{{ t('ecran.agenda.fenetre-2') }}</label>
                <input id="plan-fenetre-fin" class="ts-champ__controle" type="time" name="fenetreFin"
                       [(ngModel)]="saisie.fenetreFin" required />
              </div>
              <div class="champ">
                <label for="plan-duree">{{ t('ecran.agenda.duree-minutes') }}</label>
                <input id="plan-duree" class="ts-champ__controle" type="number" min="5" name="duree"
                       [(ngModel)]="saisie.dureeMinutes" required />
              </div>
            </div>
            <fieldset>
              <legend>{{ t('ecran.agenda.competences-requises') }}</legend>
              @for (competence of competences(); track competence.id) {
                <label class="case">
                  <input type="checkbox" [name]="'requise-' + competence.code"
                         [checked]="saisie.competences.includes(competence.id)"
                         (change)="basculer(saisie.competences, competence.id)" />
                  {{ competence.libelle }}
                </label>
              } @empty {
                <p class="aide">{{ t('ecran.agenda.aucune-competence-n-est-definie-a-l-ecran') }}</p>
              }
            </fieldset>
            <fieldset>
              <legend>{{ t('ecran.agenda.recurrence') }}</legend>
              <div class="grille">
                <div class="champ">
                  <label for="plan-frequence">{{ t('ecran.agenda.se-repete') }}</label>
                  <select id="plan-frequence" class="ts-champ__controle" name="frequence" [(ngModel)]="saisie.frequence">
                    <option value="">{{ t('ecran.agenda.non-intervention-unique') }}</option>
                    <option value="QUOTIDIENNE">{{ t('ecran.agenda.chaque-jour') }}</option>
                    <option value="HEBDOMADAIRE">{{ t('ecran.agenda.chaque-semaine') }}</option>
                  </select>
                </div>
                @if (saisie.frequence) {
                  <div class="champ">
                    <label for="plan-intervalle">{{ t('ecran.agenda.tous-les-jours-ou-semaines') }}</label>
                    <input id="plan-intervalle" class="ts-champ__controle" type="number" min="1" name="intervalle"
                           [(ngModel)]="saisie.intervalle" />
                  </div>
                  <div class="champ">
                    <label for="plan-nombre">{{ t('ecran.agenda.nombre-d-occurrences') }}</label>
                    <input id="plan-nombre" class="ts-champ__controle" type="number" min="1" max="200" name="nombre"
                           [(ngModel)]="saisie.nombre" />
                  </div>
                  <div class="champ">
                    <label for="plan-jusqu-au">{{ t('ecran.agenda.ou-jusqu') }}</label>
                    <input id="plan-jusqu-au" class="ts-champ__controle" type="date" name="jusquAu"
                           [(ngModel)]="saisie.jusquAu" />
                  </div>
                }
              </div>
              @if (saisie.frequence === 'HEBDOMADAIRE') {
                <div class="grille">
                  @for (jour of joursDeLaSemaine; track jour.code) {
                    <label class="case">
                      <input type="checkbox" [name]="'jour-' + jour.code" [checked]="saisie.jours.includes(jour.code)"
                             (change)="basculer(saisie.jours, jour.code)" />
                      {{ jour.libelle }}
                    </label>
                  }
                </div>
              }
            </fieldset>
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.agenda.planifier') }}</button>
              <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaPlanification()">{{ t('ecran.agenda.fermer') }}</button>
            </div>
          </form>
        }

        @if (agenda(); as a) {
          <p class="totaux">{{ t('ecran.agenda.du-au-heures-du-fuseau', { du: a.du, au: a.au, fuseau: a.fuseau }) }}</p>
          <ol class="jours" [attr.aria-label]="t('ecran.agenda.jours', { portee: a.portee })">
            @for (jour of a.jours; track jour.date) {
              <li class="ligne">
                <div class="ligne__principal">
                  <h3 class="jour__titre">{{ t('ecran.agenda.intervention', { jour: jour.libelle, occurrences: jour.occurrences.length }) }}</h3>
                  <ul class="liste" [attr.aria-label]="t('ecran.agenda.interventions', { jour: jour.libelle })">
                    @for (occ of jour.occurrences; track occ.identifiant) {
                      <li class="jour occurrence" [attr.data-statut]="occ.statut">
                        <div class="ligne__principal">
                          <p class="ligne__titre">{{ occ.debut }}–{{ occ.fin }} · {{ occ.mode.libelle }}</p>
                          <p class="statut">{{ occ.libelleStatut }}{{ occ.motifAnnulation ? ' : ' + occ.motifAnnulation : '' }}</p>
                          <p class="detail">
                            {{ t('ecran.agenda.priorite-2', { usager: occ.usager ? occ.usager.nom : t('ecran.agenda.sans-usager'), service: occ.service.libelle, priorite: occ.priorite.libelle, lieu: occ.lieu }) }}
                          </p>
                          <p class="detail">{{ t('ecran.agenda.equipe-participants', { equipe: occ.equipe.libelle, participants: participants(occ) }) }}</p>
                          <ts-consignes-signalees [consignes]="occ.consignes ?? []" />
                          @if (occ.competencesRequises.length) {
                            <p class="detail">{{ t('ecran.agenda.competences-requises-2', { competencesRequises: occ.competencesRequises.join(', ') }) }}</p>
                          }
                          <p class="ligne__meta">{{ occ.recurrence }}</p>
                          <a class="lien-service" [routerLink]="['/agenda/occurrences', occ.identifiant, 'service-rendu']"
                             [attr.aria-label]="t('ecran.agenda.service-rendu', { jour: occ.jour, debut: occ.debut, mode: occ.mode.libelle })">
                            {{ t('ecran.agenda.service-rendu-2') }}
                          </a>
                          @for (participant of occ.participants; track participant.intervenant) {
                            @if (participant.motifDAcceptation) {
                              <p class="ligne__meta">
                                {{ t('ecran.agenda.assigne-malgre-motif', { intervenant: participant.intervenant, avertissementsAcceptes: participant.avertissementsAcceptes.join(' ; '), motifDAcceptation: participant.motifDAcceptation }) }}
                              </p>
                            }
                          }
                        </div>
                        @if (planifie && occ.statut !== 'ANNULEE') {
                          <div class="actions">
                            <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert(occ, 'assigner')"
                                    (click)="ouvrir(occ, 'assigner')">{{ t('ecran.agenda.assigner') }}</button>
                            <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert(occ, 'deplacer')"
                                    (click)="ouvrir(occ, 'deplacer')">{{ t('ecran.agenda.deplacer') }}</button>
                            <button type="button" class="ts-bouton ts-bouton--discret"
                                    [attr.aria-expanded]="estOuvert(occ, 'annuler')"
                                    (click)="ouvrir(occ, 'annuler')">{{ t('ecran.agenda.annuler') }}</button>
                          </div>
                        }
                        @if (estOuvert(occ, 'assigner')) {
                          <form class="formulaire" (ngSubmit)="assigner(occ)" [attr.aria-label]="t('ecran.agenda.assigner-des-intervenants')">
                            <fieldset>
                              <legend>{{ t('ecran.agenda.intervenants-a-assigner') }}</legend>
                              @for (membre of membres(); track membre) {
                                <label class="case">
                                  <input type="checkbox" [name]="'assigne-' + membre" [checked]="choisis.includes(membre)"
                                         (change)="basculer(choisis, membre)" />
                                  {{ membre }}
                                </label>
                              }
                            </fieldset>
                            <label class="case">
                              <input type="checkbox" name="serie" [(ngModel)]="serie" />
                              {{ t('ecran.agenda.cette-occurrence-et-les-suivantes-de-la-serie') }}
                            </label>
                            @if (conflits().length) {
                              <div class="champ" role="alert">
                                <p class="statut">
                                  {{ t(bloquee() ? 'ecran.agenda.assignation-bloquee-par-la-regle' : 'ecran.agenda.avertissements-acceptez-les-en-donnant') }}
                                </p>
                                <ul class="conflits">
                                  @for (conflit of conflits(); track $index) {
                                    <li>{{ conflit.intervenant }} — {{ conflit.libelle }} ({{ conflit.detail }})</li>
                                  }
                                </ul>
                              </div>
                              @if (!bloquee()) {
                                <div class="champ">
                                  <label for="motif-acceptation">{{ t('ecran.agenda.motif-d-acceptation') }}</label>
                                  <textarea id="motif-acceptation" class="ts-champ__controle" name="motif"
                                            [(ngModel)]="motif" required></textarea>
                                </div>
                              }
                            }
                            <div class="actions">
                              <button type="submit" class="ts-bouton ts-bouton--principal">
                                {{ t(conflits().length && !bloquee() ? 'ecran.agenda.accepter-et-assigner' : 'ecran.agenda.assigner') }}
                              </button>
                            </div>
                          </form>
                        }
                        @if (estOuvert(occ, 'deplacer')) {
                          <form class="formulaire" (ngSubmit)="deplacer(occ)" [attr.aria-label]="t('ecran.agenda.deplacer-l-occurrence')">
                            <div class="champ">
                              <label for="nouveau-debut">{{ t('ecran.agenda.nouveau-debut') }}</label>
                              <input id="nouveau-debut" class="ts-champ__controle" type="datetime-local" name="debut"
                                     [(ngModel)]="nouveauDebut" required />
                            </div>
                            @if (conflits().length) {
                              <div class="champ" role="alert">
                                <ul class="conflits">
                                  @for (conflit of conflits(); track $index) {
                                    <li>{{ conflit.intervenant }} — {{ conflit.libelle }} ({{ conflit.detail }})</li>
                                  }
                                </ul>
                              </div>
                              @if (!bloquee()) {
                                <div class="champ">
                                  <label for="motif-deplacement">{{ t('ecran.agenda.motif-d-acceptation') }}</label>
                                  <textarea id="motif-deplacement" class="ts-champ__controle" name="motif"
                                            [(ngModel)]="motif"></textarea>
                                </div>
                              }
                            }
                            <div class="actions">
                              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.agenda.deplacer') }}</button>
                            </div>
                          </form>
                        }
                        @if (estOuvert(occ, 'annuler')) {
                          <form class="formulaire" (ngSubmit)="annuler(occ)" [attr.aria-label]="t('ecran.agenda.annuler-l-occurrence')">
                            <div class="champ">
                              <label for="motif-annulation">{{ t('ecran.agenda.motif-de-l-annulation') }}</label>
                              <input id="motif-annulation" class="ts-champ__controle" type="text" name="motif"
                                     [(ngModel)]="motif" required />
                            </div>
                            <div class="actions">
                              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.agenda.annuler-l-occurrence') }}</button>
                            </div>
                          </form>
                        }
                      </li>
                    } @empty {
                      <li class="vide">{{ t('ecran.agenda.aucune-intervention-ce-jour') }}</li>
                    }
                  </ul>
                </div>
              </li>
            }
          </ol>
        } @else {
          <p class="vide">{{ t(portee() === 'moi' ? 'ecran.agenda.chargement-de-l-agenda' : 'ecran.agenda.choisissez-qui-afficher') }}</p>
        }
      </div>
    </section>

    @if (gereLesCompetences && portee() === 'intervenant' && cible()) {
      <section class="ts-carte" aria-labelledby="titre-competences">
        <div class="ts-carte__entete">
          <h2 id="titre-competences">{{ t('ecran.agenda.competences-reconnues', { cible: cible() }) }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" [attr.aria-label]="t('ecran.agenda.competences-reconnues-2')">
            @for (competence of competencesDeLIntervenant()?.competences ?? []; track competence.id) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ competence.libelle }}</p>
                  <p class="ligne__meta">{{ t('ecran.agenda.reconnue', { attribueePar: competence.attribueePar }) }}</p>
                </div>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="retirer(competence.id)">
                  {{ t('ecran.agenda.retirer', { competence: competence.libelle }) }}
                </button>
              </li>
            } @empty {
              <li class="vide">{{ t('ecran.agenda.aucune-competence-reconnue') }}</li>
            }
          </ul>
          <form class="barre" (ngSubmit)="attribuer()" [attr.aria-label]="t('ecran.agenda.reconnaitre-une-competence')">
            <div class="champ">
              <label for="competence-a-reconnaitre">{{ t('ecran.agenda.competence') }}</label>
              <select id="competence-a-reconnaitre" class="ts-champ__controle" name="competence"
                      [(ngModel)]="competenceAReconnaitre">
                <option value="">{{ t('ecran.agenda.choisissez') }}</option>
                @for (competence of competences(); track competence.id) {
                  <option [value]="competence.id">{{ competence.libelle }}</option>
                }
              </select>
            </div>
            <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.agenda.reconnaitre') }}</button>
          </form>
        </div>
      </section>
    }
  `,
})
export class Agenda {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_AGENDA, ...LIBELLES_SERVICE_PLANIFICATION });
  private readonly service = inject(ServicePlanification);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly voitLesEquipes = this.contexte.possedeLaPermission('planification.equipe.consulter',
    'ROLE_TS_PILOTAGE');
  protected readonly planifie = this.contexte.possedeLaPermission('planification.interventions.planifier',
    'ROLE_TS_PILOTAGE');
  protected readonly gereLesCompetences = this.contexte.possedeLaPermission('planification.competences.gerer',
    'ROLE_TS_PILOTAGE');
  protected readonly joursDeLaSemaine = JOURS_DE_LA_SEMAINE(this.t);
  protected readonly participants = (valeur: Parameters<typeof participantsEnClair>[0]) => participantsEnClair(valeur, this.t);

  protected readonly vue = signal<Etendue>('SEMAINE');
  protected readonly portee = signal<Portee>('moi');
  protected readonly cible = signal('');
  protected readonly jour = signal<string | undefined>(undefined);
  protected readonly agenda = signal<VueAgenda | null>(null);
  protected readonly equipes = signal<readonly EquipeDePlanification[]>([]);
  protected readonly membres = computed(() =>
    [...new Set(this.equipes().flatMap((equipe) => equipe.membres))].sort());
  protected readonly modes = signal<readonly Choix[]>([]);
  protected readonly services = signal<readonly Choix[]>([]);
  protected readonly priorites = signal<readonly Choix[]>([]);
  protected readonly competences = signal<readonly Choix[]>([]);
  protected readonly usagers = signal<readonly UsagerTrouve[]>([]);
  protected readonly competencesDeLIntervenant = signal<CompetencesDeLIntervenant | null>(null);
  protected readonly planification = signal(false);
  protected readonly ouvert = signal<{ occurrence: string; geste: Geste } | null>(null);
  protected readonly conflits = signal<readonly Conflit[]>([]);
  protected readonly bloquee = signal(false);
  protected readonly annonce = signal('');
  /** Le lieu tiré du milieu de vie de l'usager choisi, au premier jour (addenda 1, Q15; ADR-0172). */
  protected readonly lieuPropose = signal<LieuParDefaut | null>(null);

  protected saisie = Agenda.saisieVide();
  protected recherche = '';
  protected choisis: string[] = [];
  protected serie = false;
  protected motif = '';
  protected nouveauDebut = '';
  protected competenceAReconnaitre = '';

  constructor() {
    void this.charger();
    void this.chargerLesListes();
  }

  private static saisieVide() {
    return {
      equipe: '', usager: '', mode: '', service: '', priorite: '', lieu: '', premierJour: '',
      fenetreDebut: '09:00', fenetreFin: '11:00', dureeMinutes: 45, competences: [] as string[],
      frequence: '' as '' | 'QUOTIDIENNE' | 'HEBDOMADAIRE', intervalle: 1, nombre: null as number | null,
      jusquAu: '', jours: [] as string[],
    };
  }

  protected async changerDeVue(vue: Etendue): Promise<void> {
    this.vue.set(vue);
    await this.charger();
  }

  protected async changerDePortee(portee: Portee): Promise<void> {
    this.portee.set(portee);
    this.cible.set('');
    this.agenda.set(null);
    if (portee === 'moi') {
      await this.charger();
    }
  }

  protected async choisirLaCible(cible: string): Promise<void> {
    this.cible.set(cible);
    await this.charger();
    if (this.portee() === 'intervenant' && cible && this.gereLesCompetences) {
      await this.chargerLesCompetences();
    }
  }

  protected async parcourir(sens: number): Promise<void> {
    const courant = this.agenda();
    this.jour.set(sens === 0 || !courant ? undefined : decaler(courant.du, this.vue(), sens));
    await this.charger();
  }

  protected basculerLaPlanification(): void {
    this.planification.set(!this.planification());
  }

  protected basculer(liste: string[], valeur: string): void {
    const indice = liste.indexOf(valeur);
    if (indice >= 0) {
      liste.splice(indice, 1);
    } else {
      liste.push(valeur);
    }
  }

  protected async rechercher(nom: string): Promise<void> {
    if (nom.trim().length < 2) {
      return;
    }
    try {
      this.usagers.set(await this.service.rechercherDesUsagers(nom));
    } catch {
      this.usagers.set([]);
    }
  }

  /**
   * Propose, pour l'usager choisi, l'adresse de son milieu de vie au premier jour : elle remplit le lieu s'il est vide
   * ou s'il tenait la proposition précédente; un lieu saisi à la main reste tel quel, au cas par cas.
   */
  protected async proposerLeLieu(): Promise<void> {
    const precedente = this.lieuPropose()?.adresse ?? null;
    const usager = this.saisie.usager;
    let propose: LieuParDefaut | null = null;
    if (usager) {
      try {
        propose = await this.service.lieuParDefaut(usager, this.saisie.premierJour || undefined);
      } catch {
        // L'intercepteur l'a dit; le lieu reste à saisir.
      }
    }
    const adresse = propose?.adresse ? propose : null;
    if (!this.saisie.lieu || this.saisie.lieu === precedente) {
      this.saisie.lieu = adresse?.adresse ?? '';
    }
    this.lieuPropose.set(adresse);
  }

  protected estOuvert(occurrence: Occurrence, geste: Geste): boolean {
    const ouvert = this.ouvert();
    return ouvert !== null && ouvert.occurrence === occurrence.identifiant && ouvert.geste === geste;
  }

  protected ouvrir(occurrence: Occurrence, geste: Geste): void {
    this.conflits.set([]);
    this.bloquee.set(false);
    this.motif = '';
    this.choisis = [];
    this.serie = false;
    this.nouveauDebut = occurrence.debutLocal;
    this.ouvert.set(this.estOuvert(occurrence, geste) ? null : { occurrence: occurrence.identifiant, geste });
  }

  protected async planifier(): Promise<void> {
    const s = this.saisie;
    await this.agir(() => this.service.planifier({
      equipe: s.equipe, usager: s.usager || null, service: s.service, mode: s.mode, priorite: s.priorite,
      lieu: s.lieu, dureeMinutes: Number(s.dureeMinutes), fenetreDebut: s.fenetreDebut, fenetreFin: s.fenetreFin,
      premierJour: s.premierJour, competences: s.competences, demande: null, plan: null,
      recurrence: s.frequence ? {
        frequence: s.frequence, intervalle: Number(s.intervalle) || 1, jours: s.jours,
        jusquAu: s.jusquAu || null, nombre: s.jusquAu ? null : Number(s.nombre) || null,
      } : null,
    }), this.t('ecran.agenda.intervention-planifiee'), () => {
      this.planification.set(false);
      this.saisie = Agenda.saisieVide();
      this.lieuPropose.set(null);
    });
  }

  protected async assigner(occurrence: Occurrence): Promise<void> {
    await this.agir(
      () => this.service.assigner(occurrence.identifiant, this.choisis, this.serie, texteOuRien(this.motif)),
      this.t('ecran.agenda.intervenants-assignes', { choisis: this.choisis.join(', ') }),
    );
  }

  protected async deplacer(occurrence: Occurrence): Promise<void> {
    await this.agir(() => this.service.deplacer(occurrence.identifiant, this.nouveauDebut, texteOuRien(this.motif)),
      this.t('ecran.agenda.occurrence-deplacee'));
  }

  protected async annuler(occurrence: Occurrence): Promise<void> {
    await this.agir(() => this.service.annuler(occurrence.identifiant, this.motif), this.t('ecran.agenda.occurrence-annulee'));
  }

  protected async attribuer(): Promise<void> {
    if (!this.competenceAReconnaitre) {
      return;
    }
    try {
      this.competencesDeLIntervenant.set(await this.service.attribuer(this.cible(), this.competenceAReconnaitre));
      this.competenceAReconnaitre = '';
      this.annonce.set(this.t('ecran.agenda.competence-reconnue'));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async retirer(competence: string): Promise<void> {
    try {
      this.competencesDeLIntervenant.set(await this.service.retirer(this.cible(), competence));
      this.annonce.set(this.t('ecran.agenda.competence-retiree'));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  private async agir(action: () => Promise<unknown>, message: string, apres?: () => void): Promise<void> {
    try {
      await action();
      apres?.();
      this.ouvert.set(null);
      this.conflits.set([]);
      this.notifications.succes(message);
      this.annonce.set(message);
      await this.charger();
    } catch (erreur) {
      const refus = refusDAssignation(erreur);
      if (refus) {
        this.conflits.set(refus.conflits);
        this.bloquee.set(refus.bloquee);
        this.annonce.set(this.t(refus.bloquee ? 'ecran.agenda.assignation-bloquee' : 'ecran.agenda.des-avertissements-attendent-un-motif'));
      }
    }
  }

  private async charger(): Promise<void> {
    try {
      if (this.portee() === 'moi') {
        this.agenda.set(await this.service.agenda(this.vue(), this.jour()));
      } else if (!this.cible()) {
        this.agenda.set(null);
      } else if (this.portee() === 'intervenant') {
        this.agenda.set(await this.service.agenda(this.vue(), this.jour(), this.cible()));
      } else {
        this.agenda.set(await this.service.agendaDeLEquipe(this.cible(), this.vue(), this.jour()));
      }
    } catch {
      this.agenda.set(null);
    }
  }

  private async chargerLesCompetences(): Promise<void> {
    try {
      this.competencesDeLIntervenant.set(await this.service.competences(this.cible()));
    } catch {
      this.competencesDeLIntervenant.set(null);
    }
  }

  private async chargerLesListes(): Promise<void> {
    if (!this.voitLesEquipes && !this.planifie) {
      return;
    }
    try {
      const [equipes, modes, services, priorites, competences] = await Promise.all([
        this.service.equipes(), this.service.referentiel(MODE_D_INTERVENTION), this.service.referentiel(SERVICE_OFFERT),
        this.service.referentiel(PRIORITE_D_INTERVENTION), this.service.referentiel(COMPETENCE),
      ]);
      this.equipes.set(equipes);
      this.modes.set(modes.filter((choix) => choix.active));
      this.services.set(services.filter((choix) => choix.active));
      this.priorites.set(priorites.filter((choix) => choix.active));
      this.competences.set(competences.filter((choix) => choix.active));
    } catch {
      this.equipes.set([]);
    }
  }
}
