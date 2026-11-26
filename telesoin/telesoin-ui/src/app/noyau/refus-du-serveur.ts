import { ChangeDetectionStrategy, Component, Directive, ElementRef, Injectable, computed, effect, inject, input, signal } from '@angular/core';

import { CodeDeLangue, LANGUES_OFFERTES } from './langues';

/** Assez pour les messages encore affichés; au-delà, les plus anciens ont quitté l'écran. */
const CONSERVES = 50;

/** Un refus reçu, avec la langue dans laquelle le serveur l'a rédigé. */
interface RefusRecu {
  readonly texte: string;
  readonly langue: CodeDeLangue;
}

/** Un morceau d'une phrase affichée : un refus du serveur dans sa langue, ou le texte de l'écran (langue nulle). */
export interface Morceau {
  readonly texte: string;
  readonly langue: CodeDeLangue | null;
}

/**
 * Les refus rédigés par le serveur (`detail` d'un problem+json). Le serveur dit leur langue (propriété
 * `langue`, ADR-0121) : ceux du domaine sont en français, ceux qu'il rédige lui-même dans la langue demandée.
 * Sans langue déclarée, le français. Affichés dans une page d'une autre langue, ils l'annoncent (WCAG 3.1.2).
 */
@Injectable({ providedIn: 'root' })
export class RefusDuServeur {
  private readonly recus = signal<readonly RefusRecu[]>([]);

  recevoir(detail: unknown, langue?: unknown): void {
    if (typeof detail !== 'string' || !detail.trim()) return;
    const declaree = LANGUES_OFFERTES.find((offerte) => offerte.code === langue)?.code ?? 'fr';
    this.recus.update((recus) =>
      [...recus.filter((recu) => recu.texte !== detail), { texte: detail, langue: declaree }].slice(-CONSERVES),
    );
  }

  /** La langue de ce texte s'il est un refus reçu du serveur, sinon `null`. */
  langueDe(texte: string | null | undefined): CodeDeLangue | null {
    return this.recus().find((recu) => recu.texte === texte)?.langue ?? null;
  }

  /** Vrai si ce texte est un refus venu du serveur, rédigé en français. */
  estEnFrancais(texte: string | null | undefined): boolean {
    return this.langueDe(texte) === 'fr';
  }

  /**
   * Une phrase de l'écran découpée autour des refus du serveur qu'elle cite (« Publication refusée : … ») :
   * chaque refus garde sa langue, le reste suit celle de l'écran.
   */
  morceaux(phrase: string): readonly Morceau[] {
    const cite = this.recus()
      .filter((recu) => recu.texte !== phrase && phrase.includes(recu.texte))
      .sort((a, b) => b.texte.length - a.texte.length)[0];
    if (cite === undefined) return [{ texte: phrase, langue: this.langueDe(phrase) }];
    const debut = phrase.indexOf(cite.texte);
    return [
      { texte: phrase.slice(0, debut), langue: null },
      { texte: cite.texte, langue: cite.langue },
      { texte: phrase.slice(debut + cite.texte.length), langue: null },
    ].filter((morceau) => morceau.texte !== '');
  }
}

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
