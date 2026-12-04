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
  linkedSignal,
  output,
  viewChild,
} from '@angular/core';
import { FormsModule } from '@angular/forms';
import { RouterLink } from '@angular/router';

import { DateRegionale } from '../../noyau/formats-regionaux';
import { libellesDeLEcran } from '../../noyau/libelles';
import { ConsignesSignalees } from '../../partage/consignes-signalees';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { LIBELLES_OCCURRENCE_CHOISIE } from './libelles-occurrence-choisie';
import { LIBELLES_SERVICE_PLANIFICATION } from './libelles-service-planification';
import {
  Conflit,
  DeplacementConsigne,
  Occurrence,
  ServicePlanification,
  participantsEnClair,
  refusDAssignation,
  texteOuRien,
} from './service-planification';

export type GesteSurLOccurrence = 'assigner' | 'deplacer' | 'annuler';

/**
 * Le panneau de l'occurrence choisie (US-575, maquette E09 ⑥; ADR-0181, note 8) : service, usager, date et heures,
 * mode et priorité, lieu, équipe, participants, compétences, série, état et consignes de sécurité; gestes
 * « Assigner », « Déplacer », « Annuler », « Service rendu » et lien vers le dossier de l'usager. Il s'insère dans
 * le flux — à côté de la grille sur grand écran, dessous ailleurs — et ses formulaires aussi : aucune fenêtre ne
 * recouvre l'agenda. Les conflits d'assignation y restent affichés, avec le motif à donner ou le blocage — et, si le
 * serveur l'offre, la dérogation motivée qui le lève (US-585), par un geste exprès distinct de l'assignation.
 */
