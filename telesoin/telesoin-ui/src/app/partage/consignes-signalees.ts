import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/** Une consigne de sécurité en vigueur, telle que l'agenda et le suivi la reçoivent du serveur (ADR-0051). */
export interface ConsigneSignalee {
  readonly categorie: string;
  readonly texte: string;
}

/**
 * Consignes de sécurité en vigueur de l'usager d'une intervention (critère 3.5 du Devis, ADR-0051), dans une
 * ligne de l'agenda ou du suivi des interventions. Comme le bandeau des dossiers, le mot « Attention », l'icône
 * et l'encadré portent le message autant que la couleur; rien ne s'affiche s'il n'y a rien à dire.
 */
@Component({
  selector: 'ts-consignes-signalees',
  changeDetection: ChangeDetectionStrategy.OnPush,
  styles: `
    :host {
      display: block;
    }

    .consignes {
      margin: var(--ts-espace-2) 0 0;
      padding: var(--ts-espace-2) var(--ts-espace-3);
    }

    .titre {
      margin: 0 0 var(--ts-espace-1);
      font-weight: var(--ts-graisse-forte);
    }

    .liste {
      margin: 0;
      padding-left: var(--ts-espace-5);
      display: grid;
      gap: var(--ts-espace-1);
    }

    .liste li {
      overflow-wrap: anywhere;
    }
  `,
  template: `
    @if (consignes().length > 0) {
      <div class="ts-avis ts-avis--avertissement consignes">
        <p class="titre"><span aria-hidden="true">⚠</span> Attention — consignes de sécurité en vigueur</p>
        <ul class="liste">
          @for (consigne of consignes(); track $index) {
            <li><strong>{{ consigne.categorie }}</strong> : {{ consigne.texte }}</li>
          }
        </ul>
      </div>
    }
  `,
})
export class ConsignesSignalees {
  /** Les consignes en vigueur; vide si l'usager n'en a pas ou si la personne ne peut pas les lire. */
  readonly consignes = input<readonly ConsigneSignalee[]>([]);
}
