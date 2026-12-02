import { ViewportScroller } from '@angular/common';
import {
  ChangeDetectionStrategy,
  Component,
  DestroyRef,
  ElementRef,
  afterNextRender,
  computed,
  inject,
  input,
} from '@angular/core';
import { ActivatedRoute, RouterLink } from '@angular/router';

import { peutAccomplirLActe } from '../../noyau/actes-de-soin';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { reancrerPendantLeChargement } from '../../partage/reancrage';
import { DossierSante } from '../dossier-sante/dossier-sante';
import { MedicationEnSad } from '../dossier-sante/medication-en-sad';
import { ServiceSante } from '../dossier-sante/service-sante';
import { PanneauInterpretation } from '../interpretation/panneau-interpretation';
import { LIBELLES_ONGLET_SANTE } from './libelles-onglet-sante';

type Cle = keyof typeof LIBELLES_ONGLET_SANTE;

/** Un volet de la page : l'ancre de sa section et le libellé de son lien. */
interface Volet {
  readonly ancre: string;
  readonly cle: Cle;
}

/** Les volets du dossier de santé, dans l'ordre de la maquette E07 ⑤ (sections de `ts-dossier-sante`). */
const VOLETS_DU_DOSSIER: readonly Volet[] = [
  { ancre: 'volet-problemes', cle: 'ecran.onglet-sante.problemes' },
  { ancre: 'volet-allergies', cle: 'ecran.onglet-sante.allergies' },
  { ancre: 'volet-medication', cle: 'ecran.onglet-sante.profil-medicamenteux' },
  { ancre: 'volet-consultations', cle: 'ecran.onglet-sante.consultations' },
  { ancre: 'volet-chronologie', cle: 'ecran.onglet-sante.chronologie-et-mesures' },
];
const MEDICATION_EN_SAD: Volet = { ancre: 'medication-en-sad', cle: 'ecran.onglet-sante.medication-en-sad' };
const INTERPRETATION: Volet = { ancre: 'interpretation', cle: 'ecran.onglet-sante.aide-a-l-interpretation' };

/**
 * Onglet « Santé » de l'espace de l'usager (US-571, maquette E07; Devis 4.1, addenda 1 Q40) : le dossier de santé
 * — problèmes, allergies, profil médicamenteux, consultations, chronologie et mesures —, la médication en SAD, puis
 * l'aide à l'interprétation.
 *
 * <p>Les volets sont des <strong>sections</strong> l'une sous l'autre, que des liens d'ancrage désignent; non des
 * onglets imbriqués, l'espace n'ayant qu'un niveau d'onglets. Un lien mène au titre du volet et y place le focus,
 * pour que la lecture reprenne de là (WCAG 2.4.3). Les pièces jointes ne sont plus ici : elles sont à l'onglet
 * Documents, leur seule place à l'écran.
 *
 * <p>Cet ordre n'est pas indifférent : l'aide à l'interprétation lit le dossier de santé, et la présenter avant lui
 * donnerait la conclusion avant les pièces. Les habilitations sont redites ici parce qu'elles changent ce qui
 * s'affiche, non ce qui est permis : le serveur refuse de toute façon.
 */
