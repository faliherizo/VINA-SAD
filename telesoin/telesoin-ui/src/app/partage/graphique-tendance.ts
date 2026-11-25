import { ChangeDetectionStrategy, Component, computed, input } from '@angular/core';
import { libellesDeLEcran } from '../noyau/libelles';
import { LIBELLES_GRAPHIQUE_TENDANCE } from './libelles-graphique-tendance';

export interface PointTendance {
  readonly priseA: string;
  readonly valeur: number;
  readonly transmiseEnDiffere: boolean;
}

interface PointTrace {
  readonly x: number;
  readonly y: number;
  readonly valeur: number;
  readonly priseA: string;
  readonly differe: boolean;
}

/**
 * Tendance longitudinale d'un paramètre, avec la <strong>bande de normalité superposée</strong>.
 *
 * <p>C'est ce qui fait la différence avec une simple courbe : une valeur ne se lit pas dans l'absolu
 * mais par rapport aux bornes de l'usager. La bande rend la sortie de seuil visible sans lecture
 * chiffrée, et les points transmis en différé sont marqués distinctement — une valeur reçue trois
 * jours après avoir été prise ne s'interprète pas comme une valeur du jour.
 *
 * <p>Tracé en SVG, sans bibliothèque tierce : quelques dizaines de lignes suffisent, et la surface
 * de dépendances d'une application clinique n'a pas à s'alourdir pour cela.
 *
 * <p>Accessibilité : le graphique porte un résumé textuel, et les valeurs demeurent lisibles par un
 * lecteur d'écran dans le tableau associé, masqué visuellement.
 */
@Component({
  selector: 'ts-graphique-tendance',
  changeDetection: ChangeDetectionStrategy.OnPush,
  template: `
    <figure class="graphique">
      <figcaption class="ts-lecteur-ecran">{{ resume() }}</figcaption>

      <svg
        [attr.viewBox]="'0 0 ' + largeur + ' ' + hauteur"
        preserveAspectRatio="none"
        role="img"
        [attr.aria-label]="resume()"
      >
        @if (bande(); as zone) {
          <rect
            class="bande"
            x="0"
            [attr.y]="zone.y"
            [attr.width]="largeur"
            [attr.height]="zone.hauteur"
          />
        }

        @if (points().length > 1) {
          <polyline class="courbe" [attr.points]="ligne()" />
        }

        @for (point of points(); track point.priseA) {
          <rect
            class="marque"
            [class.marque--differee]="point.differe"
            [class.marque--hors-seuil]="horsSeuil(point.valeur)"
            [attr.x]="point.x - demiLargeurMarque"
            [attr.y]="point.y - demiHauteurMarque"
            [attr.width]="demiLargeurMarque * 2"
            [attr.height]="demiHauteurMarque * 2"
          />
        }
      </svg>

      <table class="ts-lecteur-ecran">
        <caption>
          {{ t('ecran.graphique-tendance.valeurs-relevees', { libelle: libelle() }) }}
        </caption>
        <tbody>
          @for (point of points(); track point.priseA) {
            <tr>
              <th scope="row">{{ point.priseA }}</th>
              <td>{{ point.valeur }} {{ unite() }}</td>
            </tr>
          }
        </tbody>
      </table>
    </figure>
  `,
  styles: `
    .graphique {
      margin: 0;
    }

    svg {
      display: block;
      width: 100%;
      height: 6rem;
      overflow: visible;
    }

    .bande {
      fill: var(--ts-succes);
      opacity: 0.1;
    }

    .courbe {
      fill: none;
      stroke: var(--ts-accent);
      stroke-width: 2;
      stroke-linejoin: round;
      stroke-linecap: round;
      vector-effect: non-scaling-stroke;
    }

    /* Repère vertical plutôt que disque : le SVG est étiré horizontalement pour occuper
       toute la largeur disponible, ce qui déformerait un cercle en ellipse. Un rectangle
       reste un rectangle quelle que soit l'échelle. */
    .marque {
      fill: var(--ts-accent);
    }

    .marque--hors-seuil {
      fill: var(--ts-urgente);
    }

    /* Une mesure transmise en différé se distingue : elle ne dit pas l'état du jour. */
    .marque--differee {
      fill: var(--ts-vigilance);
    }
  `,
})
export class GraphiqueTendance {
  protected readonly t = libellesDeLEcran(LIBELLES_GRAPHIQUE_TENDANCE);
  readonly libelle = input.required<string>();
  readonly unite = input<string>('');
  readonly valeurs = input.required<readonly PointTendance[]>();
  readonly borneInferieure = input<number | null>(null);
  readonly borneSuperieure = input<number | null>(null);

