import { ChangeDetectionStrategy, Component, computed, inject, signal } from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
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

type Portee = 'moi' | 'intervenant' | 'equipe';
type Geste = 'assigner' | 'deplacer' | 'annuler';

const JOURS_DE_LA_SEMAINE = [
  { code: 'MONDAY', libelle: 'Lundi' },
  { code: 'TUESDAY', libelle: 'Mardi' },
  { code: 'WEDNESDAY', libelle: 'Mercredi' },
  { code: 'THURSDAY', libelle: 'Jeudi' },
  { code: 'FRIDAY', libelle: 'Vendredi' },
  { code: 'SATURDAY', libelle: 'Samedi' },
  { code: 'SUNDAY', libelle: 'Dimanche' },
] as const;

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
  imports: [FormsModule, RouterLink, ConsignesSignalees, AvisDAffectationEncart],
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
        <h1>Agenda</h1>
        <p class="ts-entete-page__precision">
          Visites, appels, téléconsultations, rencontres, interventions conjointes et coordination, dans un même
          agenda, en heures de l'établissement.
        </p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <ts-avis-d-affectation />

    <section class="ts-carte" aria-labelledby="titre-agenda">
      <div class="ts-carte__entete">
        <h2 id="titre-agenda">{{ agenda()?.portee ?? 'Agenda' }}</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="barre">
          <div class="champ">
            <label for="agenda-vue">Affichage</label>
            <select id="agenda-vue" class="ts-champ__controle" name="vue" [ngModel]="vue()"
                    (ngModelChange)="changerDeVue($event)">
              <option value="JOUR">Jour</option>
              <option value="SEMAINE">Semaine</option>
            </select>
          </div>
          @if (voitLesEquipes) {
            <div class="champ">
              <label for="agenda-portee">Agenda de</label>
              <select id="agenda-portee" class="ts-champ__controle" name="portee" [ngModel]="portee()"
                      (ngModelChange)="changerDePortee($event)">
                <option value="moi">Moi</option>
                <option value="intervenant">Un intervenant</option>
                <option value="equipe">Une équipe</option>
              </select>
            </div>
            @if (portee() === 'intervenant') {
              <div class="champ">
                <label for="agenda-intervenant">Intervenant</label>
                <select id="agenda-intervenant" class="ts-champ__controle" name="intervenant" [ngModel]="cible()"
                        (ngModelChange)="choisirLaCible($event)">
                  <option value="">— Choisissez un intervenant —</option>
                  @for (membre of membres(); track membre) {
                    <option [value]="membre">{{ membre }}</option>
                  }
                </select>
              </div>
            }
            @if (portee() === 'equipe') {
              <div class="champ">
                <label for="agenda-equipe">Équipe</label>
                <select id="agenda-equipe" class="ts-champ__controle" name="equipe" [ngModel]="cible()"
                        (ngModelChange)="choisirLaCible($event)">
                  <option value="">— Choisissez une équipe —</option>
                  @for (equipe of equipes(); track equipe.identifiant) {
                    <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                  }
                </select>
              </div>
            }
          }
          <button type="button" class="ts-bouton" (click)="parcourir(-1)">Précédent</button>
          <button type="button" class="ts-bouton" (click)="parcourir(0)">Aujourd'hui</button>
          <button type="button" class="ts-bouton" (click)="parcourir(1)">Suivant</button>
          @if (planifie) {
            <button type="button" class="ts-bouton ts-bouton--principal" [attr.aria-expanded]="planification()"
                    (click)="basculerLaPlanification()">Planifier une intervention</button>
          }
        </div>

        @if (planification()) {
          <form class="formulaire" (ngSubmit)="planifier()" aria-label="Planifier une intervention">
            <div class="grille">
              <div class="champ">
                <label for="plan-equipe">Équipe responsable</label>
                <select id="plan-equipe" class="ts-champ__controle" name="equipe" [(ngModel)]="saisie.equipe" required>
                  <option value="">— Choisissez —</option>
                  @for (equipe of equipes(); track equipe.identifiant) {
                    <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="plan-mode">Mode</label>
                <select id="plan-mode" class="ts-champ__controle" name="mode" [(ngModel)]="saisie.mode" required>
                  @for (mode of modes(); track mode.id) {
                    <option [value]="mode.id">{{ mode.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="plan-service">Service</label>
                <select id="plan-service" class="ts-champ__controle" name="service" [(ngModel)]="saisie.service" required>
                  @for (service of services(); track service.id) {
                    <option [value]="service.id">{{ service.libelle }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="plan-priorite">Priorité</label>
                <select id="plan-priorite" class="ts-champ__controle" name="priorite" [(ngModel)]="saisie.priorite" required>
                  @for (priorite of priorites(); track priorite.id) {
                    <option [value]="priorite.id">{{ priorite.libelle }}</option>
                  }
                </select>
              </div>
            </div>
            <div class="grille">
              <div class="champ">
                <label for="plan-recherche">Usager (facultatif) : début du nom</label>
                <input id="plan-recherche" class="ts-champ__controle" type="search" name="recherche"
                       [(ngModel)]="recherche" (ngModelChange)="rechercher($event)" />
              </div>
              <div class="champ">
                <label for="plan-usager">Usager</label>
                <select id="plan-usager" class="ts-champ__controle" name="usager" [(ngModel)]="saisie.usager">
                  <option value="">Aucun (rencontre ou coordination)</option>
                  @for (usager of usagers(); track usager.identifiant) {
                    <option [value]="usager.identifiant">{{ usager.nomAffichage }}</option>
                  }
                </select>
              </div>
              <div class="champ">
                <label for="plan-lieu">Lieu</label>
                <input id="plan-lieu" class="ts-champ__controle" type="text" name="lieu" [(ngModel)]="saisie.lieu"
                       required maxlength="300" />
              </div>
            </div>
            <div class="grille">
              <div class="champ">
                <label for="plan-jour">Premier jour</label>
                <input id="plan-jour" class="ts-champ__controle" type="date" name="premierJour"
                       [(ngModel)]="saisie.premierJour" required />
              </div>
              <div class="champ">
                <label for="plan-fenetre-debut">Fenêtre : de</label>
                <input id="plan-fenetre-debut" class="ts-champ__controle" type="time" name="fenetreDebut"
                       [(ngModel)]="saisie.fenetreDebut" required />
              </div>
              <div class="champ">
                <label for="plan-fenetre-fin">Fenêtre : à</label>
                <input id="plan-fenetre-fin" class="ts-champ__controle" type="time" name="fenetreFin"
                       [(ngModel)]="saisie.fenetreFin" required />
              </div>
              <div class="champ">
                <label for="plan-duree">Durée (minutes)</label>
                <input id="plan-duree" class="ts-champ__controle" type="number" min="5" name="duree"
                       [(ngModel)]="saisie.dureeMinutes" required />
              </div>
            </div>
            <fieldset>
              <legend>Compétences requises</legend>
              @for (competence of competences(); track competence.id) {
                <label class="case">
                  <input type="checkbox" [name]="'requise-' + competence.code"
                         [checked]="saisie.competences.includes(competence.id)"
                         (change)="basculer(saisie.competences, competence.id)" />
                  {{ competence.libelle }}
                </label>
              } @empty {
                <p class="aide">Aucune compétence n'est définie à l'écran Référentiels.</p>
              }
            </fieldset>
            <fieldset>
              <legend>Récurrence</legend>
              <div class="grille">
                <div class="champ">
                  <label for="plan-frequence">Se répète</label>
                  <select id="plan-frequence" class="ts-champ__controle" name="frequence" [(ngModel)]="saisie.frequence">
                    <option value="">Non : intervention unique</option>
                    <option value="QUOTIDIENNE">Chaque jour</option>
                    <option value="HEBDOMADAIRE">Chaque semaine</option>
                  </select>
                </div>
                @if (saisie.frequence) {
                  <div class="champ">
                    <label for="plan-intervalle">Tous les (jours ou semaines)</label>
                    <input id="plan-intervalle" class="ts-champ__controle" type="number" min="1" name="intervalle"
                           [(ngModel)]="saisie.intervalle" />
                  </div>
                  <div class="champ">
                    <label for="plan-nombre">Nombre d'occurrences</label>
                    <input id="plan-nombre" class="ts-champ__controle" type="number" min="1" max="200" name="nombre"
                           [(ngModel)]="saisie.nombre" />
                  </div>
                  <div class="champ">
                    <label for="plan-jusqu-au">Ou jusqu'au</label>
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
              <button type="submit" class="ts-bouton ts-bouton--principal">Planifier</button>
              <button type="button" class="ts-bouton ts-bouton--discret" (click)="basculerLaPlanification()">Fermer</button>
            </div>
          </form>
        }

        @if (agenda(); as a) {
          <p class="totaux">Du {{ a.du }} au {{ a.au }} · heures du fuseau {{ a.fuseau }}</p>
          <ol class="jours" [attr.aria-label]="'Jours de ' + a.portee">
            @for (jour of a.jours; track jour.date) {
              <li class="ligne">
                <div class="ligne__principal">
                  <h3 class="jour__titre">{{ jour.libelle }} — {{ jour.occurrences.length }} intervention(s)</h3>
                  <ul class="liste" [attr.aria-label]="'Interventions, ' + jour.libelle">
                    @for (occ of jour.occurrences; track occ.identifiant) {
                      <li class="jour occurrence" [attr.data-statut]="occ.statut">
                        <div class="ligne__principal">
                          <p class="ligne__titre">{{ occ.debut }}–{{ occ.fin }} · {{ occ.mode.libelle }}</p>
                          <p class="statut">{{ occ.libelleStatut }}{{ occ.motifAnnulation ? ' : ' + occ.motifAnnulation : '' }}</p>
                          <p class="detail">
                            {{ occ.usager ? occ.usager.nom : 'Sans usager' }} · {{ occ.service.libelle }} · priorité
                            {{ occ.priorite.libelle }} · {{ occ.lieu }}
                          </p>
                          <p class="detail">Équipe : {{ occ.equipe.libelle }} · participants : {{ participants(occ) }}</p>
                          <ts-consignes-signalees [consignes]="occ.consignes ?? []" />
                          @if (occ.competencesRequises.length) {
                            <p class="detail">Compétences requises : {{ occ.competencesRequises.join(', ') }}</p>
                          }
                          <p class="ligne__meta">{{ occ.recurrence }}</p>
                          <a class="lien-service" [routerLink]="['/agenda/occurrences', occ.identifiant, 'service-rendu']"
                             [attr.aria-label]="'Service rendu, ' + occ.jour + ' ' + occ.debut + ', ' + occ.mode.libelle">
                            Service rendu
                          </a>
                          @for (participant of occ.participants; track participant.intervenant) {
                            @if (participant.motifDAcceptation) {
                              <p class="ligne__meta">
                                {{ participant.intervenant }} assigné malgré : {{ participant.avertissementsAcceptes.join(' ; ') }}
                                — motif : {{ participant.motifDAcceptation }}
                              </p>
                            }
                          }
                        </div>
                        @if (planifie && occ.statut !== 'ANNULEE') {
                          <div class="actions">
                            <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert(occ, 'assigner')"
                                    (click)="ouvrir(occ, 'assigner')">Assigner</button>
                            <button type="button" class="ts-bouton" [attr.aria-expanded]="estOuvert(occ, 'deplacer')"
                                    (click)="ouvrir(occ, 'deplacer')">Déplacer</button>
                            <button type="button" class="ts-bouton ts-bouton--discret"
                                    [attr.aria-expanded]="estOuvert(occ, 'annuler')"
                                    (click)="ouvrir(occ, 'annuler')">Annuler</button>
                          </div>
                        }
                        @if (estOuvert(occ, 'assigner')) {
                          <form class="formulaire" (ngSubmit)="assigner(occ)" aria-label="Assigner des intervenants">
                            <fieldset>
                              <legend>Intervenants à assigner</legend>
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
                              Cette occurrence et les suivantes de la série
                            </label>
                            @if (conflits().length) {
                              <div class="champ" role="alert">
                                <p class="statut">
                                  {{ bloquee() ? 'Assignation bloquée par la règle de l’établissement :' : 'Avertissements : acceptez-les en donnant un motif.' }}
                                </p>
                                <ul class="conflits">
                                  @for (conflit of conflits(); track $index) {
                                    <li>{{ conflit.intervenant }} — {{ conflit.libelle }} ({{ conflit.detail }})</li>
                                  }
                                </ul>
                              </div>
                              @if (!bloquee()) {
                                <div class="champ">
                                  <label for="motif-acceptation">Motif d'acceptation</label>
                                  <textarea id="motif-acceptation" class="ts-champ__controle" name="motif"
                                            [(ngModel)]="motif" required></textarea>
                                </div>
                              }
                            }
                            <div class="actions">
                              <button type="submit" class="ts-bouton ts-bouton--principal">
                                {{ conflits().length && !bloquee() ? 'Accepter et assigner' : 'Assigner' }}
                              </button>
                            </div>
                          </form>
                        }
                        @if (estOuvert(occ, 'deplacer')) {
                          <form class="formulaire" (ngSubmit)="deplacer(occ)" aria-label="Déplacer l'occurrence">
                            <div class="champ">
                              <label for="nouveau-debut">Nouveau début</label>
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
                                  <label for="motif-deplacement">Motif d'acceptation</label>
                                  <textarea id="motif-deplacement" class="ts-champ__controle" name="motif"
                                            [(ngModel)]="motif"></textarea>
                                </div>
                              }
                            }
                            <div class="actions">
                              <button type="submit" class="ts-bouton ts-bouton--principal">Déplacer</button>
                            </div>
                          </form>
                        }
                        @if (estOuvert(occ, 'annuler')) {
                          <form class="formulaire" (ngSubmit)="annuler(occ)" aria-label="Annuler l'occurrence">
                            <div class="champ">
                              <label for="motif-annulation">Motif de l'annulation</label>
                              <input id="motif-annulation" class="ts-champ__controle" type="text" name="motif"
                                     [(ngModel)]="motif" required />
                            </div>
                            <div class="actions">
                              <button type="submit" class="ts-bouton ts-bouton--principal">Annuler l'occurrence</button>
                            </div>
                          </form>
                        }
                      </li>
                    } @empty {
                      <li class="vide">Aucune intervention ce jour-là.</li>
                    }
                  </ul>
                </div>
              </li>
            }
          </ol>
        } @else {
          <p class="vide">{{ portee() === 'moi' ? 'Chargement de l’agenda…' : 'Choisissez qui afficher.' }}</p>
        }
      </div>
    </section>

    @if (gereLesCompetences && portee() === 'intervenant' && cible()) {
      <section class="ts-carte" aria-labelledby="titre-competences">
        <div class="ts-carte__entete">
          <h2 id="titre-competences">Compétences reconnues à {{ cible() }}</h2>
        </div>
        <div class="ts-carte__corps">
          <ul class="liste" aria-label="Compétences reconnues">
            @for (competence of competencesDeLIntervenant()?.competences ?? []; track competence.id) {
              <li class="ligne">
                <div class="ligne__principal">
                  <p class="ligne__titre">{{ competence.libelle }}</p>
                  <p class="ligne__meta">Reconnue par {{ competence.attribueePar }}</p>
                </div>
                <button type="button" class="ts-bouton ts-bouton--discret" (click)="retirer(competence.id)">
                  Retirer {{ competence.libelle }}
                </button>
              </li>
            } @empty {
              <li class="vide">Aucune compétence reconnue.</li>
            }
          </ul>
          <form class="barre" (ngSubmit)="attribuer()" aria-label="Reconnaître une compétence">
            <div class="champ">
              <label for="competence-a-reconnaitre">Compétence</label>
              <select id="competence-a-reconnaitre" class="ts-champ__controle" name="competence"
                      [(ngModel)]="competenceAReconnaitre">
                <option value="">— Choisissez —</option>
                @for (competence of competences(); track competence.id) {
                  <option [value]="competence.id">{{ competence.libelle }}</option>
                }
              </select>
            </div>
            <button type="submit" class="ts-bouton ts-bouton--principal">Reconnaître</button>
          </form>
        </div>
      </section>
    }
  `,
})
export class Agenda {
  private readonly service = inject(ServicePlanification);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);

  protected readonly voitLesEquipes = this.contexte.possedeLaPermission('planification.equipe.consulter',
    'ROLE_TS_PILOTAGE');
  protected readonly planifie = this.contexte.possedeLaPermission('planification.interventions.planifier',
    'ROLE_TS_PILOTAGE');
  protected readonly gereLesCompetences = this.contexte.possedeLaPermission('planification.competences.gerer',
    'ROLE_TS_PILOTAGE');
  protected readonly joursDeLaSemaine = JOURS_DE_LA_SEMAINE;
  protected readonly participants = participantsEnClair;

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
    }), 'Intervention planifiée.', () => {
      this.planification.set(false);
      this.saisie = Agenda.saisieVide();
    });
  }

  protected async assigner(occurrence: Occurrence): Promise<void> {
    await this.agir(
      () => this.service.assigner(occurrence.identifiant, this.choisis, this.serie, texteOuRien(this.motif)),
      `Intervenants assignés : ${this.choisis.join(', ')}.`,
    );
  }

  protected async deplacer(occurrence: Occurrence): Promise<void> {
    await this.agir(() => this.service.deplacer(occurrence.identifiant, this.nouveauDebut, texteOuRien(this.motif)),
      'Occurrence déplacée.');
  }

  protected async annuler(occurrence: Occurrence): Promise<void> {
    await this.agir(() => this.service.annuler(occurrence.identifiant, this.motif), 'Occurrence annulée.');
  }

  protected async attribuer(): Promise<void> {
    if (!this.competenceAReconnaitre) {
      return;
    }
    try {
      this.competencesDeLIntervenant.set(await this.service.attribuer(this.cible(), this.competenceAReconnaitre));
      this.competenceAReconnaitre = '';
      this.annonce.set('Compétence reconnue.');
    } catch {
      // Le refus du serveur est affiché par l'intercepteur.
    }
  }

  protected async retirer(competence: string): Promise<void> {
    try {
      this.competencesDeLIntervenant.set(await this.service.retirer(this.cible(), competence));
      this.annonce.set('Compétence retirée.');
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
        this.annonce.set(refus.bloquee ? 'Assignation bloquée.' : 'Des avertissements attendent un motif.');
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