@Component({
  selector: 'ts-occurrence-choisie',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [ConsignesSignalees, DateRegionale, FormsModule, RouterLink],
  styles: [
    STYLES_DES_HORAIRES,
    `
      :host {
        display: block;
        min-width: 0;
      }

      .entete {
        display: flex;
        flex-wrap: wrap;
        gap: var(--ts-espace-2);
        align-items: center;
        justify-content: space-between;
      }

      h2 {
        margin: 0;
        overflow-wrap: anywhere;
      }

      h2:focus-visible {
        outline: 3px solid var(--ts-accent);
        outline-offset: 2px;
      }

      .proprietes {
        display: grid;
        grid-template-columns: minmax(0, 1fr);
        gap: var(--ts-espace-2);
        margin: 0 0 var(--ts-espace-3);
      }

      .proprietes dt {
        font-size: var(--ts-taille-s);
        font-weight: var(--ts-graisse-moyenne);
        color: var(--ts-texte-attenue);
      }

      .proprietes dd {
        margin: 0;
        overflow-wrap: anywhere;
      }

      .lien {
        display: inline-flex;
        align-items: center;
        min-height: 44px;
      }

      .conflits {
        margin: 0;
        padding-left: var(--ts-espace-4);
        overflow-wrap: anywhere;
      }

      textarea.ts-champ__controle {
        min-height: 5rem;
      }

      .deplacements h3 {
        margin: 0 0 var(--ts-espace-2);
        font-size: var(--ts-taille-m);
      }

      .deplacements p {
        margin: 0;
        overflow-wrap: anywhere;
      }

      /* Les cases des intervenants, hautes de 44 px, se touchaient : un écart les sépare (WCAG 2.5.8). */
      .case + .case {
        margin-top: var(--ts-espace-2);
      }
    `,
  ],
  template: `
    <section class="ts-carte" aria-labelledby="titre-occurrence-choisie">
      <div class="ts-carte__entete entete">
        <h2 id="titre-occurrence-choisie" tabindex="-1" #titre>{{ t('ecran.occurrence-choisie.titre', { service: occurrence().service.libelle }) }}</h2>
        <button type="button" class="ts-bouton ts-bouton--discret" [attr.aria-label]="t('ecran.occurrence-choisie.fermer-l-occurrence')"
                (click)="fermer.emit()">{{ t('ecran.occurrence-choisie.fermer') }}</button>
      </div>
      <div class="ts-carte__corps">
        <dl class="proprietes">
          <div>
            <dt>{{ t('ecran.occurrence-choisie.usager') }}</dt>
            <dd>{{ occurrence().usager?.nom ?? t('ecran.occurrence-choisie.sans-usager') }}</dd>
          </div>
          <div>
            <dt>{{ t('ecran.occurrence-choisie.quand') }}</dt>
            <dd>{{ t('ecran.occurrence-choisie.heures', { jour: (occurrence().jour + 'T12:00:00' | date: 'fullDate') ?? occurrence().jour, debut: occurrence().debut, fin: occurrence().fin, duree: occurrence().dureeMinutes }) }}</dd>
          </div>
          <div>
            <dt>{{ t('ecran.occurrence-choisie.mode-et-priorite') }}</dt>
            <dd>{{ t('ecran.occurrence-choisie.mode-priorite', { mode: occurrence().mode.libelle, priorite: occurrence().priorite.libelle }) }}</dd>
          </div>
          <div>
            <dt>{{ t('ecran.occurrence-choisie.lieu') }}</dt>
            <dd>{{ occurrence().lieu }}</dd>
          </div>
          <div>
            <dt>{{ t('ecran.occurrence-choisie.equipe') }}</dt>
            <dd>{{ occurrence().equipe.libelle }}</dd>
          </div>
          <div>
            <dt>{{ t('ecran.occurrence-choisie.participants') }}</dt>
            <dd>{{ participants() }}</dd>
          </div>
          <div>
            <dt>{{ t('ecran.occurrence-choisie.competences-requises') }}</dt>
            <dd>{{ occurrence().competencesRequises.length ? occurrence().competencesRequises.join(', ') : t('ecran.occurrence-choisie.aucune') }}</dd>
          </div>
          <div>
            <dt>{{ t('ecran.occurrence-choisie.serie') }}</dt>
            <dd>{{ occurrence().recurrence }}</dd>
          </div>
          <div>
            <dt>{{ t('ecran.occurrence-choisie.etat') }}</dt>
            <dd class="statut">{{ occurrence().libelleStatut }}{{ occurrence().motifAnnulation ? ' : ' + occurrence().motifAnnulation : '' }}</dd>
          </div>
        </dl>
        <ts-consignes-signalees [consignes]="occurrence().consignes ?? []" />
        @if (deplacements().length) {
          <section class="deplacements" aria-labelledby="titre-deplacements">
            <h3 id="titre-deplacements">{{ t('ecran.occurrence-choisie.deplacements') }}</h3>
            <ol class="conflits">
              @for (deplacement of deplacements(); track $index) {
                <li>
                  <p>{{ t('ecran.occurrence-choisie.deplacement', { le: deplacement.le, par: deplacement.par, quitte: deplacement.quitte, nouvelle: deplacement.nouvelle }) }}</p>
                  @if (deplacement.motif) {
                    <p>{{ t('ecran.occurrence-choisie.deplacement-motif', { motif: deplacement.motif }) }}</p>
                  }
                  @if (deplacement.derogation) {
                    <p class="statut">{{ t('ecran.occurrence-choisie.deplacement-par-derogation') }}</p>
                  }
                  @if (deplacement.conflits.length) {
                    <p class="ligne__meta">{{ t('ecran.occurrence-choisie.deplacement-conflits-acceptes') }}</p>
                    <ul class="conflits">
                      @for (conflit of deplacement.conflits; track $index) {
                        <li>{{ enClair(conflit) }}</li>
                      }
                    </ul>
                  }
                </li>
              }
            </ol>
          </section>
        }
        @for (participant of occurrence().participants; track participant.intervenant) {
          @if (participant.motifDAcceptation) {
            <p class="ligne__meta">
              {{ t('ecran.occurrence-choisie.assigne-malgre-motif', { intervenant: participant.intervenant, avertissementsAcceptes: participant.avertissementsAcceptes.join(' ; '), motifDAcceptation: participant.motifDAcceptation }) }}
            </p>
          }
        }

        <div class="actions" role="group" [attr.aria-label]="t('ecran.occurrence-choisie.gestes')">
          @if (planifie() && occurrence().statut !== 'ANNULEE') {
            <button type="button" class="ts-bouton" [attr.aria-expanded]="geste() === 'assigner'"
                    (click)="ouvrir('assigner')">{{ t('ecran.occurrence-choisie.assigner') }}</button>
            <button type="button" class="ts-bouton" [attr.aria-expanded]="geste() === 'deplacer'"
                    (click)="ouvrir('deplacer')">{{ t('ecran.occurrence-choisie.deplacer') }}</button>
            <button type="button" class="ts-bouton ts-bouton--discret" [attr.aria-expanded]="geste() === 'annuler'"
                    (click)="ouvrir('annuler')">{{ t('ecran.occurrence-choisie.annuler') }}</button>
          }
          <a class="ts-bouton lien" [routerLink]="['/agenda/occurrences', occurrence().identifiant, 'service-rendu']">{{ t('ecran.occurrence-choisie.service-rendu') }}</a>
          @if (occurrence().usager; as usager) {
            <a class="lien" [routerLink]="['/usagers', usager.identifiant]">{{ t('ecran.occurrence-choisie.ouvrir-le-dossier') }}</a>
          }
        </div>

        @if (geste() === 'assigner') {
          <form class="formulaire" (ngSubmit)="assigner()" [attr.aria-label]="t('ecran.occurrence-choisie.assigner-des-intervenants')">
            <fieldset>
              <legend>{{ t('ecran.occurrence-choisie.intervenants-a-assigner') }}</legend>
              @for (membre of membres(); track membre) {
                <label class="case">
                  <input type="checkbox" class="premier-champ" [name]="'assigne-' + membre" [checked]="choisis.includes(membre)"
                         (change)="basculer(membre)" />
                  {{ membre }}
                </label>
              }
            </fieldset>
            <label class="case">
              <input type="checkbox" name="serie" [(ngModel)]="serie" />
              {{ t('ecran.occurrence-choisie.serie-et-suivantes') }}
            </label>
            @if (sansChoix()) {
              <p class="statut" role="alert">{{ t('ecran.occurrence-choisie.choisissez-un-intervenant') }}</p>
            }
            @if (conflits().length) {
              <div class="champ" role="alert">
                <p class="statut">
                  {{ t(bloquee() ? 'ecran.occurrence-choisie.assignation-bloquee-par-la-regle' : 'ecran.occurrence-choisie.avertissements-acceptez-les') }}
                </p>
                <ul class="conflits">
                  @for (conflit of conflits(); track $index) {
                    <li>{{ enClair(conflit) }}</li>
                  }
                </ul>
              </div>
              @if (!bloquee()) {
                <div class="champ">
                  <label for="motif-acceptation">{{ t('ecran.occurrence-choisie.motif-d-acceptation') }}</label>
                  <textarea id="motif-acceptation" class="ts-champ__controle" name="motif" [(ngModel)]="motif" required></textarea>
                </div>
              } @else if (derogeable()) {
                <div class="champ">
                  <p id="aide-derogation-assignation" class="ligne__meta">{{ t('ecran.occurrence-choisie.derogation-possible') }}</p>
                  <label for="motif-derogation">{{ t('ecran.occurrence-choisie.motif-de-la-derogation') }}</label>
                  <textarea id="motif-derogation" class="ts-champ__controle" name="motif" [(ngModel)]="motif" required
                            aria-describedby="aide-derogation-assignation"></textarea>
                </div>
              }
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">
                {{ t(conflits().length && !bloquee() ? 'ecran.occurrence-choisie.accepter-et-assigner' : 'ecran.occurrence-choisie.assigner') }}
              </button>
              @if (bloquee() && derogeable()) {
                <button type="button" class="ts-bouton" (click)="assigner(true)">{{ t('ecran.occurrence-choisie.deroger-et-assigner') }}</button>
              }
            </div>
            @if (sansMotifDeDerogation()) {
              <p class="statut" role="alert">{{ t('ecran.occurrence-choisie.motif-de-derogation-obligatoire') }}</p>
            }
          </form>
        }
        @if (geste() === 'deplacer') {
          <form class="formulaire" (ngSubmit)="deplacer()" [attr.aria-label]="t('ecran.occurrence-choisie.deplacer-l-occurrence')">
            <div class="champ">
              <label for="nouveau-debut">{{ t('ecran.occurrence-choisie.nouveau-debut') }}</label>
              <input id="nouveau-debut" class="ts-champ__controle premier-champ" type="datetime-local" name="debut"
                     [(ngModel)]="nouveauDebut" required />
            </div>
            @if (conflits().length) {
              <div class="champ" role="alert">
                <ul class="conflits">
                  @for (conflit of conflits(); track $index) {
                    <li>{{ enClair(conflit) }}</li>
                  }
                </ul>
              </div>
              @if (!bloquee()) {
                <div class="champ">
                  <label for="motif-deplacement">{{ t('ecran.occurrence-choisie.motif-d-acceptation') }}</label>
                  <textarea id="motif-deplacement" class="ts-champ__controle" name="motif" [(ngModel)]="motif"></textarea>
                </div>
              } @else if (derogeable()) {
                <div class="champ">
                  <p id="aide-derogation-deplacement" class="ligne__meta">{{ t('ecran.occurrence-choisie.derogation-possible') }}</p>
                  <label for="motif-derogation-deplacement">{{ t('ecran.occurrence-choisie.motif-de-la-derogation') }}</label>
                  <textarea id="motif-derogation-deplacement" class="ts-champ__controle" name="motif" [(ngModel)]="motif" required
                            aria-describedby="aide-derogation-deplacement"></textarea>
                </div>
              }
            }
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.occurrence-choisie.deplacer') }}</button>
              @if (bloquee() && derogeable()) {
                <button type="button" class="ts-bouton" (click)="deplacer(true)">{{ t('ecran.occurrence-choisie.deroger-et-deplacer') }}</button>
              }
            </div>
            @if (sansMotifDeDerogation()) {
              <p class="statut" role="alert">{{ t('ecran.occurrence-choisie.motif-de-derogation-obligatoire') }}</p>
            }
          </form>
        }
        @if (geste() === 'annuler') {
          <form class="formulaire" (ngSubmit)="annuler()" [attr.aria-label]="t('ecran.occurrence-choisie.annuler-l-occurrence')">
            <div class="champ">
              <label for="motif-annulation">{{ t('ecran.occurrence-choisie.motif-de-l-annulation') }}</label>
              <input id="motif-annulation" class="ts-champ__controle premier-champ" type="text" name="motif"
                     [(ngModel)]="motif" required maxlength="500" />
            </div>
            <div class="actions">
              <button type="submit" class="ts-bouton ts-bouton--principal">{{ t('ecran.occurrence-choisie.annuler-l-occurrence') }}</button>
            </div>
          </form>
        }
      </div>
    </section>
  `,
})
export class OccurrenceChoisie {
  protected readonly t = libellesDeLEcran({ ...LIBELLES_OCCURRENCE_CHOISIE, ...LIBELLES_SERVICE_PLANIFICATION });
  private readonly service = inject(ServicePlanification);
  private readonly injecteur = inject(Injector);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly titre = viewChild.required<ElementRef<HTMLElement>>('titre');

