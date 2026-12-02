import { ViewportScroller } from '@angular/common';
import { ChangeDetectionStrategy, Component, DestroyRef, ElementRef, afterNextRender, computed, inject, input } from '@angular/core';
import { ActivatedRoute } from '@angular/router';

import { peutAccomplirLActe } from '../../noyau/actes-de-soin';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { BandeauConsignes } from '../../partage/bandeau-consignes';
import { reancrerPendantLeChargement } from '../../partage/reancrage';
import { PanneauInterpretation } from '../interpretation/panneau-interpretation';
import { DossierSante } from './dossier-sante';
import { MedicationEnSad } from './medication-en-sad';
import { PiecesJointes } from './pieces-jointes';

/**
 * Page « Dossier de santé » : la fiche, puis l'aide à l'interprétation.
 *
 * <p>Cet ordre n'est pas indifférent. L'aide à l'interprétation lit le dossier de santé ; la
 * présenter avant lui reviendrait à donner la conclusion avant les pièces. Une personne qui ouvre
 * cet écran voit d'abord de quoi souffre l'usagère, ce qu'elle prend et à quoi elle réagit — puis
 * ce qu'une lecture automatique en dit.
 *
 * <p>Les habilitations sont redites ici parce qu'elles changent ce qui s'affiche, non ce qui est
 * permis : le serveur refuse de toute façon. Masquer un bouton que le serveur refusera épargne un
 * clic et un message d'erreur ; l'afficher à tort produit exactement le défaut inverse.
 */
@Component({
  selector: 'ts-page-dossier-sante',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DossierSante, MedicationEnSad, PanneauInterpretation, BandeauConsignes, PiecesJointes],
  template: `
    <!-- Critère 3.5 : les consignes de sécurité en vigueur, avant le dossier. -->
    <ts-bandeau-consignes [usager]="identifiant()" />

    <ts-dossier-sante [identifiant]="identifiant()" [peutEcrire]="peutConsigner()" />

    <!-- Addenda 1, Q40 (ADR-0176) : administrations consignées et suivi infirmier de la médication. -->
    @if (peutLireLaMedication()) {
      <div id="medication-en-sad" class="apres-le-dossier">
        <ts-medication-en-sad [usager]="identifiant()" [peutConsigner]="peutConsigner()" />
      </div>
    }

    <!-- Critère 3.7 (ADR-0061) : documents, photos et médias joints au dossier. -->
    @if (peutLireLesPieces()) {
      <div class="apres-le-dossier">
        <ts-pieces-jointes [usager]="identifiant()" [peutDeposer]="peutDeposerDesPieces()" />
      </div>
    }

    @if (peutLireLesInterpretations()) {
      <div id="interpretation" class="apres-le-dossier">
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
    /* Le jeton, non une valeur en dur : l'aide à l'interprétation doit se détacher du dossier
       qu'elle commente, et l'écart suit l'échelle d'espacement quand celle-ci change. */
    .apres-le-dossier {
      display: block;
      margin-top: var(--ts-espace-6);
    }
  `,
})
export class PageDossierSante {
  readonly identifiant = input.required<string>();

  private readonly contexte = inject(ContexteUtilisateur);

  /*
   * Les cartes chargées au-dessus de l'aide à l'interprétation (médication, pièces jointes) grandissent après le
   * défilement du routeur vers « #interpretation » : on y revient tant que la page grandit (WCAG 2.4.3).
   */
  constructor() {
    const hote = inject(ElementRef<HTMLElement>).nativeElement;
    const fragment = inject(ActivatedRoute).snapshot.fragment;
    const defilement = inject(ViewportScroller);
    const destruction = inject(DestroyRef);
    afterNextRender(() => {
      const arreter = reancrerPendantLeChargement(hote, fragment, (cible) => defilement.scrollToAnchor(cible));
      destruction.onDestroy(arreter);
    });
  }

  /**
   * Demander une lecture est un acte de soin, décidé par sa permission comme au serveur
   * (InterpreterLeDossier, FONC-T01).
   */
  protected readonly peutDemander = computed(() =>
    peutAccomplirLActe(this.contexte, 'demanderUneSynthese'),
  );

  /*
   * FONC-T01, DYN-09 : les gestes qui se décident par permission au serveur se décident de même ici,
   * de sorte qu'un rôle personnalisé voie ce que ses permissions lui ouvrent. Le pilotage clinique,
   * qui lit et ne soigne pas, n'a ni la consignation ni la revue : il voit tout, ne consigne rien.
   */
  /** Recopie l'appel exigerPermission de ConsulterLeSuiviDeLaMedication : une lecture du personnel soignant. */
  protected readonly peutLireLaMedication = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.dossier.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  protected readonly peutConsigner = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.dossier.consigner', 'ROLE_TS_INTERVENANT'),
  );

  protected readonly peutStatuer = computed(() =>
    this.contexte.possedeLaPermission('telesurveillance.interpretations.statuer', 'ROLE_TS_INTERVENANT'),
  );

  /** Pièces jointes (critère 3.7) : lues comme le dossier, déposées par qui consigne au dossier. */
  protected readonly peutLireLesPieces = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.pieces-jointes.consulter', 'ROLE_TS_INTERVENANT', 'ROLE_TS_PILOTAGE'),
  );

  protected readonly peutDeposerDesPieces = computed(() =>
    this.contexte.possedeLaPermission('dossier-sante.pieces-jointes.deposer', 'ROLE_TS_INTERVENANT'),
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
   * Recueillir la décision de consentement fait partie de l'inscription autant que du soin.
   *
   * <p>C'est le moment où la question se pose naturellement à la personne ; la réserver au soin
   * obligerait à la rappeler plus tard pour une question déjà posée.
   */
  protected readonly peutRecueillirLeConsentement = computed(() =>
    this.contexte.possedeUnDes('ROLE_TS_INTERVENANT', 'ROLE_TS_INSCRIPTION'),
  );
}
