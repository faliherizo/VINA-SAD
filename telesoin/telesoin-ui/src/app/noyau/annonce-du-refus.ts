import { ChangeDetectionStrategy, Component, Directive, ElementRef, computed, effect, inject, input } from '@angular/core';

import { RefusDuServeur } from './refus-du-serveur';

/** L'élément qui montre ce texte annonce la langue du refus du serveur qu'il est (`lang="fr"` le plus souvent). */
@Directive({ selector: '[tsRefusDuServeur]' })
export class AnnonceDuRefus {
  readonly tsRefusDuServeur = input<string | null | undefined>();
  private readonly refus = inject(RefusDuServeur);

  constructor() {
    const element = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
    effect(() => {
      const langue = this.refus.langueDe(this.tsRefusDuServeur());
      if (langue !== null) element.setAttribute('lang', langue);
      else element.removeAttribute('lang');
    });
  }
}

/**
 * Une phrase traduite qui cite un refus du serveur : le refus est annoncé dans sa langue, le reste dans celle
 * de l'écran (WCAG 3.1.2, ADR-0121).
 */
@Component({
  selector: 'ts-phrase-avec-refus',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `@for (morceau of morceaux(); track $index) {<span [attr.lang]="morceau.langue">{{ morceau.texte }}</span>}`,
})
export class PhraseAvecRefus {
  readonly phrase = input.required<string>();
  private readonly refus = inject(RefusDuServeur);
  protected readonly morceaux = computed(() => this.refus.morceaux(this.phrase()));
}
