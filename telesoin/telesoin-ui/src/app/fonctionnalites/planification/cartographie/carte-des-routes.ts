import { DecimalPipe } from '@angular/common';
import {
  ChangeDetectionStrategy, Component, DestroyRef, ElementRef, afterRenderEffect, computed, inject, input, signal, untracked,
  viewChild,
} from '@angular/core';

import type { VueRoute } from '../routes';
import { COULEUR_DU_FOND, DonneesDeLaCarte, donneesDeLaCarte } from './donnees-de-la-carte';
import { ARCHIVE_DU_FOND_DE_CARTE, CarteAffichee, RenduCartographique } from './rendu-cartographique';

type EtatDeLaCarte = 'chargement' | 'prete' | 'indisponible';

/**
 * Carte des routes d'une équipe sur le fond de carte hébergé avec la plateforme (critère 6.3, ADR-0097) : le tracé de
 * chaque route par les rues, tel que gardé avec le plan (ADR-0104) — en segments droits à défaut —, son départ et ses visites numérotées dans l'ordre de la séquence; la légende dit pour chaque route sa
 * couleur, son motif de trait, ses visites, sa distance et son temps de trajet. Les tableaux qui suivent restent
 * l'alternative textuelle complète : la carte se lit au clavier, mais rien n'y est dit qui ne soit dans les tableaux.
 */
@Component({
  selector: 'ts-carte-des-routes',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [DecimalPipe],
  template: `
    <figure class="ts-carte carte" aria-labelledby="titre-carte-des-routes" [attr.data-etat]="etat()">
      <div class="ts-carte__entete"><h2 id="titre-carte-des-routes">Carte des routes</h2></div>
      <div #fond class="fond" [style.background]="couleurDuFond" [hidden]="etat() === 'indisponible'"></div>
      @if (etat() === 'indisponible') {
        <p role="status" class="ts-carte__corps precision">
          Le fond de carte n'a pas pu être affiché sur ce poste : chaque route reste détaillée dans son tableau.
        </p>
      }
      <div class="ts-carte__corps">
        <ul class="legende" aria-label="Légende de la carte des routes">
          @for (route of donnees().routes; track route.intervenant) {
            <li>
              <svg class="echantillon" viewBox="0 0 48 16" aria-hidden="true">
                <rect x="0" y="0" width="48" height="16" [attr.fill]="couleurDuFond" />
                <line x1="4" y1="8" x2="44" y2="8" [attr.stroke]="route.couleur" stroke-width="4"
                      [attr.stroke-dasharray]="tirets(route.motif)" />
              </svg>
              <span>
                Route de {{ route.intervenant }} — {{ route.visites }} visite(s),
                {{ route.distanceKm | number: '1.1-1' }} km, {{ route.trajetMinutes }} min de trajet;
                {{ route.surLeReseau ? 'tracé par les rues' : 'visites reliées en ligne droite' }}
              </span>
            </li>
          }
        </ul>
        <figcaption class="precision">
          Carré : point de départ; cercles numérotés : séquence des visites; trait : le chemin planifié par les rues, ou
          une ligne droite d'une visite à l'autre quand le plan n'a pas de tracé. Fond de carte
          hébergé avec la plateforme — © les contributeurs d'<a href="https://www.openstreetmap.org/copyright">OpenStreetMap</a>,
          données sous licence ODbL.
        </figcaption>
      </div>
    </figure>
  `,
  styles: `
    .carte { margin: var(--ts-espace-3) 0; }
    .fond { width: 100%; height: 18rem; }
    @media (min-width: 48rem) { .fond { height: 26rem; } }
    .legende { list-style: none; margin: 0 0 var(--ts-espace-2); padding: 0; display: grid; gap: var(--ts-espace-1); }
    .legende li { display: flex; align-items: center; gap: var(--ts-espace-2); }
    .echantillon { flex: none; width: 3rem; height: 1rem; border: 1px solid var(--ts-bordure); }
    .precision { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); margin: 0; }
  `,
})
export class CarteDesRoutes {
  readonly routes = input.required<readonly VueRoute[]>();

  private readonly rendu = inject(RenduCartographique);
  private readonly archive = inject(ARCHIVE_DU_FOND_DE_CARTE);
  private readonly fond = viewChild.required<ElementRef<HTMLElement>>('fond');

  protected readonly couleurDuFond = COULEUR_DU_FOND;
  protected readonly etat = signal<EtatDeLaCarte>('chargement');
  protected readonly donnees = computed(() => donneesDeLaCarte(this.routes()));

  private carte: CarteAffichee | null = null;
  private ouverture: Promise<void> | null = null;
  private detruite = false;

  constructor() {
    afterRenderEffect(() => {
      const donnees = this.donnees();
      untracked(() => this.rendre(donnees));
    });
    inject(DestroyRef).onDestroy(() => {
      this.detruite = true;
      this.carte?.detruire();
    });
  }

  protected tirets(motif: readonly number[]): string | null {
    return motif.length ? motif.map((longueur) => longueur * 4).join(' ') : null;
  }

  private rendre(donnees: DonneesDeLaCarte): void {
    if (this.carte) {
      this.carte.dessiner(donnees);
      return;
    }
    this.ouverture ??= this.ouvrir(donnees);
  }

  private async ouvrir(donnees: DonneesDeLaCarte): Promise<void> {
    try {
      const carte = await this.rendu.afficher(this.fond().nativeElement, this.archive, donnees);
      if (this.detruite) {
        carte.detruire();
        return;
      }
      this.carte = carte;
      // Le plan a pu changer pendant l'ouverture : la carte montre le plus récent.
      if (this.donnees() !== donnees) {
        carte.dessiner(this.donnees());
      }
      this.etat.set('prete');
    } catch {
      this.etat.set('indisponible');
    }
  }
}
