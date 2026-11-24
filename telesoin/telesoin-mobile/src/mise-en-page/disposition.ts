import { theme } from '../theme';

/**
 * Disposition de l'application selon la surface de l'écran (Devis 23.6, WCAG 1.3.4, ADR-0085).
 *
 * <p>Pure, sans React Native : les écrans la lisent par `useDisposition` (`navigation.tsx`), et les
 * essais Node l'éprouvent à chaque surface de référence — portrait et paysage, téléphone et
 * tablette. Ce qui se décide ici est ce qui empêcherait une fonction de disparaître en tournant
 * l'appareil : où va la barre d'onglets, quelle hauteur garde le contenu, combien de colonnes.
 */

/** Surface que l'application occupe réellement : la fenêtre, zone sûre déduite. */
export interface Surface {
  readonly largeur: number;
  readonly hauteur: number;
}

export type Orientation = 'portrait' | 'paysage';
export type Appareil = 'telephone' | 'tablette';
export type PositionDeLaBarre = 'bas' | 'cote';

export interface Disposition {
  readonly orientation: Orientation;
  readonly appareil: Appareil;
  readonly barre: PositionDeLaBarre;
  readonly colonnes: 1 | 2;
  /** Largeur maximale du contenu d'un écran, centré au-delà. */
  readonly largeurDuContenu: number;
  readonly tailleDuLibelle: 10 | 12;
}

export interface PlanDeLaBarre {
  readonly largeurDUnOnglet: number;
  readonly hauteurDUnOnglet: number;
  /** Vrai quand les onglets, à leur hauteur minimale, dépassent la hauteur : la barre défile. */
  readonly defile: boolean;
}

/** Plus petit côté d'une tablette : le seuil usuel des deux systèmes (600 points). */
export const PLUS_PETIT_COTE_D_UNE_TABLETTE = 600;

/**
 * Sous cette hauteur, en paysage, la barre quitte le bas de l'écran pour le côté.
 *
 * <p>Un téléphone couché n'a que 320 à 430 points de haut. Une barre de soixante points en bas,
 * ajoutée à l'avis d'appel ou de message, laissait au contenu moins de la moitié de l'écran ; sur
 * le côté, elle prend de la largeur, qui abonde dans cette position.
 */
export const HAUTEUR_SOUS_LAQUELLE_LA_BARRE_VA_SUR_LE_COTE = 500;

/** Assez large pour « Questions » à douze points, avec la marge de chaque côté. */
export const LARGEUR_DU_RAIL = 112;

/** Hauteur occupée par la barre en bas : la cible et la bordure. */
export const HAUTEUR_DE_LA_BARRE_EN_BAS = theme.cibleMinimale + theme.espace2;

export const LARGEUR_POUR_DEUX_COLONNES = 960;

/** Au-delà, une ligne de texte de dix-huit points devient trop longue pour être suivie. */
export const LARGEUR_DE_LECTURE = 720;

export const LARGEUR_MAXIMALE_A_DEUX_COLONNES = 1200;

/** Sous cette largeur, six libellés ne tiennent qu'à dix points (voir `BarreDOnglets`). */
export const LARGEUR_SOUS_LAQUELLE_LE_LIBELLE_RETRECIT = 360;

/**
 * Une dimension illisible vaut zéro.
 *
 * <p>React Native rend parfois une fenêtre nulle au tout premier rendu. Lever une erreur
 * blanchirait l'application à l'ouverture ; la surface nulle donne la disposition du portrait,
 * celle qui tient partout, et le rendu suivant apporte la vraie.
 */
function dimension(valeur: number): number {
  return Number.isFinite(valeur) && valeur > 0 ? valeur : 0;
}

export function disposer(surface: Surface): Disposition {
  const largeur = dimension(surface.largeur);
  const hauteur = dimension(surface.hauteur);
  const orientation: Orientation = largeur > hauteur ? 'paysage' : 'portrait';
  const appareil: Appareil =
    Math.min(largeur, hauteur) >= PLUS_PETIT_COTE_D_UNE_TABLETTE ? 'tablette' : 'telephone';
  const barre: PositionDeLaBarre =
    orientation === 'paysage' && hauteur < HAUTEUR_SOUS_LAQUELLE_LA_BARRE_VA_SUR_LE_COTE ? 'cote' : 'bas';
  const largeurUtile = barre === 'cote' ? largeur - LARGEUR_DU_RAIL : largeur;
  const colonnes = largeurUtile >= LARGEUR_POUR_DEUX_COLONNES ? 2 : 1;
  const plafond = colonnes === 2 ? LARGEUR_MAXIMALE_A_DEUX_COLONNES : LARGEUR_DE_LECTURE;
  return {
    orientation,
    appareil,
    barre,
    colonnes,
    largeurDuContenu: Math.min(largeurUtile, plafond),
    tailleDuLibelle: barre === 'bas' && largeur < LARGEUR_SOUS_LAQUELLE_LE_LIBELLE_RETRECIT ? 10 : 12,
  };
}

/** Taille de chaque onglet : partage de la largeur en bas, de la hauteur sur le côté. */
export function planDeLaBarre(disposition: Disposition, surface: Surface, nombreDOnglets: number): PlanDeLaBarre {
  const nombre = Math.max(1, Math.floor(nombreDOnglets));
  if (disposition.barre === 'bas') {
    return {
      largeurDUnOnglet: dimension(surface.largeur) / nombre,
      hauteurDUnOnglet: theme.cibleMinimale,
      defile: false,
    };
  }
  const partage = dimension(surface.hauteur) / nombre;
  return {
    largeurDUnOnglet: LARGEUR_DU_RAIL,
    hauteurDUnOnglet: Math.max(theme.cibleMinimale, partage),
    defile: partage < theme.cibleMinimale,
  };
}

/** Hauteur laissée au contenu de l'écran, barre d'onglets déduite. */
export function hauteurDuContenu(disposition: Disposition, surface: Surface): number {
  const hauteur = dimension(surface.hauteur);
  return disposition.barre === 'bas' ? hauteur - HAUTEUR_DE_LA_BARRE_EN_BAS : hauteur;
}

/** Largeur d'une colonne, marges et gouttière déduites. */
export function largeurDUneColonne(disposition: Disposition): number {
  const interieur = disposition.largeurDuContenu - 2 * theme.espace4;
  return disposition.colonnes === 2 ? (interieur - theme.espace4) / 2 : interieur;
}
