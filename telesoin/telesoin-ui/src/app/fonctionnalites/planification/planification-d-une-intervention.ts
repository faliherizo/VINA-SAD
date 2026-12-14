import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  inject,
  input,
  output,
  signal,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Choix } from '../organisation/service-organisation';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { LIBELLES_PLANIFICATION_D_UNE_INTERVENTION } from './libelles-planification-d-une-intervention';
import { ChampAutocompletion, Suggestion } from '../../partage/champ-autocompletion';
import { EquipeDePlanification, LieuParDefaut, ServicePlanification } from './service-planification';

type Frequence = '' | 'QUOTIDIENNE' | 'HEBDOMADAIRE';

const JOURS = [
  ['MONDAY', 'ecran.planification-d-une-intervention.lundi'],
  ['TUESDAY', 'ecran.planification-d-une-intervention.mardi'],
  ['WEDNESDAY', 'ecran.planification-d-une-intervention.mercredi'],
  ['THURSDAY', 'ecran.planification-d-une-intervention.jeudi'],
  ['FRIDAY', 'ecran.planification-d-une-intervention.vendredi'],
  ['SATURDAY', 'ecran.planification-d-une-intervention.samedi'],
  ['SUNDAY', 'ecran.planification-d-une-intervention.dimanche'],
] as const;

/**
 * Le formulaire « Planifier une intervention » (critère 5.2, ADR-0040; US-575, maquette E09 ⑦), réorganisé en trois
 * groupes : **Quoi** (équipe responsable, mode, service, priorité, compétences requises), **Pour qui et où** (usager
 * facultatif, lieu proposé d'après le milieu de vie — addenda 1, Q15), **Quand** (premier jour, fenêtre, durée,
 * récurrence). Il s'insère dans le flux de la page, sous son bouton : aucune fenêtre superposée, aucun focus piégé;
 * le focus va à son premier champ à l'ouverture. Le refus du serveur est dit par l'intercepteur, saisie conservée.
 */
