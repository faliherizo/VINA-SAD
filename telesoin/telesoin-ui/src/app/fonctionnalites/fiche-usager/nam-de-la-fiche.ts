import { ChangeDetectionStrategy, Component, computed, inject, input, signal } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_NAM_DE_LA_FICHE } from './libelles-nam-de-la-fiche';
import { ServiceFicheUsager } from './service-fiche-usager';

/**
 * Le NAM masqué au centre : les quatre premiers et les quatre derniers caractères, séparés par des points
 * (« TREL •••• 1216 », maquette E04 et E05). Le début suffit à reconnaître la personne, la fin à la distinguer
 * d'un homonyme; le reste ne se lit qu'au geste « Afficher le NAM ».
 */
export function namMasqueAuCentre(nam: string): string {
  const propre = nam.replace(/[^A-Za-z0-9]/g, '').toUpperCase();
  return `${propre.slice(0, 4)} •••• ${propre.slice(-4)}`;
}

/**
 * Le NAM de la fiche (critère 3.2; maquette E05, Q-E05-2; ADR-0181, note 3) : masqué par défaut, affiché en entier
 * par un geste que le serveur consigne au journal des accès.
 *
 * <p>Le NAM entier montré est celui que rend le geste, jamais celui que la fiche a déjà reçu : ce qui s'affiche
 * est ainsi toujours ce qui a été consigné. Le masquer de nouveau ne demande rien au serveur.
 */
@Component({
  selector: 'ts-nam-de-la-fiche',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <span class="valeur" aria-live="polite">
      @if (affiche(); as entier) {
        <span class="nam">{{ entier }}</span>
      } @else {
        <span class="nam" aria-hidden="true">{{ masque() }}</span>
        <span class="ts-lecteur-ecran">{{ t('ecran.nam-de-la-fiche.nam-masque', { fin: fin() }) }}</span>
      }
    </span>
    <button
      type="button"
      class="ts-bouton"
      aria-describedby="aide-affichage-du-nam"
      [attr.aria-busy]="enCours() ? true : null"
      [disabled]="enCours()"
      (click)="basculer()"
    >
      {{ t(affiche() ? 'ecran.nam-de-la-fiche.masquer-le-nam' : 'ecran.nam-de-la-fiche.afficher-le-nam') }}
    </button>
    <span id="aide-affichage-du-nam" class="aide">{{ t('ecran.nam-de-la-fiche.affichage-consigne') }}</span>
    @if (echec()) {
      <span class="erreur" role="alert">{{ t('ecran.nam-de-la-fiche.nam-indisponible') }}</span>
    }
  `,
  styles: `
    /* Posé dans un « dd » sous son intitulé : l'écart du haut garde le bouton loin du « dt » (ADR-0146). */
    :host {
      display: flex;
      flex-wrap: wrap;
      align-items: center;
      gap: var(--ts-espace-2) var(--ts-espace-3);
      padding-top: var(--ts-espace-2);
      min-width: 0;
    }

    .nam {
      font-variant-numeric: tabular-nums;
      letter-spacing: 0.02em;
      overflow-wrap: anywhere;
    }

    .aide,
    .erreur {
      flex-basis: 100%;
      font-size: var(--ts-taille-s);
      overflow-wrap: anywhere;
    }

    .aide {
      color: var(--ts-texte-attenue);
    }

    .erreur {
      color: var(--ts-critique);
    }
  `,
})
export class NamDeLaFiche {
  protected readonly t = libellesDeLEcran(LIBELLES_NAM_DE_LA_FICHE);
  private readonly service = inject(ServiceFicheUsager);

  /** L'usager dont la fiche est lue. */
  readonly usager = input.required<string>();
  /** Le NAM reçu avec la fiche : il ne sert qu'à composer la forme masquée. */
  readonly nam = input.required<string>();

  /** Le NAM rendu par le geste, et l'usager à qui il appartient : passer à un autre usager le masque de nouveau. */
  private readonly rendu = signal<{ readonly usager: string; readonly nam: string } | null>(null);
  protected readonly affiche = computed(() => {
    const rendu = this.rendu();
    return rendu !== null && rendu.usager === this.usager() ? rendu.nam : null;
  });
  protected readonly enCours = signal(false);
  protected readonly echec = signal(false);
  protected readonly masque = computed(() => namMasqueAuCentre(this.nam()));
  protected readonly fin = computed(() => this.masque().slice(-4));

  protected async basculer(): Promise<void> {
    if (this.affiche() !== null) {
      this.rendu.set(null);
      return;
    }
    const usager = this.usager();
    this.enCours.set(true);
    this.echec.set(false);
    try {
      this.rendu.set({ usager, nam: (await this.service.afficherLeNam(usager)).namFormate });
    } catch {
      this.echec.set(true);
    } finally {
      this.enCours.set(false);
    }
  }
}
