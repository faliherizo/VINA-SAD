import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  Injector,
  signal,
  viewChild,
} from '@angular/core';
import { RouterLink } from '@angular/router';

import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { DateRegionale } from '../../noyau/formats-regionaux';
import { Horloge } from '../../noyau/horloge';
import { libellesDeLEcran } from '../../noyau/libelles';
import { ConsignesSignalees } from '../../partage/consignes-signalees';
import { refusEnClair } from '../../partage/refus-en-clair';
import { SelecteurUsager } from '../../partage/selecteur-usager';
import { VueATraiter } from '../../partage/service-signatures';
import { Occurrence } from '../planification/service-planification';
import { erreurDOuverture } from '../taches/saisie-d-ouverture';
import { CompteursTaches, VueTache } from '../taches/service-taches';
import { CarteDeLAccueil } from './carte-de-l-accueil';
import { Carte, remplir } from './lecture-d-une-carte';
import { LIBELLES_MA_JOURNEE } from './libelles-ma-journee';
import { BrouillonATerminer, ServiceDeLAccueil } from './service-de-l-accueil';

/** Ce qu'une tuile montre : son libellé complet, son nombre — ou rien tant que la carte n'est pas lue. */
interface Tuile {
  readonly cle: string;
  readonly libelle: string;
  readonly nombre: number | null;
  readonly lien: string;
  readonly fragment: string | null;
  readonly enRetard: boolean;
}

const INTERVENANT: readonly Role[] = ['ROLE_TS_INTERVENANT'];
const INTERVENANT_PILOTAGE: readonly Role[] = ['ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'];

/**
 * « Ma journée » (US-573, maquette E01; ADR-0181, note 6) : l'accueil de l'intervenante, ouvert sur ce qui est à
 * faire aujourd'hui — ses interventions, ses tâches, ce qu'elle doit cosigner ou approuver, et ses brouillons à
 * terminer (Devis 5.6, 5.7, 4.5, 4.8).
 *
 * <p>Chaque carte est lue à une adresse existante, sauf « À terminer » (Q-E01-1), et sous la permission que le
 * serveur exige pour elle : une carte refusée d'avance n'est pas rendue. Chaque carte échoue seule.
 */
