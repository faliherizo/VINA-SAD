import { Directive, TemplateRef, ViewContainerRef, effect, inject, input } from '@angular/core';

import { ContexteUtilisateur, Role } from './contexte-utilisateur';

/**
 * Affiche le contenu si l'utilisateur possède au moins un des rôles indiqués.
 *
 *     <button *tsAUnRole="['ROLE_TS_INTERVENANT']">Prendre en charge</button>
 *
 * Reprend la directive `hasAnyRoles` du socle existant, avec deux différences : l'état vient d'un
 * signal — donc l'affichage se corrige seul si les habilitations changent, ce que la version
 * d'origine ne faisait pas — et les rôles sont typés plutôt que de simples chaînes.
 *
 * Il s'agit d'un confort d'interface, jamais d'une mesure de sécurité : l'autorisation réelle est
 * vérifiée par le serveur à chaque appel.
 */
@Directive({ selector: '[tsAUnRole]' })
export class AUnRole {
  private readonly gabarit = inject(TemplateRef<unknown>);
  private readonly conteneur = inject(ViewContainerRef);
  private readonly contexte = inject(ContexteUtilisateur);

  readonly tsAUnRole = input.required<readonly Role[]>();

  private affiche = false;

  constructor() {
    effect(() => {
      // Lecture du signal d'identité : l'effet se rejoue à toute modification.
      this.contexte.utilisateur();
      const autorise = this.contexte.possedeUnDes(...this.tsAUnRole());

      if (autorise && !this.affiche) {
        this.conteneur.createEmbeddedView(this.gabarit);
        this.affiche = true;
      } else if (!autorise && this.affiche) {
        this.conteneur.clear();
        this.affiche = false;
      }
    });
  }
}
