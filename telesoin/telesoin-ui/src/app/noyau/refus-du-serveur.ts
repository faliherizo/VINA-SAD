import { Directive, ElementRef, Injectable, effect, inject, input, signal } from '@angular/core';

/** Assez pour les messages encore affichés; au-delà, les plus anciens ont quitté l'écran. */
const CONSERVES = 50;

/**
 * Les refus rédigés par le serveur (`detail` d'un problem+json), toujours en français : affichés dans une page
 * anglaise, ils l'annoncent (WCAG 3.1.2, ADR-0108).
 */
@Injectable({ providedIn: 'root' })
export class RefusDuServeur {
  private readonly recus = signal<readonly string[]>([]);

  recevoir(detail: unknown): void {
    if (typeof detail !== 'string' || !detail.trim() || this.recus().includes(detail)) return;
    this.recus.update((recus) => [...recus, detail].slice(-CONSERVES));
  }

  /** Vrai si ce texte est un refus venu du serveur, donc en français. */
  estEnFrancais(texte: string | null | undefined): boolean {
    return texte != null && this.recus().includes(texte);
  }
}

/** L'élément qui montre ce texte annonce `lang="fr"` quand c'est un refus venu du serveur. */
@Directive({ selector: '[tsRefusDuServeur]' })
export class AnnonceDuRefus {
  readonly tsRefusDuServeur = input<string | null | undefined>();
  private readonly refus = inject(RefusDuServeur);

  constructor() {
    const element = inject<ElementRef<HTMLElement>>(ElementRef).nativeElement;
    effect(() => {
      if (this.refus.estEnFrancais(this.tsRefusDuServeur())) element.setAttribute('lang', 'fr');
      else element.removeAttribute('lang');
    });
  }
}