  readonly occurrence = input.required<Occurrence>();
  /** Les intervenants que la personne peut assigner : les membres de ses équipes. */
  readonly membres = input<readonly string[]>([]);
  /** Planifier, assigner, déplacer et annuler exigent la permission de planifier. */
  readonly planifie = input(false);
  readonly fermer = output<void>();
  /** Un geste a réussi : l'agenda se relit et annonce le message. */
  readonly modifiee = output<string>();
  /** Un message à annoncer sans que l'agenda change (conflit, blocage). */
  readonly annonce = output<string>();

  /*
   * Le panneau sert d'une occurrence à l'autre : le geste ouvert et ses conflits reviennent à zéro quand on en choisit
   * une autre, sans quoi l'assignation de la précédente restait ouverte sur la nouvelle, avec ses conflits. Relue après
   * un geste, la même occurrence garde son état.
   */
  private readonly identifiant = computed(() => this.occurrence().identifiant);
  protected readonly geste = linkedSignal<string, GesteSurLOccurrence | null>({
    source: this.identifiant,
    computation: () => null,
  });
  protected readonly conflits = linkedSignal<string, readonly Conflit[]>({ source: this.identifiant, computation: () => [] });
  protected readonly bloquee = linkedSignal<string, boolean>({ source: this.identifiant, computation: () => false });
  /** Le serveur offre la dérogation (US-585) : la personne en a la permission, et un conflit bloque. */
  protected readonly derogeable = linkedSignal<string, boolean>({ source: this.identifiant, computation: () => false });
  protected readonly sansMotifDeDerogation = linkedSignal<string, boolean>({ source: this.identifiant, computation: () => false });
  protected readonly sansChoix = linkedSignal<string, boolean>({ source: this.identifiant, computation: () => false });
  /**
   * Les déplacements consignés (ADR-0184) : qui, quand, d'où vers où, et le motif qui accepte ses conflits. Lus pour
   * une occurrence déplacée seulement, et relus après un geste; vides le temps de la lecture, ou si elle échoue —
   * l'intercepteur affiche alors l'erreur.
   */
  protected readonly deplacements = linkedSignal<Occurrence, readonly DeplacementConsigne[]>({
    source: this.occurrence,
    computation: () => [],
  });