@Component({
  selector: 'ts-ma-journee',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [CarteDeLAccueil, ConsignesSignalees, DateRegionale, RouterLink, SelecteurUsager],
  template: `
    <header class="entete">
      <div class="entete__titre">
        <h1>{{ t('ecran.ma-journee.titre', { date: (aujourdhui | date: 'fullDate') ?? '' }) }}</h1>
        @if (nom(); as qui) {
          <p class="sous-titre">{{ qui }}</p>
        }
      </div>
      @if (peutOuvrirUneTache) {
        <button
          #boutonNouvelleTache
          type="button"
          class="ts-bouton ts-bouton--principal"
          [attr.aria-expanded]="formulaireOuvert()"
          aria-controls="ma-journee-nouvelle-tache"
          (click)="basculerLeFormulaire()"
        >
          {{ t('ecran.ma-journee.nouvelle-tache') }}
        </button>
      }
    </header>

    @if (formulaireOuvert()) {
      <section id="ma-journee-nouvelle-tache" class="ts-carte ts-carte--d-un-tenant formulaire" aria-labelledby="ma-journee-titre-tache">
        <h2 id="ma-journee-titre-tache">{{ t('ecran.ma-journee.ouvrir-une-tache') }}</h2>
        <div class="formulaire__champs">
          <ts-selecteur-usager [(usager)]="usagerChoisi" />
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.ma-journee.ce-qu-il-faut-faire') }}</span>
            <input #libelle type="text" class="ts-champ__controle" autocomplete="off" required
                   [attr.aria-invalid]="erreurDOuverture() ? true : null" />
          </label>
          <label class="ts-champ">
            <span class="ts-champ__intitule">{{ t('ecran.ma-journee.echeance') }}</span>
            <input #echeance type="date" class="ts-champ__controle" required
                   [attr.aria-invalid]="erreurDOuverture() ? true : null" />
          </label>
        </div>
        @if (erreurDOuverture(); as erreur) {
          <p class="erreur" role="alert">{{ erreur }}</p>
        }
        <div class="formulaire__actions">
          <button type="button" class="ts-bouton" (click)="fermerLeFormulaire()">{{ t('ecran.ma-journee.annuler') }}</button>
          <button type="button" class="ts-bouton ts-bouton--principal" [disabled]="envoiEnCours()"
                  (click)="ouvrirLaTache(libelle, echeance)">
            {{ t('ecran.ma-journee.ouvrir-la-tache') }}
          </button>
        </div>
      </section>
    }

    @if (tuiles().length > 0) {
      <nav class="tuiles" [attr.aria-label]="t('ecran.ma-journee.resume-de-la-journee')">
        @for (tuile of tuiles(); track tuile.cle) {
          <a class="ts-carte tuile" [routerLink]="tuile.lien" [fragment]="tuile.fragment ?? undefined">
            <span class="tuile__libelle">{{ tuile.libelle }}<span class="ts-lecteur-ecran"> : </span></span>
            @if (tuile.nombre === null) {
              <span class="tuile__nombre" aria-hidden="true">…</span><span class="ts-lecteur-ecran">{{ t('ecran.ma-journee.nombre-en-lecture') }}</span>
            } @else {
              <span class="tuile__nombre">{{ tuile.nombre }} </span>
            }
            @if (tuile.enRetard) {
              <span class="ts-badge ts-badge--urgente">{{ t('ecran.ma-journee.en-retard') }}</span>
            }
          </a>
        }
      </nav>
    }

    @if (aucuneCarte()) {
      <p class="ts-carte ts-etat-vide">{{ t('ecran.ma-journee.aucune-carte') }}</p>
    }

    <div class="cartes">
      @if (interventions(); as carte) {
        <ts-carte-de-l-accueil
          class="large"
          cle="ma-journee-interventions"
          [titre]="t('ecran.ma-journee.mes-interventions-du-jour')"
          [etat]="carte"
          [illisible]="t('ecran.ma-journee.interventions-illisibles')"
          lien="/agenda"
          [libelleDuLien]="t('ecran.ma-journee.voir-mon-agenda')"
          (reessayer)="lireLesInterventions()"
        >
          @if (carte.etat === 'lue') {
            <ul class="liste">
              @for (occurrence of carte.valeur; track occurrence.identifiant) {
                <li>
                  @if (occurrence.usager; as usager) {
                    <a class="rangee" [routerLink]="['/usagers', usager.identifiant]">
                      <span class="rangee__heure">{{ heureDe(occurrence) }} </span>
                      <span>{{ t('ecran.ma-journee.intervention', { usager: usager.nom, service: occurrence.service.libelle, mode: occurrence.mode.libelle }) }} </span>
                      <span class="rangee__etat">{{ occurrence.libelleStatut }}</span>
                      @if ((occurrence.consignes ?? []).length > 0) {
                        <span class="ts-lecteur-ecran">{{ t('ecran.ma-journee.avec-consigne') }}</span>
                      }
                    </a>
                  } @else {
                    <p class="rangee">
                      <span class="rangee__heure">{{ heureDe(occurrence) }} </span>
                      <span>{{ t('ecran.ma-journee.intervention-sans-usager', { service: occurrence.service.libelle, mode: occurrence.mode.libelle }) }} </span>
                      <span class="rangee__etat">{{ occurrence.libelleStatut }}</span>
                    </p>
                  }
                  <ts-consignes-signalees [consignes]="occurrence.consignes ?? []" />
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.ma-journee.aucune-intervention') }}</li>
              }
            </ul>
            @if (peutConfirmer) {
              <a class="lien-secondaire" routerLink="/services-rendus">{{ t('ecran.ma-journee.confirmer-les-services-rendus') }}</a>
            }
          }
        </ts-carte-de-l-accueil>
      }

      @if (taches(); as carte) {
        <ts-carte-de-l-accueil
          cle="ma-journee-taches"
          [titre]="t('ecran.ma-journee.mes-taches')"
          [etat]="carte"
          [illisible]="t('ecran.ma-journee.taches-illisibles')"
          lien="/taches"
          [libelleDuLien]="t('ecran.ma-journee.toutes-mes-taches')"
          (reessayer)="lireLesTaches()"
        >
          @if (carte.etat === 'lue') {
            <ul class="liste">
              @for (tache of carte.valeur; track tache.identifiant) {
                <li>
                  <strong>{{ tache.libelle }} </strong>
                  <span class="meta">
                    {{ t('ecran.ma-journee.tache-de', { usager: tache.nomUsager, echeance: (tache.echeance | date: 'longDate') ?? '' }) }}
                    @if (tache.enRetard) {
                      <span class="ts-badge ts-badge--urgente">{{ t('ecran.ma-journee.en-retard') }}</span>
                    }
                  </span>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.ma-journee.aucune-tache') }}</li>
              }
            </ul>
          }
        </ts-carte-de-l-accueil>
      }

      @if (aDecider(); as carte) {
        <ts-carte-de-l-accueil
          cle="ma-journee-a-decider"
          [titre]="t('ecran.ma-journee.a-cosigner-ou-approuver')"
          [etat]="carte"
          [illisible]="t('ecran.ma-journee.a-decider-illisible')"
          lien="/signatures"
          [libelleDuLien]="t('ecran.ma-journee.ouvrir-la-file-des-signatures')"
          (reessayer)="lireCeQuiEstADecider()"
        >
          @if (carte.etat === 'lue') {
            <ul class="liste">
              @for (document of carte.valeur; track document.type + document.document) {
                <li>
                  <strong>{{ document.titre }} </strong>
                  <span class="meta">{{ t('ecran.ma-journee.document-a-decider', { type: document.libelleDuType, usager: document.nomDeLUsager, etape: etapeEnMots(document) }) }}</span>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.ma-journee.rien-a-decider') }}</li>
              }
            </ul>
          }
        </ts-carte-de-l-accueil>
      }

      @if (brouillons(); as carte) {
        <ts-carte-de-l-accueil
          cle="a-terminer"
          [titre]="t('ecran.ma-journee.a-terminer')"
          [etat]="carte"
          [illisible]="t('ecran.ma-journee.brouillons-illisibles')"
          (reessayer)="lireLesBrouillons()"
        >
          @if (carte.etat === 'lue') {
            <ul class="liste">
              @for (brouillon of carte.valeur; track brouillon.identifiant) {
                <li>
                  <a class="rangee" [routerLink]="['/usagers', brouillon.usager, 'notes-et-formulaires']">
                    <span>{{ t('ecran.ma-journee.brouillon', { nature: natureDe(brouillon), usager: brouillon.nomDeLUsager }) }} </span>
                    <span class="rangee__etat">{{ t('ecran.ma-journee.enregistre-le', { moment: (brouillon.modifieA | date: 'd MMM, HH:mm') ?? '' }) }}</span>
                  </a>
                </li>
              } @empty {
                <li class="vide">{{ t('ecran.ma-journee.aucun-brouillon') }}</li>
              }
            </ul>
          }
        </ts-carte-de-l-accueil>
      }
    </div>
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
      align-items: flex-end;
      justify-content: space-between;
      gap: var(--ts-espace-3);
    }

    .entete__titre {
      min-width: 0;
    }

    h1 {
      margin: 0;
      overflow-wrap: anywhere;
    }

    .sous-titre {
      margin: var(--ts-espace-1) 0 0;
      color: var(--ts-texte-attenue);
    }

    .formulaire {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
    }

    .formulaire h2 {
      margin: 0;
      font-size: var(--ts-taille-l);
    }

    .formulaire__champs {
      display: grid;
      grid-template-columns: repeat(auto-fit, minmax(min(16rem, 100%), 1fr));
      gap: var(--ts-espace-3);
    }

    .formulaire__actions {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .erreur {
      margin: 0;
      padding: var(--ts-espace-2) var(--ts-espace-3);
      border-left: 3px solid var(--ts-urgente);
      overflow-wrap: anywhere;
    }

    /* Tuiles 2 × 2 en deçà de 1024 px, quatre de front au-delà (maquette E01, « Largeurs »). */
    .tuiles {
      display: grid;
      grid-template-columns: repeat(2, minmax(0, 1fr));
      gap: var(--ts-espace-3);
    }

    @media (min-width: 1024px) {
      .tuiles {
        grid-template-columns: repeat(4, minmax(0, 1fr));
      }
    }

    .tuile {
      display: flex;
      flex-direction: column;
      align-items: flex-start;
      gap: var(--ts-espace-1);
      min-height: var(--ts-cible-min);
      padding: var(--ts-espace-4);
      color: inherit;
      text-decoration: none;
      overflow-wrap: anywhere;
    }

    .tuile:hover {
      border-color: var(--ts-accent);
    }

    .tuile__libelle {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .tuile__nombre {
      font-size: var(--ts-taille-xl);
      font-weight: var(--ts-graisse-forte);
      font-variant-numeric: tabular-nums;
    }

    .cartes {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-4);
    }

    @media (min-width: 1024px) {
      .cartes {
        grid-template-columns: repeat(2, minmax(0, 1fr));
      }

      .large {
        grid-column: 1 / -1;
      }
    }

    .liste {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .liste li {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      overflow-wrap: anywhere;
    }

    .rangee {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      min-height: var(--ts-cible-min);
      margin: 0;
    }

    .rangee__heure {
      font-weight: var(--ts-graisse-forte);
      font-variant-numeric: tabular-nums;
    }

    .rangee__etat,
    .meta {
      font-size: var(--ts-taille-s);
      color: var(--ts-texte-attenue);
    }

    .meta {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2);
    }

    .lien-secondaire {
      display: inline-flex;
      align-items: center;
      align-self: flex-start;
      min-height: var(--ts-cible-min);
    }

    .vide {
      color: var(--ts-texte-attenue);
    }
  `,
})
export class MaJournee {
  protected readonly t = libellesDeLEcran(LIBELLES_MA_JOURNEE);
  private readonly service = inject(ServiceDeLAccueil);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly horloge = inject(Horloge);
  private readonly injecteur = inject(Injector);
  private readonly boutonNouvelleTache = viewChild<ElementRef<HTMLButtonElement>>('boutonNouvelleTache');
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  protected readonly aujourdhui = this.horloge.maintenant();
  protected readonly nom = computed(() => this.contexte.utilisateur()?.nomAffichage ?? null);

