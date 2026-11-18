import { Directive, EmbeddedViewRef, TemplateRef, ViewContainerRef, effect, inject, input } from '@angular/core';

import { ModulesOfferts } from './modules-offerts';

/**
 * N'insère une sous-partie d'écran que si son module est offert à l'établissement (FONC-T06).
 *
 * <p>Absente, non grisée : comme l'entrée du menu d'un module éteint. Une sous-partie grisée
 * annonce une fonction que personne ne pourra jamais utiliser ici; une sous-partie affichée puis
 * refusée lance des appels que l'API rejette et laisse un message d'erreur ou une zone vide.
 *
 * <p>Tant que l'offre est en route, la sous-partie attend : la créer tout de suite déclencherait
 * précisément l'appel refusé. Si l'offre n'a pas pu être lue, elle s'affiche comme avant.
 *
 * <p>Une directive plutôt qu'un {@code @if} recopié : chaque écran hôte aurait dû aussi penser à
 * demander l'offre, et l'oubli — une sous-partie affichée tant que personne d'autre ne l'a
 * demandée — ne se verrait qu'au hasard de l'ordre de navigation.
 */
@Directive({ selector: '[tsSiModuleOffert]' })
export class SiModuleOffert {
  /** Clé du module dont relève la sous-partie, telle que le catalogue la déclare. */
  readonly tsSiModuleOffert = input.required<string>();

  private readonly modules = inject(ModulesOfferts);
  private readonly gabarit = inject<TemplateRef<unknown>>(TemplateRef);
  private readonly conteneur = inject(ViewContainerRef);
  private vue: EmbeddedViewRef<unknown> | null = null;

  constructor() {
    void this.modules.charger();
    effect(() => {
      const montrer = this.modules.aMontrer(this.tsSiModuleOffert()) === true;
      if (montrer && this.vue === null) {
        this.vue = this.conteneur.createEmbeddedView(this.gabarit);
      } else if (!montrer && this.vue !== null) {
        this.conteneur.clear();
        this.vue = null;
      }
    });
  }
}
