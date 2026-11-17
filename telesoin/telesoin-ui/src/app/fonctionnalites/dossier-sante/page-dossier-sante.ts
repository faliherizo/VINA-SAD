import { ChangeDetectionStrategy, Component, computed, inject, input } from '@angular/core';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { PanneauInterpretation } from '../interpretation/panneau-interpretation';
import { DossierSante } from './dossier-sante';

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
  imports: [DossierSante, PanneauInterpretation],
  template: `
    <ts-dossier-sante [identifiant]="identifiant()" [peutEcrire]="estIntervenante()" />

    <div id="interpretation" class="apres-le-dossier">
      <ts-panneau-interpretation
        [identifiant]="identifiant()"
        [peutDemander]="estIntervenante()"
        [peutStatuer]="estIntervenante()"
        [peutRecueillir]="peutRecueillirLeConsentement()"
      />
    </div>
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

  /** Le pilotage clinique lit et ne soigne pas : il voit tout, ne consigne rien. */
  protected readonly estIntervenante = computed(() =>
    this.contexte.possedeUnDes('ROLE_TS_INTERVENANT'),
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
