import { ChangeDetectionStrategy, Component, computed, input, output } from '@angular/core';

import { libellesDeLEcran } from '../../noyau/libelles';
import { regionDuDocument } from '../../noyau/formats-regionaux';
import { LIBELLES_GRAPHIQUE_ANALYTIQUE } from './libelles-graphique-analytique';
import { Graphique, Point } from './service-tableaux-de-bord';

/** Un point prêt à dessiner : son étiquette lisible, sa valeur, sa série (1 à 6) et sa part du total. */
interface PointDessine {
  readonly source: Point;
  readonly etiquette: string;
  readonly valeur: number | null;
  readonly texte: string;
  readonly serie: number;
  readonly part: number;
}

/** Un secteur d'anneau : son tracé SVG et sa série. */
interface Secteur {
  readonly trace: string;
  readonly serie: number;
}

const SERIES = 6;
const LARGEUR_DES_LIGNES = 600;
const HAUTEUR_DES_LIGNES = 200;
const MARGE = 12;

/**
 * Le tracé d'un secteur d'anneau entre deux fractions du tour (0 à 1), centré en (100, 100). Un secteur qui fait le
 * tour entier est fermé juste avant : un arc SVG dont les deux extrémités se confondent ne se dessine pas.
 */
export function traceDuSecteur(debut: number, fin: number, rayon = 90, interieur = 54): string {
  const borne = Math.min(fin, debut + 0.9999);
  const point = (fraction: number, r: number): string => {
    const angle = 2 * Math.PI * fraction - Math.PI / 2;
    return `${(100 + r * Math.cos(angle)).toFixed(2)} ${(100 + r * Math.sin(angle)).toFixed(2)}`;
  };
  const grand = borne - debut > 0.5 ? 1 : 0;
  return `M ${point(debut, rayon)} A ${rayon} ${rayon} 0 ${grand} 1 ${point(borne, rayon)} `
    + `L ${point(borne, interieur)} A ${interieur} ${interieur} 0 ${grand} 0 ${point(debut, interieur)} Z`;
}

/**
 * Le graphique d'une tuile de tableau de bord (critère 11.3, ADR-0139), dessiné sans bibliothèque : barres en HTML,
 * lignes et anneau en SVG, indicateur en texte.
 *
 * <p>Accessible (WCAG 2.2 AA) : le graphique porte un résumé comme nom accessible, et son <strong>tableau de données
 * équivalent</strong> le suit; la couleur ne porte jamais seule le sens — chaque série a son motif, son étiquette et
 * sa valeur écrites; les couleurs sont des jetons au contraste calculé (≥ 5:1 sur chaque surface, thème clair et
 * sombre), les textes ceux de la page. Aucun texte n'est dessiné dans un SVG mis à l'échelle : il resterait lisible à
 * aucune largeur.
 */