@Component({
  selector: 'ts-planification-d-une-intervention',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ChampAutocompletion, DateRegionale, FormsModule],
  styles: [STYLES_DES_HORAIRES, ':host { display: block; min-width: 0; }'],
  template: `
    <form class="formulaire" (ngSubmit)="planifier()" [attr.aria-label]="t('ecran.planification-d-une-intervention.titre')">
      <fieldset>
        <legend>{{ t('ecran.planification-d-une-intervention.quoi') }}</legend>
        <div class="ts-formulaire">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="plan-equipe">{{ t('ecran.planification-d-une-intervention.equipe-responsable') }}</label>
            <select id="plan-equipe" #premierChamp class="ts-champ__controle" name="equipe" [(ngModel)]="saisie.equipe" required>
              <option value="">{{ t('ecran.planification-d-une-intervention.choisissez') }}</option>
              @for (equipe of equipes(); track equipe.identifiant) {
                <option [value]="equipe.identifiant">{{ equipe.libelle }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="plan-mode">{{ t('ecran.planification-d-une-intervention.mode') }}</label>
            <select id="plan-mode" class="ts-champ__controle" name="mode" [(ngModel)]="saisie.mode" required>
              <option value="">{{ t('ecran.planification-d-une-intervention.choisissez') }}</option>
              @for (mode of modes(); track mode.id) {
                <option [value]="mode.id">{{ mode.libelle }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="plan-service">{{ t('ecran.planification-d-une-intervention.service') }}</label>
            <select id="plan-service" class="ts-champ__controle" name="service" [(ngModel)]="saisie.service" required>
              <option value="">{{ t('ecran.planification-d-une-intervention.choisissez') }}</option>
              @for (service of services(); track service.id) {
                <option [value]="service.id">{{ service.libelle }}</option>
              }
            </select>
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="plan-priorite">{{ t('ecran.planification-d-une-intervention.priorite') }}</label>
            <select id="plan-priorite" class="ts-champ__controle" name="priorite" [(ngModel)]="saisie.priorite" required>
              <option value="">{{ t('ecran.planification-d-une-intervention.choisissez') }}</option>
              @for (priorite of priorites(); track priorite.id) {
                <option [value]="priorite.id">{{ priorite.libelle }}</option>
              }
            </select>
          </div>
        </div>
        <fieldset>
          <legend>{{ t('ecran.planification-d-une-intervention.competences-requises') }}</legend>
          @for (competence of competences(); track competence.id) {
            <label class="case">
              <input type="checkbox" [name]="'requise-' + competence.code"
                     [checked]="saisie.competences.includes(competence.id)"
                     (change)="basculer(saisie.competences, competence.id)" />
              {{ competence.libelle }}
            </label>
          } @empty {
            <p class="aide">{{ t('ecran.planification-d-une-intervention.aucune-competence') }}</p>
          }
        </fieldset>
      </fieldset>

      <fieldset>
        <legend>{{ t('ecran.planification-d-une-intervention.pour-qui-et-ou') }}</legend>
        <div class="ts-formulaire">
          <!-- US-635 : l'usager se choisit dès trois caractères; sans choix, l'intervention n'en a pas. -->
          <ts-champ-autocompletion
            class="champ"
            identifiant="plan-usager"
            nom="usager"
            [intitule]="t('ecran.planification-d-une-intervention.usager-debut-du-nom')"
            [aide]="t('ecran.planification-d-une-intervention.sans-usager')"
            [afficherLeLibelle]="true"
            [rechercher]="chercherUnUsager"
            (valeurChange)="oublierLUsager()"
            (choisie)="choisirLUsager($event)"
          />
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="plan-lieu">{{ t('ecran.planification-d-une-intervention.lieu') }}</label>
            <input id="plan-lieu" class="ts-champ__controle" type="text" name="lieu" [(ngModel)]="saisie.lieu"
                   required maxlength="300" [attr.aria-describedby]="lieuPropose() ? 'aide-plan-lieu' : null" />
            @if (lieuPropose(); as propose) {
              <span id="aide-plan-lieu" class="ts-champ__aide">
                {{ t('ecran.planification-d-une-intervention.lieu-propose', { milieu: propose.milieu ?? '', depuis: (propose.depuis | date: 'longDate') ?? '' }) }}
              </span>
            }
          </div>
        </div>
      </fieldset>

      <fieldset>
        <legend>{{ t('ecran.planification-d-une-intervention.quand') }}</legend>
        <div class="ts-formulaire">
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="plan-jour">{{ t('ecran.planification-d-une-intervention.premier-jour') }}</label>
            <input id="plan-jour" class="ts-champ__controle" type="date" name="premierJour"
                   [(ngModel)]="saisie.premierJour" (ngModelChange)="proposerLeLieu()" required />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="plan-fenetre-debut">{{ t('ecran.planification-d-une-intervention.fenetre-debut') }}</label>
            <input id="plan-fenetre-debut" class="ts-champ__controle" type="time" name="fenetreDebut"
                   [(ngModel)]="saisie.fenetreDebut" required />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="plan-fenetre-fin">{{ t('ecran.planification-d-une-intervention.fenetre-fin') }}</label>
            <input id="plan-fenetre-fin" class="ts-champ__controle" type="time" name="fenetreFin"
                   [(ngModel)]="saisie.fenetreFin" required />
          </div>
          <div class="ts-champ">
            <label class="ts-champ__intitule" for="plan-duree">{{ t('ecran.planification-d-une-intervention.duree-minutes') }}</label>
            <input id="plan-duree" class="ts-champ__controle" type="number" min="5" name="duree"
                   [(ngModel)]="saisie.dureeMinutes" required />
          </div>
        </div>
        <fieldset>
          <legend>{{ t('ecran.planification-d-une-intervention.recurrence') }}</legend>
          <div class="ts-formulaire">
            <div class="ts-champ">
              <label class="ts-champ__intitule" for="plan-frequence">{{ t('ecran.planification-d-une-intervention.se-repete') }}</label>
              <select id="plan-frequence" class="ts-champ__controle" name="frequence" [(ngModel)]="saisie.frequence">
                <option value="">{{ t('ecran.planification-d-une-intervention.intervention-unique') }}</option>
                <option value="QUOTIDIENNE">{{ t('ecran.planification-d-une-intervention.chaque-jour') }}</option>
                <option value="HEBDOMADAIRE">{{ t('ecran.planification-d-une-intervention.chaque-semaine') }}</option>
              </select>
            </div>
            @if (saisie.frequence) {
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="plan-intervalle">{{ t('ecran.planification-d-une-intervention.intervalle') }}</label>
                <input id="plan-intervalle" class="ts-champ__controle" type="number" min="1" name="intervalle"
                       [(ngModel)]="saisie.intervalle" />
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="plan-nombre">{{ t('ecran.planification-d-une-intervention.nombre-d-occurrences') }}</label>
                <input id="plan-nombre" class="ts-champ__controle" type="number" min="1" max="200" name="nombre"
                       [(ngModel)]="saisie.nombre" />
              </div>
              <div class="ts-champ">
                <label class="ts-champ__intitule" for="plan-jusqu-au">{{ t('ecran.planification-d-une-intervention.jusqu-au') }}</label>
                <input id="plan-jusqu-au" class="ts-champ__controle" type="date" name="jusquAu" [(ngModel)]="saisie.jusquAu" />
              </div>
            }
          </div>
          @if (saisie.frequence === 'HEBDOMADAIRE') {
            <fieldset>
              <legend>{{ t('ecran.planification-d-une-intervention.jours-de-la-semaine') }}</legend>
              <div class="ts-formulaire">
                @for (jour of jours; track jour[0]) {
                  <label class="case">
                    <input type="checkbox" [name]="'jour-' + jour[0]" [checked]="saisie.jours.includes(jour[0])"
                           (change)="basculer(saisie.jours, jour[0])" />
                    {{ t(jour[1]) }}
                  </label>
                }
              </div>
            </fieldset>
          }
        </fieldset>
      </fieldset>

      <div class="actions">
        <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.planification-d-une-intervention.planifier') }}</button>
        <button type="button" class="ts-bouton ts-bouton--discret" (click)="fermer.emit()">{{ t('ecran.planification-d-une-intervention.fermer') }}</button>
      </div>
    </form>
  `,
})
export class PlanificationDUneIntervention {
  protected readonly t = libellesDeLEcran(LIBELLES_PLANIFICATION_D_UNE_INTERVENTION);
  private readonly service = inject(ServicePlanification);
  private readonly premierChamp = viewChild.required<ElementRef<HTMLSelectElement>>('premierChamp');