  constructor() {
    effect(() => {
      const occurrence = this.occurrence();
      if (occurrence.statut === 'DEPLACEE') {
        this.service.deplacements(occurrence.identifiant)
          .then((lus) => {
            // Une autre occurrence choisie entre-temps ne reçoit pas les déplacements de la précédente.
            if (this.occurrence() === occurrence) {
              this.deplacements.set(lus);
            }
          })
          .catch(() => undefined);
      }
    });
  }

  protected choisis: string[] = [];
  protected serie = false;
  protected motif = '';
  protected nouveauDebut = '';

  /** Le focus au titre du panneau, à son ouverture (maquette E09, règle commune 2). */
  focaliser(): void {
    this.titre().nativeElement.focus();
  }

  protected participants(): string {
    return participantsEnClair(this.occurrence(), this.t);
  }

  protected enClair(conflit: Conflit): string {
    return this.t('ecran.occurrence-choisie.conflit', { intervenant: conflit.intervenant, libelle: conflit.libelle, detail: conflit.detail });
  }

  protected ouvrir(geste: GesteSurLOccurrence): void {
    this.conflits.set([]);
    this.bloquee.set(false);
    this.derogeable.set(false);
    this.sansMotifDeDerogation.set(false);
    this.sansChoix.set(false);
    this.motif = '';
    this.choisis = [];
    this.serie = false;
    this.nouveauDebut = this.occurrence().debutLocal;
    const ouvert = this.geste() === geste ? null : geste;
    this.geste.set(ouvert);
    if (ouvert) {
      afterNextRender(() => this.hote.nativeElement.querySelector<HTMLElement>('.premier-champ')?.focus(),
        { injector: this.injecteur });
    }
  }