@Component({
  selector: 'ts-onglet-sante',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [RouterLink, DossierSante, MedicationEnSad, PanneauInterpretation],
  template: `
    <header class="entete">
      <h2>{{ t('ecran.onglet-sante.sante') }}</h2>
      <p class="precision">{{ t('ecran.onglet-sante.precision') }}</p>
    </header>

    @if (volets().length > 0) {
      <nav class="volets" [attr.aria-label]="t('ecran.onglet-sante.volets-du-dossier')">
        <ul>
          @for (volet of volets(); track volet.ancre) {
            <li>
              <a [routerLink]="[]" [fragment]="volet.ancre" (click)="placerLeFocus(volet.ancre)">{{ t(volet.cle) }}</a>
            </li>
          }
        </ul>
      </nav>
    }

    <ts-dossier-sante [identifiant]="identifiant()" [peutEcrire]="peutConsigner()" />

    <!-- Addenda 1, Q40 (ADR-0176) : administrations consignées et suivi infirmier de la médication. -->
    @if (peutLireLaMedication()) {
      <div id="medication-en-sad">
        <ts-medication-en-sad [usager]="identifiant()" [peutConsigner]="peutConsigner()" />
      </div>
    }

    @if (peutLireLesInterpretations()) {
      <div id="interpretation">
        <ts-panneau-interpretation
          [identifiant]="identifiant()"
          [peutDemander]="peutDemander()"
          [peutStatuer]="peutStatuer()"
          [peutRecueillir]="peutRecueillirLeConsentement()"
        />
      </div>
    }
  `,
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-5);
      min-width: 0;
    }

    .entete {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-2);
    }

    h2,
    p {
      margin: 0;
    }

    .precision {
      color: var(--ts-texte-attenue);
      overflow-wrap: anywhere;
    }

    /* Les liens passent à la ligne, jamais de défilement horizontal (maquette E07, 390 et 768 px). */
    .volets ul {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-1) var(--ts-espace-3);
      margin: 0;
      padding: 0;
      list-style: none;
    }

    .volets a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      padding: 0 var(--ts-espace-2);
    }
  `,
})
export class OngletSante {
  protected readonly t = libellesDeLEcran(LIBELLES_ONGLET_SANTE);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly sante = inject(ServiceSante);
  private readonly hote = inject(ElementRef<HTMLElement>).nativeElement as HTMLElement;

  /** Fourni par la route de l'onglet, qui le tient de l'espace (app.routes.ts). */
  readonly identifiant = input.required<string>();

  /*
   * Les cartes chargées au-dessus de l'aide à l'interprétation grandissent après le défilement du routeur vers
   * « #interpretation » : on y revient tant que la page grandit (WCAG 2.4.3).
   */
  constructor() {
    const fragment = inject(ActivatedRoute).snapshot.fragment;
    const defilement = inject(ViewportScroller);
    const destruction = inject(DestroyRef);
    afterNextRender(() => {
      const arreter = reancrerPendantLeChargement(this.hote, fragment, (cible) => defilement.scrollToAnchor(cible));
      destruction.onDestroy(arreter);
    });
  }

  /** Les liens d'ancrage : ceux des volets du dossier une fois lu, puis de chaque carte que la personne peut lire. */
  protected readonly volets = computed<readonly Volet[]>(() => [
    ...(this.sante.dossier() && !this.sante.estIntrouvable() ? VOLETS_DU_DOSSIER : []),
    ...(this.peutLireLaMedication() ? [MEDICATION_EN_SAD] : []),
    ...(this.peutLireLesInterpretations() ? [INTERPRETATION] : []),
  ]);

  /**
   * Le routeur défile jusqu'à l'ancre; le focus suit, sur le titre du volet, une fois la navigation faite. Un titre
   * n'est pas focalisable de lui-même : il le devient par programme seulement (tabindex -1), hors de l'ordre de
   * tabulation.
   */
  protected placerLeFocus(ancre: string): void {
    setTimeout(() => {
      const titre = this.hote.querySelector<HTMLElement>(`#${ancre} h2`);
      if (!titre) {
        return;
      }
      if (!titre.hasAttribute('tabindex')) {
        titre.setAttribute('tabindex', '-1');
      }
      titre.focus({ preventScroll: true });
    });
  }

  /** Demander une lecture est un acte de soin, décidé par sa permission comme au serveur (InterpreterLeDossier). */
  protected readonly peutDemander = computed(() => peutAccomplirLActe(this.contexte, 'demanderUneSynthese'));

  /** Recopie l'appel exigerPermission de ConsulterLeSuiviDeLaMedication : une lecture du personnel soignant. */
  protected readonly peutLireLaMedication = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.dossier.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  /** Le pilotage clinique, qui lit et ne soigne pas, n'a ni la consignation ni la revue : il voit tout. */
  protected readonly peutConsigner = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.dossier.consigner', 'ROLE_TS_INTERVENANT'),
  );

  protected readonly peutStatuer = computed(() =>
    this.contexte.possedeLaPermission('telesurveillance.interpretations.statuer', 'ROLE_TS_INTERVENANT'),
  );

  /** Sans la consultation des interprétations, le panneau ne recevrait qu'un refus. */
  protected readonly peutLireLesInterpretations = computed(() =>
    this.contexte.possedeLaPermission(
      'telesurveillance.interpretations.consulter',
      'ROLE_TS_INTERVENANT',
      'ROLE_TS_PILOTAGE',
    ),
  );

  /**
   * Recueillir la décision de consentement fait partie de l'inscription autant que du soin : c'est le moment où la
   * question se pose naturellement à la personne.
   */
  protected readonly peutRecueillirLeConsentement = computed(() =>
    this.contexte.possedeUnDes('ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'),
  );
}