  readonly equipes = input<readonly EquipeDePlanification[]>([]);
  readonly modes = input<readonly Choix[]>([]);
  readonly services = input<readonly Choix[]>([]);
  readonly priorites = input<readonly Choix[]>([]);
  readonly competences = input<readonly Choix[]>([]);
  /** L'intervention est planifiée : le message à annoncer. */
  readonly planifiee = output<string>();
  readonly fermer = output<void>();

  protected readonly jours = JOURS;
  /** Le lieu tiré du milieu de vie de l'usager choisi, au premier jour (addenda 1, Q15; ADR-0172). */
  protected readonly lieuPropose = signal<LieuParDefaut | null>(null);
  protected saisie = {
    equipe: '', usager: '', mode: '', service: '', priorite: '', lieu: '', premierJour: '',
    fenetreDebut: '09:00', fenetreFin: '11:00', dureeMinutes: 45, competences: [] as string[],
    frequence: '' as Frequence, intervalle: 1, nombre: null as number | null, jusquAu: '', jours: [] as string[],
  };

  constructor() {
    afterNextRender(() => this.premierChamp().nativeElement.focus());
  }

  protected basculer(liste: string[], valeur: string): void {
    const indice = liste.indexOf(valeur);
    if (indice >= 0) {
      liste.splice(indice, 1);
    } else {
      liste.push(valeur);
    }
  }

  /** Les suggestions du registre, liées au service pour être passées telles quelles à la combobox. */
  protected readonly chercherUnUsager = (saisie: string): Promise<readonly Suggestion[]> =>
    this.service.suggererDesUsagers(saisie);

  /** Une saisie modifiée après un choix ne désigne plus personne : l'identifiant retenu s'efface avec elle. */
  protected oublierLUsager(): void {
    if (this.saisie.usager) {
      this.saisie.usager = '';
      void this.proposerLeLieu();
    }
  }

  protected choisirLUsager(suggestion: Suggestion): void {
    this.saisie.usager = suggestion.valeur;
    void this.proposerLeLieu();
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

  protected async planifier(): Promise<void> {
    const s = this.saisie;
    try {
      await this.service.planifier({
        equipe: s.equipe, usager: s.usager || null, service: s.service, mode: s.mode, priorite: s.priorite,
        lieu: s.lieu, dureeMinutes: Number(s.dureeMinutes), fenetreDebut: s.fenetreDebut, fenetreFin: s.fenetreFin,
        premierJour: s.premierJour, competences: s.competences, demande: null, plan: null,
        recurrence: s.frequence ? {
          frequence: s.frequence, intervalle: Number(s.intervalle) || 1, jours: s.jours,
          jusquAu: s.jusquAu || null, nombre: s.jusquAu ? null : Number(s.nombre) || null,
        } : null,
      });
      this.planifiee.emit(this.t('ecran.planification-d-une-intervention.intervention-planifiee'));
    } catch {
      // Le refus du serveur est affiché par l'intercepteur; la saisie reste telle quelle.
    }
  }
}
