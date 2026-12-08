import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  inject,
  signal,
  viewChild,
} from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { FormsModule } from '@angular/forms';
import { ActivatedRoute, Router } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { Choix } from '../organisation/service-organisation';
import { STYLES_DES_HORAIRES } from '../horaires/styles-horaires';
import { AnomaliesARegler } from './anomalies-a-regler';
import { VueAnomalie } from './anomalies-de-planification';
import { AvisDAffectationEncart } from './avis-d-affectation';
import { CompetencesDeLIntervenantEncart } from './competences-de-l-intervenant';
import { EcheancesDesCompetences } from './echeances-des-competences';
import { GrilleDeLAgenda } from './grille-de-l-agenda';
import { LIBELLES_AGENDA } from './libelles-agenda';
import { OccurrenceChoisie } from './occurrence-choisie';
import { PlanificationDUneIntervention } from './planification-d-une-intervention';
import {
  Agenda as VueAgenda,
  COMPETENCE,
  EquipeDePlanification,
  Etendue,
  MODE_D_INTERVENTION,
  Occurrence,
  PRIORITE_D_INTERVENTION,
  SERVICE_OFFERT,
  ServicePlanification,
  decaler,
} from './service-planification';

type Portee = 'moi' | 'intervenant' | 'equipe';

/** Le paramètre d'adresse qui désigne l'occurrence ouverte (Q-E01-2) : `/agenda?occurrence=<identifiant>`. */
export const PARAMETRE_OCCURRENCE = 'occurrence';

/**
 * Agenda et planification (critères 5.2, 5.3, 5.5, 5.8 et 5.11 du Devis, ADR-0040; US-575, maquette E09, ADR-0181
 * note 8). Une barre d'affichage (Jour ou Semaine en boutons bascule, agenda de soi, d'un intervenant ou d'une
 * équipe, période), une grille en colonnes nommées — « À assigner » puis un intervenant dans la vue Jour d'une
 * équipe —, et le panneau de l'occurrence choisie, où l'assigner, la déplacer, l'annuler ou passer au service rendu.
 * Le panneau et le formulaire de planification s'insèrent dans le flux : aucune fenêtre ne recouvre l'agenda.
 *
 * <p>L'occurrence ouverte est dans l'adresse (`?occurrence=`, Q-E01-2) : « Régler » une anomalie, à l'accueil ou
 * sous l'agenda d'une équipe, ouvre l'agenda sur le jour et l'équipe de l'occurrence, lue au serveur par son
 * identifiant, et place le focus au titre de son panneau. « Fermer » le rend au bloc d'origine.
 */
