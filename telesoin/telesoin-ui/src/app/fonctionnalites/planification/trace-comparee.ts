import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { decoderLaPolyligne } from './cartographie/polyligne';
import type { Position } from './cartographie/donnees-de-la-carte';
import { LIBELLES_TRACE_COMPAREE } from './libelles-trace-comparee';

/** Le tracé de la route exécutée (ADR-0207) : positions relevées pendant la tournée, heures locales. */
export interface VueTraceExecutee {
  readonly polyligne: string;
  readonly positions: number;
  readonly premiere: string;
  readonly derniere: string;
}

const LARGEUR = 320;
const HAUTEUR = 200;
const MARGE = 12;

/**
 * Les points des deux tracés, ramenés au même cadre : la longitude se resserre selon la latitude moyenne, pour que la
 * forme du chemin reste celle de la carte. Rend `null` sans aucun point à dessiner.
 */
export function projeter(traces: readonly (readonly Position[])[]): ((position: Position) => string) | null {
  const tous = traces.flat();
  if (tous.length === 0) {
    return null;
  }
  const longitudes = tous.map(([longitude]) => longitude);
  const latitudes = tous.map(([, latitude]) => latitude);
  const ouest = Math.min(...longitudes);
  const sud = Math.min(...latitudes);
  const nord = Math.max(...latitudes);
  const resserrement = Math.cos(((sud + nord) / 2) * Math.PI / 180);
  const largeur = Math.max((Math.max(...longitudes) - ouest) * resserrement, 1e-6);
  const hauteur = Math.max(nord - sud, 1e-6);
  const echelle = Math.min((LARGEUR - 2 * MARGE) / largeur, (HAUTEUR - 2 * MARGE) / hauteur);
  return ([longitude, latitude]) => {
    const x = MARGE + (longitude - ouest) * resserrement * echelle;
    const y = HAUTEUR - MARGE - (latitude - sud) * echelle;
    return `${x.toFixed(1)},${y.toFixed(1)}`;
  };
}

/**
 * Le tracé planifié et le tracé exécuté d'une route, côte à côte (critère 6.6, ADR-0207). Les deux se distinguent par
 * le trait — plein pour le planifié, pointillé pour l'exécuté — et la légende le dit en mots : jamais par la seule
 * couleur. Une phrase résume le tracé exécuté pour qui ne voit pas le dessin.
 */
@Component({
  selector: 'ts-trace-comparee',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <figure class="trace" [attr.aria-labelledby]="'legende-trace-' + intervenant()">
      @if (dessin(); as d) {
        <svg [attr.viewBox]="'0 0 ' + largeur + ' ' + hauteur" role="img" focusable="false"
             [attr.aria-label]="resume()">
          @if (d.planifie) {
            <polyline class="trace__planifie" [attr.points]="d.planifie" />
          }
          @if (d.execute) {
            <polyline class="trace__execute" [attr.points]="d.execute" />
          }
        </svg>
      }
      <figcaption [id]="'legende-trace-' + intervenant()">
        <p class="trace__titre">{{ t('ecran.trace-comparee.trace-de-la-route', { intervenant: intervenant() }) }}</p>
        <ul class="trace__legende">
          <li><span class="trace__echantillon trace__echantillon--planifie" aria-hidden="true"></span>
            {{ t('ecran.trace-comparee.trait-plein-route-planifiee') }}</li>
          <li><span class="trace__echantillon trace__echantillon--execute" aria-hidden="true"></span>
            {{ t('ecran.trace-comparee.pointilles-route-executee') }}</li>
        </ul>
        <p>{{ resume() }}</p>
      </figcaption>
    </figure>
  `,
  styles: `
    .trace { margin: 0; display: grid; gap: var(--ts-espace-2); }
    svg { width: 100%; max-width: 30rem; height: auto; border: 1px solid var(--ts-bordure-forte); border-radius: var(--ts-rayon-s); background: var(--ts-surface); }
    polyline { fill: none; stroke-width: 3; stroke-linejoin: round; stroke-linecap: round; }
    .trace__planifie { stroke: var(--ts-texte-attenue); }
    .trace__execute { stroke: var(--ts-accent); stroke-dasharray: 6 4; }
    figcaption p { margin: 0; }
    .trace__titre { font-weight: var(--ts-graisse-forte); }
    .trace__legende { list-style: none; margin: 0; padding: 0; display: flex; flex-wrap: wrap; gap: var(--ts-espace-3); }
    .trace__legende li { display: flex; align-items: center; gap: var(--ts-espace-1); }
    .trace__echantillon { display: inline-block; width: 2rem; border-top-width: 3px; }
    .trace__echantillon--planifie { border-top-style: solid; border-top-color: var(--ts-texte-attenue); }
    .trace__echantillon--execute { border-top-style: dashed; border-top-color: var(--ts-accent); }
  `,
})
export class TraceComparee {
  protected readonly t = libellesDeLEcran(LIBELLES_TRACE_COMPAREE);
  protected readonly largeur = LARGEUR;
  protected readonly hauteur = HAUTEUR;

  readonly intervenant = input.required<string>();
  readonly tracePlanifie = input<string | null>(null);
  readonly traceExecutee = input<VueTraceExecutee | null>(null);

  private readonly planifie = computed(() => decoderLaPolyligne(this.tracePlanifie() ?? '') ?? []);
  private readonly execute = computed(() => decoderLaPolyligne(this.traceExecutee()?.polyligne ?? '') ?? []);

  protected readonly dessin = computed(() => {
    const projection = projeter([this.planifie(), this.execute()]);
    if (!projection) {
      return null;
    }
    const points = (trace: readonly Position[]) => (trace.length > 0 ? trace.map(projection).join(' ') : null);
    return { planifie: points(this.planifie()), execute: points(this.execute()) };
  });

  protected readonly resume = computed(() => {
    const trace = this.traceExecutee();
    if (!trace) {
      return this.t('ecran.trace-comparee.aucune-position-pendant-la-tournee', { intervenant: this.intervenant() });
    }
    return this.t('ecran.trace-comparee.positions-relevees-de-a', {
      intervenant: this.intervenant(), positions: trace.positions,
      premiere: trace.premiere.slice(11, 16), derniere: trace.derniere.slice(11, 16),
    });
  });
}