@Component({
  selector: 'ts-graphique-analytique',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <figure class="graphique">
      @if (donnees().type === 'INDICATEUR') {
        <p class="indicateur" role="img" [attr.aria-label]="resume()">
          <span class="indicateur__valeur">{{ points()[0]?.texte }}</span>
          <span class="indicateur__mesure">{{ mesure() }}</span>
        </p>
        @if (forable() && points()[0]; as seul) {
          <button type="button" class="ts-bouton ts-bouton--compact detail"
                  [attr.aria-label]="t('ecran.graphique-analytique.voir-le-detail-de-l-indicateur', { titre: titre() })"
                  (click)="forer.emit(seul.source)">{{ t('ecran.graphique-analytique.voir-le-detail') }}</button>
        }
      } @else if (points().length === 0) {
        <p class="vide">{{ t('ecran.graphique-analytique.aucune-donnee') }}</p>
      } @else if (donnees().type === 'BARRES') {
        <div class="barres" role="img" [attr.aria-label]="resume()">
          @for (point of points(); track $index) {
            <div class="barre">
              <span class="barre__etiquette">{{ point.etiquette }}</span>
              <span class="barre__piste">
                <span class="barre__trait" [style.width.%]="largeur(point)"></span>
              </span>
              <span class="barre__valeur">{{ point.texte }}</span>
            </div>
          }
        </div>
      } @else if (donnees().type === 'LIGNES') {
        <div class="lignes" role="img" [attr.aria-label]="resume()">
          <p class="axe">{{ t('ecran.graphique-analytique.axe-maximum', { valeur: format(bornes().maximum) }) }}</p>
          <svg class="lignes__trace" viewBox="0 0 600 200" focusable="false" aria-hidden="true">
            <line class="lignes__axe" x1="0" y1="199" x2="600" y2="199" />
            <polyline class="lignes__courbe" [attr.points]="courbe()" />
            @for (sommet of sommets(); track $index) {
              <circle class="lignes__sommet" [attr.cx]="sommet.x" [attr.cy]="sommet.y" r="6" />
            }
          </svg>
          <p class="axe">{{ t('ecran.graphique-analytique.axe-minimum', { valeur: format(bornes().minimum) }) }}</p>
          <p class="axe axe--abscisses">
            <span>{{ points()[0]!.etiquette }}</span>
            <span>{{ points()[points().length - 1]!.etiquette }}</span>
          </p>
        </div>
      } @else if (total() === 0) {
        <p class="vide">{{ t('ecran.graphique-analytique.aucune-valeur-a-repartir') }}</p>
      } @else {
        <div class="anneau" role="img" [attr.aria-label]="resume()">
          <svg class="anneau__trace" viewBox="0 0 200 200" focusable="false" aria-hidden="true">
            <defs>
              @for (serie of series; track serie) {
                <pattern [attr.id]="motif(serie)" width="8" height="8" patternUnits="userSpaceOnUse"
                         [attr.patternTransform]="serie % 2 === 0 ? 'rotate(45)' : null">
                  <rect width="8" height="8" [attr.class]="'serie-' + serie" />
                  @switch (serie) {
                    @case (2) { <line x1="0" y1="0" x2="0" y2="8" class="texture" /> }
                    @case (3) { <circle cx="4" cy="4" r="1.6" class="texture texture--plein" /> }
                    @case (4) { <path d="M0 4 H8 M4 0 V8" class="texture" /> }
                    @case (5) { <line x1="0" y1="4" x2="8" y2="4" class="texture" /> }
                    @case (6) { <path d="M0 0 L8 8 M8 0 L0 8" class="texture" /> }
                  }
                </pattern>
              }
            </defs>
            @for (secteur of secteurs(); track $index) {
              <path class="anneau__secteur" [attr.d]="secteur.trace" [attr.fill]="'url(#' + motif(secteur.serie) + ')'" />
            }
          </svg>
          <ul class="legende">
            @for (point of points(); track $index) {
              <li>
                <svg class="legende__pastille" viewBox="0 0 16 16" focusable="false" aria-hidden="true">
                  <rect width="16" height="16" rx="3" [attr.fill]="'url(#' + motif(point.serie) + ')'" />
                </svg>
                <span>{{ point.etiquette }} — {{ point.texte }} ({{ pourcentage(point.part) }})</span>
              </li>
            }
          </ul>
        </div>
      }
      @if (donnees().tronque) {
        <figcaption class="note">{{ t('ecran.graphique-analytique.groupes-tronques', { points: points().length }) }}</figcaption>
      }
    </figure>

    @if (donnees().type !== 'INDICATEUR' && points().length > 0) {
      <details class="donnees">
        <summary>{{ t('ecran.graphique-analytique.tableau-des-donnees') }}</summary>
        <div class="ts-tableau-cadre" tabindex="0" role="region"
             [attr.aria-label]="t('ecran.graphique-analytique.donnees-du-graphique', { titre: titre() })">
          <table class="ts-tableau">
            <caption class="ts-lecteur-ecran">{{ t('ecran.graphique-analytique.donnees-du-graphique', { titre: titre() }) }}</caption>
            <thead>
              <tr>
                <th scope="col">{{ regroupement() }}</th>
                <th scope="col">{{ mesure() }}</th>
                @if (donnees().type === 'ANNEAU') {
                  <th scope="col">{{ t('ecran.graphique-analytique.part') }}</th>
                }
                @if (forable()) {
                  <th scope="col">{{ t('ecran.graphique-analytique.detail') }}</th>
                }
              </tr>
            </thead>
            <tbody>
              @for (point of points(); track $index) {
                <tr>
                  <th scope="row">{{ point.etiquette }}</th>
                  <td>{{ point.texte }}</td>
                  @if (donnees().type === 'ANNEAU') {
                    <td>{{ pourcentage(point.part) }}</td>
                  }
                  @if (forable()) {
                    <td>
                      @if (point.source.autres || point.source.vide) {
                        <span class="sans-detail">{{ t('ecran.graphique-analytique.sans-detail') }}</span>
                      } @else {
                        <button type="button" class="ts-bouton ts-bouton--compact"
                                [attr.aria-label]="t('ecran.graphique-analytique.voir-le-detail-du-groupe', { groupe: point.etiquette })"
                                (click)="forer.emit(point.source)">{{ t('ecran.graphique-analytique.detail') }}</button>
                      }
                    </td>
                  }
                </tr>
              }
            </tbody>
          </table>
        </div>
      </details>
    }
  `,
  styles: `
    :host { display: flex; flex-direction: column; gap: var(--ts-espace-3); min-width: 0; }
    .graphique { margin: 0; display: flex; flex-direction: column; gap: var(--ts-espace-2); min-width: 0; }
    .indicateur { margin: 0; display: flex; flex-direction: column; gap: var(--ts-espace-1); }
    .indicateur__valeur { font-size: var(--ts-taille-xxl); font-weight: var(--ts-graisse-forte); color: var(--ts-texte); }
    .indicateur__mesure, .note, .vide, .axe { margin: 0; color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); }
    .barres { display: flex; flex-direction: column; gap: var(--ts-espace-2); }
    .barre { display: grid; grid-template-columns: minmax(0, 9rem) minmax(0, 1fr) auto; gap: var(--ts-espace-2); align-items: center; }
    .barre__etiquette { overflow-wrap: anywhere; font-size: var(--ts-taille-s); color: var(--ts-texte); }
    .barre__piste { display: block; height: 1rem; border-bottom: 1px solid var(--ts-bordure-forte); }
    .barre__trait { display: block; height: 100%; min-width: 2px; background: var(--ts-serie-1); border-radius: 0 var(--ts-rayon-s) var(--ts-rayon-s) 0; }
    .barre__valeur { font-variant-numeric: tabular-nums; font-size: var(--ts-taille-s); color: var(--ts-texte); }
    .lignes { display: flex; flex-direction: column; gap: var(--ts-espace-1); }
    .lignes__trace { width: 100%; height: auto; display: block; }
    .lignes__axe { stroke: var(--ts-bordure-forte); stroke-width: 1; }
    .lignes__courbe { fill: none; stroke: var(--ts-serie-1); stroke-width: 4; stroke-linejoin: round; }
    .lignes__sommet { fill: var(--ts-serie-1); stroke: var(--ts-surface); stroke-width: 2; }
    .axe--abscisses { display: flex; justify-content: space-between; gap: var(--ts-espace-2); overflow-wrap: anywhere; }
    .anneau { display: flex; flex-wrap: wrap; gap: var(--ts-espace-4); align-items: center; }
    .anneau__trace { width: 10rem; height: 10rem; flex: none; }
    .anneau__secteur { stroke: var(--ts-surface); stroke-width: 2; }
    .serie-1 { fill: var(--ts-serie-1); } .serie-2 { fill: var(--ts-serie-2); } .serie-3 { fill: var(--ts-serie-3); }
    .serie-4 { fill: var(--ts-serie-4); } .serie-5 { fill: var(--ts-serie-5); } .serie-6 { fill: var(--ts-serie-6); }
    .texture { stroke: var(--ts-surface); stroke-width: 2; fill: none; }
    .texture--plein { fill: var(--ts-surface); stroke: none; }
    .legende { list-style: none; margin: 0; padding: 0; display: flex; flex-direction: column; gap: var(--ts-espace-2); min-width: 0; flex: 1 1 12rem; }
    .legende li { display: flex; gap: var(--ts-espace-2); align-items: center; overflow-wrap: anywhere; font-size: var(--ts-taille-s); color: var(--ts-texte); }
    .legende__pastille { width: 1rem; height: 1rem; flex: none; }
    .donnees summary { cursor: pointer; min-height: 44px; display: flex; align-items: center; color: var(--ts-accent-fort); font-weight: var(--ts-graisse-moyenne); }
    .ts-tableau-cadre { overflow-x: auto; max-width: 100%; }
    .detail { align-self: flex-start; min-height: 44px; }
    .ts-tableau .ts-bouton { min-height: 44px; min-width: 44px; }
    .sans-detail { color: var(--ts-texte-attenue); font-size: var(--ts-taille-s); }
  `,
})
export class GraphiqueAnalytique {
  protected readonly t = libellesDeLEcran(LIBELLES_GRAPHIQUE_ANALYTIQUE);
  readonly donnees = input.required<Graphique>();
  readonly titre = input.required<string>();
  /** Ce que la valeur mesure, en clair : en-tête du tableau et précision de l'indicateur. */
  readonly mesure = input.required<string>();
  /** La colonne des groupes, en-tête du tableau. */
  readonly regroupement = input('');
  /** Distingue les motifs SVG de plusieurs graphiques d'une même page. */
  readonly identifiant = input.required<string>();
  /** US-618 (critère 11.2) : vrai si chaque point ouvre le détail des lignes qui le composent. */
  readonly forable = input(false);
  /** Le point dont la personne demande le détail. */
  readonly forer = output<Point>();

  protected readonly series = Array.from({ length: SERIES }, (_, rang) => rang + 1);

  protected readonly total = computed(() =>
    this.donnees().points.reduce((somme, point) => somme + Math.abs(point.valeur ?? 0), 0),
  );

  protected readonly points = computed<readonly PointDessine[]>(() => {
    const total = this.total();
    return this.donnees().points.map((point, rang) => ({
      source: point,
      etiquette: this.etiquette(point),
      valeur: point.valeur ?? null,
      texte: this.format(point.valeur ?? null),
      serie: (rang % SERIES) + 1,
      part: total === 0 ? 0 : Math.abs(point.valeur ?? 0) / total,
    }));
  });

  protected readonly bornes = computed(() => {
    const valeurs = this.points().map((point) => point.valeur).filter((valeur): valeur is number => valeur !== null);
    return { minimum: valeurs.length ? Math.min(...valeurs) : null, maximum: valeurs.length ? Math.max(...valeurs) : null };
  });

  protected readonly sommets = computed<readonly { x: string; y: string }[]>(() => {
    const { minimum, maximum } = this.bornes();
    const points = this.points();
    const bas = minimum ?? 0;
    const etendue = (maximum ?? 0) - bas || 1;
    const pas = points.length > 1 ? (LARGEUR_DES_LIGNES - 2 * MARGE) / (points.length - 1) : 0;
    return points.flatMap((point, rang) => point.valeur === null ? [] : [{
      x: (MARGE + rang * pas).toFixed(1),
      y: (HAUTEUR_DES_LIGNES - MARGE - ((point.valeur - bas) / etendue) * (HAUTEUR_DES_LIGNES - 2 * MARGE)).toFixed(1),
    }]);
  });

  protected readonly courbe = computed(() => this.sommets().map((sommet) => `${sommet.x},${sommet.y}`).join(' '));

  protected readonly secteurs = computed<readonly Secteur[]>(() => {
    let debut = 0;
    return this.points().filter((point) => point.part > 0).map((point) => {
      const secteur = { trace: traceDuSecteur(debut, debut + point.part), serie: point.serie };
      debut += point.part;
      return secteur;
    });
  });

  protected readonly resume = computed(() => {
    const titre = this.titre();
    if (this.donnees().type === 'INDICATEUR') {
      return this.t('ecran.graphique-analytique.resume-indicateur', { titre, valeur: this.points()[0]?.texte ?? '' });
    }
    const { minimum, maximum } = this.bornes();
    return this.points().length === 0 ? this.t('ecran.graphique-analytique.resume-vide', { titre })
      : this.t('ecran.graphique-analytique.resume-groupes', {
        titre, groupes: this.points().length, minimum: this.format(minimum), maximum: this.format(maximum),
      });
  });

  protected largeur(point: PointDessine): number {
    const plus = Math.max(...this.points().map((candidat) => Math.abs(candidat.valeur ?? 0)));
    return plus === 0 ? 0 : (Math.abs(point.valeur ?? 0) / plus) * 100;
  }

  protected motif(serie: number): string {
    return `${this.identifiant()}-motif-${serie}`;
  }

  protected format(valeur: number | null): string {
    return valeur === null ? '—' : new Intl.NumberFormat(regionDuDocument(), { maximumFractionDigits: 2 }).format(valeur);
  }

  protected pourcentage(part: number): string {
    return new Intl.NumberFormat(regionDuDocument(), { style: 'percent', maximumFractionDigits: 1 }).format(part);
  }

  private etiquette(point: Point): string {
    if (point.autres) {
      return this.t('ecran.graphique-analytique.autres');
    }
    return point.vide ? this.t('ecran.graphique-analytique.sans-valeur') : point.etiquette;
  }
}