@Component({
  selector: 'ts-agenda',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    AnomaliesARegler, AvisDAffectationEncart, CompetencesDeLIntervenantEncart, EcheancesDesCompetences, FormsModule,
    GrilleDeLAgenda, OccurrenceChoisie, PlanificationDUneIntervention,
  ],
  styles: [
    STYLES_DES_HORAIRES,
    `
      .bascule {
        display: flex;
        flex-wrap: wrap;
        gap: var(--ts-espace-2);
      }

      .bascule .ts-bouton[aria-pressed='true'] {
        background: var(--ts-accent);
        border-color: var(--ts-accent);
        color: var(--ts-texte-inverse);
        font-weight: var(--ts-graisse-forte);
      }

      .periode {
        display: flex;
        gap: var(--ts-espace-2);
      }

      /*
       * Fenêtre compacte (ADR-0195) : « ‹ Aujourd'hui › » forme un seul groupe pleine largeur au lieu de s'enrouler
       * en désordre; Précédent et Suivant cèdent leur texte à un chevron, qui reste leur nom accessible.
       */
      @media (max-width: 37.4999rem) {
        .periode {
          flex-basis: 100%;
        }

        .periode .ts-bouton {
          justify-content: center;
          min-width: var(--ts-cible-min);
          padding-inline: var(--ts-espace-2);
        }

        .periode .ts-bouton:nth-child(2) {
          flex: 1;
        }
      }

      .libelle {
        font-size: var(--ts-taille-s);
        font-weight: var(--ts-graisse-moyenne);
      }

      h2:focus-visible {
        outline: 3px solid var(--ts-accent);
        outline-offset: 2px;
      }

      .espace {
        display: grid;
        grid-template-columns: minmax(0, 1fr);
        gap: var(--ts-espace-4);
        align-items: start;
      }

      /* À 1280 px et plus, le panneau se range à côté de la grille; en deçà, dessous, dans le flux. */
      @media (min-width: 80rem) {
        .espace--avec-panneau {
          grid-template-columns: minmax(0, 1fr) minmax(18rem, 24rem);
        }
      }
    `,
  ],
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1>{{ t('ecran.agenda.agenda') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.agenda.visites-appels-teleconsultations-rencontres') }}</p>
      </div>
      @if (planifie) {
        <div class="ts-entete-page__actions">
          <button type="button" #boutonPlanifier class="ts-bouton ts-bouton--principal" [attr.aria-expanded]="planification()"
                  (click)="basculerLaPlanification()">{{ t('ecran.agenda.planifier-une-intervention') }}</button>
        </div>
      }
    </header>

    <p class="ts-lecteur-ecran" role="status" aria-live="polite">{{ annonce() }}</p>
    @if (alerte(); as message) {
      <p class="statut" role="alert">{{ message }}</p>
    }

    @if (planification()) {
      <ts-planification-d-une-intervention [equipes]="equipes()" [modes]="modes()" [services]="services()"
                                           [priorites]="priorites()" [competences]="competences()"
                                           (planifiee)="apresLaPlanification($event)" (fermer)="fermerLaPlanification()" />
    }

    <ts-avis-d-affectation />

    <section class="ts-carte" aria-labelledby="titre-agenda">
      <div class="ts-carte__entete">
        <h2 id="titre-agenda" tabindex="-1" #titreAgenda>{{ agenda()?.portee ?? t('ecran.agenda.agenda') }}</h2>
      </div>
      <div class="ts-carte__corps">
        <div class="barre">
          <div class="champ">
            <span class="libelle" id="libelle-affichage">{{ t('ecran.agenda.affichage') }}</span>
            <div class="bascule" role="group" aria-labelledby="libelle-affichage">
              <button type="button" class="ts-bouton" [attr.aria-pressed]="vue() === 'JOUR'" (click)="changerDeVue('JOUR')">{{ t('ecran.agenda.jour') }}</button>
              <button type="button" class="ts-bouton" [attr.aria-pressed]="vue() === 'SEMAINE'" (click)="changerDeVue('SEMAINE')">{{ t('ecran.agenda.semaine') }}</button>
            </div>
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
          <div class="periode">
            <button type="button" class="ts-bouton" (click)="parcourir(-1)">
              <svg class="ts-icone-compacte" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M15 5l-7 7 7 7" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
              <span class="ts-libelle-large">{{ t('ecran.agenda.precedent') }}</span>
            </button>
            <button type="button" class="ts-bouton" (click)="parcourir(0)">{{ t('ecran.agenda.aujourd-hui') }}</button>
            <button type="button" class="ts-bouton" (click)="parcourir(1)">
              <span class="ts-libelle-large">{{ t('ecran.agenda.suivant') }}</span>
              <svg class="ts-icone-compacte" viewBox="0 0 24 24" aria-hidden="true" focusable="false"><path d="M9 5l7 7-7 7" stroke="currentColor" stroke-width="2" stroke-linecap="round" stroke-linejoin="round" fill="none"/></svg>
            </button>
          </div>
        </div>

        @if (agenda(); as a) {
          <p class="totaux">
            {{ t('ecran.agenda.resume', { nombre: resume().nombre, aAssigner: resume().aAssigner }) }} ·
            {{ t('ecran.agenda.du-au-heures-du-fuseau', { du: a.du, au: a.au, fuseau: a.fuseau }) }}
          </p>
        }
        <div class="espace" [class.espace--avec-panneau]="choisie()">
          @if (agenda(); as a) {
            <ts-grille-de-l-agenda [agenda]="a" [membres]="membresDeLEquipe()" [parIntervenant]="portee() === 'equipe'"
                                   [choisie]="choisie()?.identifiant ?? null" (choisir)="choisir($event)" />
          } @else {
            <p class="vide" [attr.aria-busy]="chargement()">
              {{ t(chargement() ? 'ecran.agenda.chargement-de-l-agenda' : 'ecran.agenda.choisissez-qui-afficher') }}
            </p>
          }
          @if (choisie(); as occurrence) {
            <ts-occurrence-choisie [occurrence]="occurrence" [membres]="membres()" [planifie]="planifie"
                                   (fermer)="fermer()" (modifiee)="apresUnGeste($event)" (annonce)="annonce.set($event)" />
          }
        </div>
      </div>
    </section>

    @if (portee() === 'equipe' && cible()) {
      <ts-anomalies-a-regler [equipe]="cible()" (regler)="regler($event)" />
      @if (gereLesCompetences) {
        <ts-echeances-des-competences />
      }
    }

    @if (gereLesCompetences && portee() === 'intervenant' && cible()) {
      <ts-competences-de-l-intervenant [intervenant]="cible()" [competences]="competences()" (annonce)="annonce.set($event)" />
    }
  `,
})
export class Agenda {
  protected readonly t = libellesDeLEcran(LIBELLES_AGENDA);
  private readonly service = inject(ServicePlanification);
  private readonly notifications = inject(Notifications);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly route = inject(ActivatedRoute);
  private readonly router = inject(Router);
  private readonly injecteur = inject(Injector);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);
  private readonly panneau = viewChild(OccurrenceChoisie);
  private readonly anomalies = viewChild(AnomaliesARegler);
  private readonly boutonPlanifier = viewChild<ElementRef<HTMLButtonElement>>('boutonPlanifier');
  private readonly titreAgenda = viewChild.required<ElementRef<HTMLElement>>('titreAgenda');

  protected readonly voitLesEquipes = this.contexte.possedeLaPermission('planification.equipe.consulter',
    'ROLE_TS_PILOTAGE');
  protected readonly planifie = this.contexte.possedeLaPermission('planification.interventions.planifier',
    'ROLE_TS_PILOTAGE');
  protected readonly gereLesCompetences = this.contexte.possedeLaPermission('planification.competences.gerer',
    'ROLE_TS_PILOTAGE');

  protected readonly vue = signal<Etendue>('SEMAINE');
  protected readonly portee = signal<Portee>('moi');
  protected readonly cible = signal('');
  protected readonly jour = signal<string | undefined>(undefined);
  protected readonly agenda = signal<VueAgenda | null>(null);
  protected readonly chargement = signal(true);
  protected readonly equipes = signal<readonly EquipeDePlanification[]>([]);
  protected readonly membres = computed(() =>
    [...new Set(this.equipes().flatMap((equipe) => equipe.membres))].sort());
  protected readonly membresDeLEquipe = computed(() =>
    this.equipes().find((equipe) => equipe.identifiant === this.cible())?.membres ?? []);
  protected readonly modes = signal<readonly Choix[]>([]);
  protected readonly services = signal<readonly Choix[]>([]);
  protected readonly priorites = signal<readonly Choix[]>([]);
  protected readonly competences = signal<readonly Choix[]>([]);
  protected readonly planification = signal(false);
  protected readonly choisie = signal<Occurrence | null>(null);
  protected readonly annonce = signal('');
  protected readonly alerte = signal('');
  protected readonly resume = computed(() => {
    const occurrences = (this.agenda()?.jours ?? []).flatMap((jour) => jour.occurrences)
      .filter((occurrence) => occurrence.statut !== 'ANNULEE');
    return {
      nombre: occurrences.length,
      aAssigner: occurrences.filter((occurrence) => occurrence.participants.length === 0).length,
    };
  });

  /** Chaque lecture de l'agenda porte un numéro : seule la dernière demandée s'affiche. */
  private lectures = 0;

  constructor() {
    void this.chargerLesListes();
    let premiere = true;
    this.route.queryParamMap.pipe(takeUntilDestroyed()).subscribe((parametres) => {
      const demandee = parametres.get(PARAMETRE_OCCURRENCE);
      if (demandee && demandee !== this.choisie()?.identifiant) {
        void this.ouvrirLOccurrence(demandee);
      } else if (!demandee && this.choisie()) {
        this.choisie.set(null);
      } else if (premiere) {
        void this.charger();
      }
      premiere = false;
    });
  }

  protected async changerDeVue(vue: Etendue): Promise<void> {
    this.vue.set(vue);
    await this.charger();
  }

  protected async changerDePortee(portee: Portee): Promise<void> {
    this.portee.set(portee);
    this.cible.set('');
    this.agenda.set(null);
    await this.charger();
  }

  protected async choisirLaCible(cible: string): Promise<void> {
    this.cible.set(cible);
    await this.charger();
  }

  protected async parcourir(sens: number): Promise<void> {
    const courant = this.agenda();
    this.jour.set(sens === 0 || !courant ? undefined : decaler(courant.du, this.vue(), sens));
    await this.charger();
  }

  protected basculerLaPlanification(): void {
    if (this.planification()) {
      this.fermerLaPlanification();
    } else {
      this.planification.set(true);
    }
  }

  protected fermerLaPlanification(): void {
    this.planification.set(false);
    afterNextRender(() => this.boutonPlanifier()?.nativeElement.focus(), { injector: this.injecteur });
  }

  protected async apresLaPlanification(message: string): Promise<void> {
    this.fermerLaPlanification();
    this.signaler(message);
    await this.charger();
  }

  /** Ouvre l'occurrence choisie dans la grille : son panneau, son adresse, le focus à son titre. */
  protected choisir(occurrence: Occurrence): void {
    this.alerte.set('');
    this.choisie.set(occurrence);
    this.inscrireDansLAdresse(occurrence.identifiant);
    this.focaliserLePanneau();
  }

  /** Ferme le panneau et rend le focus au bloc d'où il a été ouvert, ou au titre de l'agenda. */
  protected fermer(): void {
    const fermee = this.choisie();
    this.choisie.set(null);
    this.inscrireDansLAdresse(null);
    afterNextRender(() => {
      const bloc = fermee
        ? this.hote.nativeElement.querySelector<HTMLElement>(`[data-occurrence="${CSS.escape(fermee.identifiant)}"]`)
        : null;
      (bloc ?? this.titreAgenda().nativeElement).focus();
    }, { injector: this.injecteur });
  }

  /** Un geste a réussi : l'agenda se relit, l'occurrence aussi, et le focus revient au titre du panneau. */
  protected async apresUnGeste(message: string): Promise<void> {
    this.signaler(message);
    const ouverte = this.choisie();
    await this.charger();
    void this.anomalies()?.lire();
    if (ouverte) {
      try {
        this.choisie.set(await this.service.occurrence(ouverte.identifiant));
      } catch {
        // L'intercepteur dit le refus; le panneau garde la dernière lecture.
      }
      this.focaliserLePanneau();
    }
  }

  protected async regler(anomalie: VueAnomalie): Promise<void> {
    await this.ouvrirLOccurrence(anomalie.occurrence);
  }

  /**
   * Ouvre l'agenda sur une occurrence désignée par son identifiant (Q-E01-2) : lue au serveur, elle donne son jour et
   * son équipe; la coordination voit la journée de cette équipe, les autres leur propre journée.
   */
  private async ouvrirLOccurrence(identifiant: string): Promise<void> {
    this.alerte.set('');
    let occurrence: Occurrence;
    try {
      occurrence = await this.service.occurrence(identifiant);
    } catch {
      this.alerte.set(this.t('ecran.agenda.occurrence-introuvable'));
      this.choisie.set(null);
      this.inscrireDansLAdresse(null);
      await this.charger();
      return;
    }
    this.vue.set('JOUR');
    this.jour.set(occurrence.jour);
    this.portee.set(this.voitLesEquipes ? 'equipe' : 'moi');
    this.cible.set(this.voitLesEquipes ? occurrence.equipe.id : '');
    this.choisie.set(occurrence);
    this.inscrireDansLAdresse(occurrence.identifiant);
    this.annonce.set(this.t('ecran.agenda.occurrence-ouverte', {
      service: occurrence.service.libelle, jour: occurrence.jour, debut: occurrence.debut,
    }));
    await this.charger();
    this.focaliserLePanneau();
  }

  private inscrireDansLAdresse(occurrence: string | null): void {
    void this.router.navigate([], {
      relativeTo: this.route, queryParams: { [PARAMETRE_OCCURRENCE]: occurrence }, queryParamsHandling: 'merge',
      replaceUrl: true,
    });
  }

  private focaliserLePanneau(): void {
    afterNextRender(() => this.panneau()?.focaliser(), { injector: this.injecteur });
  }

  private signaler(message: string): void {
    this.notifications.succes(message);
    this.annonce.set(message);
  }

  private async charger(): Promise<void> {
    const numero = ++this.lectures;
    const portee = this.portee();
    const cible = this.cible();
    if (portee !== 'moi' && !cible) {
      this.agenda.set(null);
      this.chargement.set(false);
      return;
    }
    this.chargement.set(true);
    let lu: VueAgenda | null = null;
    try {
      lu = portee === 'equipe'
        ? await this.service.agendaDeLEquipe(cible, this.vue(), this.jour())
        : await this.service.agenda(this.vue(), this.jour(), portee === 'intervenant' ? cible : undefined);
    } catch {
      // Le refus du serveur est affiché par l'intercepteur; l'agenda de « Moi » reste offert.
    }
    if (numero === this.lectures) {
      this.agenda.set(lu);
      this.chargement.set(false);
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
