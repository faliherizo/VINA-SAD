import { ChangeDetectionStrategy, Component, input } from '@angular/core';

/**
 * Tuile d'indicateur du bandeau de tête.
 *
 * La valeur domine visuellement, l'intitulé la qualifie, la précision situe l'ordre de grandeur.
 * Aucun effet décoratif : sur une console consultée toute la journée, la sobriété est une
 * fonctionnalité.
 */
@Component({
  selector: 'ts-tuile-indicateur',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <div class="tuile" [class.tuile--saillante]="saillante()">
      <span class="ts-etiquette">{{ intitule() }}</span>
      <span class="valeur" [class.ts-chiffres]="numerique()" [class.valeur--texte]="!numerique()">
        {{ valeur() }}
      </span>
      @if (precision()) {
        <span class="precision">{{ precision() }}</span>
      }
    </div>
  `,
  styles: `
    .tuile {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-1);
      min-width: 8.5rem;
      padding: var(--ts-espace-3) var(--ts-espace-4);
      background: var(--ts-surface);
      border: 1px solid var(--ts-bordure);
      border-radius: var(--ts-rayon-m);
    }

    .tuile--saillante {
      border-color: var(--ts-urgente);
      background: var(--ts-urgente-fond);
    }

    .valeur {
      font-size: var(--ts-taille-xxl);
      font-weight: var(--ts-graisse-forte);
      line-height: 1.1;
      color: var(--ts-texte);
    }

    /* Une valeur textuelle ne s'aligne pas en colonne : ni chasse fixe, ni corps de chiffre. */
    .valeur--texte {
      font-size: var(--ts-taille-l);
      font-weight: var(--ts-graisse-moyenne);
      line-height: 1.3;
    }

    .tuile--saillante .valeur {
      color: var(--ts-urgente);
    }

    .precision {
      font-size: var(--ts-taille-xs);
      color: var(--ts-texte-discret);
    }

    /* Fenêtre compacte (ADR-0195) : trois tuiles par rangée sur 360 px; la largeur minimale les enroulait. */
    @media (max-width: 37.4999rem) {
      .tuile {
        min-width: 0;
        height: 100%;
        padding: var(--ts-espace-2) var(--ts-espace-3);
        overflow-wrap: break-word;
      }
    }
  `,
})
export class TuileIndicateur {
  readonly intitule = input.required<string>();
  readonly valeur = input.required<string | number>();
  readonly precision = input<string>('');
  readonly saillante = input(false);
  /** Une valeur numérique s'affiche en chiffres tabulaires ; une valeur en clair, non. */
  readonly numerique = input(true);
}