  protected readonly peutOuvrirUneTache = this.permet('prise-en-charge.taches.gerer', ['ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION', 'ROLE_TS_PARC']);
  protected readonly peutConfirmer = this.permet('services-rendus.services.confirmer', INTERVENANT);

  protected readonly interventions = signal<Carte<readonly Occurrence[]>>(null);
  protected readonly taches = signal<Carte<readonly VueTache[]>>(null);
  protected readonly compteurs = signal<Carte<CompteursTaches>>(null);
  protected readonly aDecider = signal<Carte<readonly VueATraiter[]>>(null);
  protected readonly brouillons = signal<Carte<readonly BrouillonATerminer[]>>(null);

  protected readonly formulaireOuvert = signal(false);
  protected readonly usagerChoisi = signal('');
  protected readonly erreurDOuverture = signal<string | null>(null);
  protected readonly envoiEnCours = signal(false);

  protected readonly aucuneCarte = computed(
    () => !this.interventions() && !this.taches() && !this.aDecider() && !this.brouillons(),
  );

  /** Les tuiles des cartes rendues, dans l'ordre de la maquette; le nombre fait partie du nom du lien. */
  protected readonly tuiles = computed<readonly Tuile[]>(() => {
    const tuiles: Tuile[] = [];
    const interventions = this.interventions();
    if (interventions) {
      tuiles.push(this.tuile('interventions', 'ecran.ma-journee.tuile-interventions', nombreDe(interventions, (liste) => liste.length), '/agenda'));
    }
    const compteurs = this.compteurs();
    if (compteurs) {
      const enRetard = nombreDe(compteurs, (lus) => lus.enRetard);
      tuiles.push({ ...this.tuile('retard', 'ecran.ma-journee.tuile-taches-en-retard', enRetard, '/taches'), enRetard: (enRetard ?? 0) > 0 });
    }
    const aDecider = this.aDecider();
    if (aDecider) {
      tuiles.push(this.tuile('a-decider', 'ecran.ma-journee.tuile-a-decider', nombreDe(aDecider, (liste) => liste.length), '/signatures'));
    }
    const brouillons = this.brouillons();
    if (brouillons) {
      tuiles.push({ ...this.tuile('brouillons', 'ecran.ma-journee.tuile-brouillons', nombreDe(brouillons, (liste) => liste.length), '/accueil'), fragment: 'a-terminer-carte' });
    }
    return tuiles;
  });