  protected basculer(membre: string): void {
    this.choisis = this.choisis.includes(membre)
      ? this.choisis.filter((un) => un !== membre)
      : [...this.choisis, membre];
  }

  /** `derogation` : le geste exprès « Déroger et … » (US-585), qui exige un motif avant de partir. */
  protected async assigner(derogation = false): Promise<void> {
    this.sansChoix.set(this.choisis.length === 0);
    if (this.sansChoix() || !this.motifDeDerogationDonne(derogation)) {
      return;
    }
    const choisis = [...this.choisis];
    await this.agir(
      () => this.service.assigner(this.occurrence().identifiant, choisis, this.serie, texteOuRien(this.motif), derogation),
      this.t(derogation ? 'ecran.occurrence-choisie.assignes-par-derogation' : 'ecran.occurrence-choisie.intervenants-assignes',
        { choisis: choisis.join(', ') }),
    );
  }

  protected async deplacer(derogation = false): Promise<void> {
    if (!this.motifDeDerogationDonne(derogation)) {
      return;
    }
    await this.agir(
      () => this.service.deplacer(this.occurrence().identifiant, this.nouveauDebut, texteOuRien(this.motif), derogation),
      this.t(derogation ? 'ecran.occurrence-choisie.deplacee-par-derogation' : 'ecran.occurrence-choisie.occurrence-deplacee'));
  }

  /** Une dérogation sans motif ne part pas : l'erreur dit quoi corriger, à côté du champ. */
  private motifDeDerogationDonne(derogation: boolean): boolean {
    this.sansMotifDeDerogation.set(derogation && !texteOuRien(this.motif));
    return !this.sansMotifDeDerogation();
  }

  protected async annuler(): Promise<void> {
    await this.agir(() => this.service.annuler(this.occurrence().identifiant, this.motif),
      this.t('ecran.occurrence-choisie.occurrence-annulee'));
  }

  private async agir(action: () => Promise<unknown>, message: string): Promise<void> {
    try {
      await action();
      this.geste.set(null);
      this.conflits.set([]);
      this.derogeable.set(false);
      this.modifiee.emit(message);
    } catch (erreur) {
      // Un autre refus que le conflit est affiché par l'intercepteur, saisie conservée.
      const refus = refusDAssignation(erreur);
      if (refus) {
        this.conflits.set(refus.conflits);
        this.bloquee.set(refus.bloquee);
        this.derogeable.set(refus.derogeable);
        this.annonce.emit(this.t(annonceDuRefus(refus.bloquee, refus.derogeable)));
      }
    }
  }
}

function annonceDuRefus(bloquee: boolean, derogeable: boolean): keyof typeof LIBELLES_OCCURRENCE_CHOISIE {
  if (!bloquee) {
    return 'ecran.occurrence-choisie.des-avertissements-attendent-un-motif';
  }
  return derogeable ? 'ecran.occurrence-choisie.assignation-bloquee-derogeable' : 'ecran.occurrence-choisie.assignation-bloquee';
}