  protected readonly largeur = 100;
  protected readonly hauteur = 40;

  /** Dimensions du repère, exprimées dans le repère du viewBox. */
  protected readonly demiLargeurMarque = 0.4;
  protected readonly demiHauteurMarque = 1.6;

  /** Échelle verticale : les valeurs et les bornes tiennent toutes dans le cadre, avec une marge. */
  private readonly echelle = computed(() => {
    const valeurs = this.valeurs().map((point) => point.valeur);
    const bornes = [this.borneInferieure(), this.borneSuperieure()].filter(
      (borne): borne is number => borne !== null,
    );
    const ensemble = [...valeurs, ...bornes];

    if (ensemble.length === 0) {
      return { minimum: 0, etendue: 1 };
    }
    const minimum = Math.min(...ensemble);
    const maximum = Math.max(...ensemble);
    const marge = (maximum - minimum) * 0.15 || 1;
    return { minimum: minimum - marge, etendue: maximum - minimum + marge * 2 };
  });

  protected readonly points = computed<readonly PointTrace[]>(() => {
    const valeurs = this.valeurs();
    if (valeurs.length === 0) {
      return [];
    }
    const pas = valeurs.length > 1 ? this.largeur / (valeurs.length - 1) : 0;

    return valeurs.map((point, index) => ({
      x: valeurs.length > 1 ? index * pas : this.largeur / 2,
      y: this.ordonnee(point.valeur),
      valeur: point.valeur,
      priseA: point.priseA,
      differe: point.transmiseEnDiffere,
    }));
  });

  protected readonly ligne = computed(() =>
    this.points()
      .map((point) => `${point.x.toFixed(2)},${point.y.toFixed(2)}`)
      .join(' '),
  );

  /** Rectangle de la zone de normalité, lorsqu'au moins une borne est définie. */
  protected readonly bande = computed(() => {
    const inferieure = this.borneInferieure();
    const superieure = this.borneSuperieure();
    if (inferieure === null && superieure === null) {
      return null;
    }
    const haut = superieure !== null ? this.ordonnee(superieure) : 0;
    const bas = inferieure !== null ? this.ordonnee(inferieure) : this.hauteur;
    return { y: haut, hauteur: Math.max(bas - haut, 1) };
  });

  protected readonly resume = computed(() => {
    const valeurs = this.valeurs();
    if (valeurs.length === 0) {
      return this.t('ecran.graphique-tendance.aucune-mesure', { libelle: this.libelle() });
    }
    const derniere = valeurs[valeurs.length - 1];
    const horsSeuil = valeurs.filter((point) => this.horsSeuil(point.valeur)).length;

    return (
      this.t('ecran.graphique-tendance.mesure-s-derniere-valeur', { libelle: this.libelle(), valeurs: valeurs.length, valeur: derniere.valeur, unite: this.unite(), horsSeuil: (horsSeuil > 0 ? this.t('ecran.graphique-tendance.dont-hors-des-seuils', { horsSeuil }) : '.') })
    );
  });

  protected horsSeuil(valeur: number): boolean {
    const inferieure = this.borneInferieure();
    const superieure = this.borneSuperieure();
    return (
      (inferieure !== null && valeur < inferieure) || (superieure !== null && valeur > superieure)
    );
  }

  /** L'axe SVG descend : une valeur haute donne une ordonnée basse. */
  private ordonnee(valeur: number): number {
    const { minimum, etendue } = this.echelle();
    return this.hauteur - ((valeur - minimum) / etendue) * this.hauteur;
  }
}