  constructor() {
    void this.lireLesInterventions();
    void this.lireLesTaches();
    void this.lireLesCompteurs();
    void this.lireCeQuiEstADecider();
    void this.lireLesBrouillons();
  }

  protected lireLesInterventions(): Promise<void> {
    return remplir(this.interventions, this.permet('planification.agenda.consulter', INTERVENANT_PILOTAGE),
      () => this.service.interventionsDuJour(this.horloge.aujourdHui()));
  }

  protected lireLesTaches(): Promise<void> {
    const moi = this.contexte.utilisateur()?.identifiant ?? '';
    return remplir(this.taches, moi !== '' && this.permet('prise-en-charge.taches.consulter', INTERVENANT_PILOTAGE),
      () => this.service.mesTaches(moi));
  }

  protected lireLesCompteurs(): Promise<void> {
    return remplir(this.compteurs, this.permet('prise-en-charge.taches.compter', INTERVENANT_PILOTAGE),
      () => this.service.compteursDesTaches());
  }

  protected lireCeQuiEstADecider(): Promise<void> {
    return remplir(this.aDecider, this.permet('dossier-sante.signatures.consulter', INTERVENANT_PILOTAGE),
      () => this.service.aDecider());
  }

  protected lireLesBrouillons(): Promise<void> {
    const permise = this.permet('dossier-sante.dossier.consigner', INTERVENANT)
      || this.permet('questionnaires.formulaires.remplir', INTERVENANT);
    return remplir(this.brouillons, permise, () => this.service.mesBrouillons());
  }

  protected heureDe(occurrence: Occurrence): string {
    return this.t('ecran.ma-journee.heure', { debut: occurrence.debutLocal.slice(11, 16), duree: occurrence.dureeMinutes });
  }

  protected etapeEnMots(document: VueATraiter): string {
    return document.etape === 'APPROBATION' ? this.t('ecran.ma-journee.approbation') : this.t('ecran.ma-journee.cosignature');
  }

  protected natureDe(brouillon: BrouillonATerminer): string {
    if (brouillon.nature === 'FORMULAIRE') {
      return this.t('ecran.ma-journee.formulaire', { titre: brouillon.libelle ?? '' });
    }
    return brouillon.libelle
      ? this.t('ecran.ma-journee.note-gabarit', { gabarit: brouillon.libelle })
      : this.t('ecran.ma-journee.note-d-intervention');
  }

  protected basculerLeFormulaire(): void {
    if (this.formulaireOuvert()) {
      this.fermerLeFormulaire();
      return;
    }
    this.erreurDOuverture.set(null);
    this.formulaireOuvert.set(true);
    // Le focus va au premier champ du formulaire, qui s'insère sous l'en-tête (maquette E01, « Formulaire ouvert »).
    afterNextRender(() => this.premierChamp()?.focus(), { injector: this.injecteur });
  }

  protected fermerLeFormulaire(): void {
    this.formulaireOuvert.set(false);
    this.usagerChoisi.set('');
    this.erreurDOuverture.set(null);
    afterNextRender(() => this.boutonNouvelleTache()?.nativeElement.focus(), { injector: this.injecteur });
  }

  protected async ouvrirLaTache(libelle: HTMLInputElement, echeance: HTMLInputElement): Promise<void> {
    const erreur = this.usagerChoisi() === ''
      ? this.t('ecran.ma-journee.choisissez-l-usager')
      : erreurDOuverture(libelle.value, echeance.value);
    this.erreurDOuverture.set(erreur);
    if (erreur) {
      return;
    }
    this.envoiEnCours.set(true);
    try {
      // Fin de journée : une tâche créée pour aujourd'hui ne doit pas être en retard dès sa création.
      const echeanceInstant = new Date(`${echeance.value}T23:59:00`).toISOString();
      await this.service.ouvrirUneTache(this.usagerChoisi(), libelle.value.trim(), echeanceInstant);
      this.fermerLeFormulaire();
      void this.lireLesTaches();
      void this.lireLesCompteurs();
    } catch (refus) {
      this.erreurDOuverture.set(refusEnClair(refus));
    } finally {
      this.envoiEnCours.set(false);
    }
  }

  private premierChamp(): HTMLElement | null {
    return this.hote.nativeElement.querySelector<HTMLElement>('#ma-journee-nouvelle-tache input, #ma-journee-nouvelle-tache button');
  }

  private tuile(cle: string, libelle: keyof typeof LIBELLES_MA_JOURNEE, nombre: number | null, lien: string): Tuile {
    return { cle, libelle: this.t(libelle), nombre, lien, fragment: null, enRetard: false };
  }

  private permet(permission: string, roles: readonly Role[]): boolean {
    return this.contexte.possedeLaPermission(permission, ...roles);
  }
}

function nombreDe<T>(carte: NonNullable<Carte<T>>, compter: (valeur: T) => number): number | null {
  return carte.etat === 'lue' ? compter(carte.valeur) : null;
}
