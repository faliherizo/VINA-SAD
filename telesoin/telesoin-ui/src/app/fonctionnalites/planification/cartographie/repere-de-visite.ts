/** Rapport de pixels des images de repère : net sur les écrans à haute densité. */
export const DENSITE_DES_REPERES = 2;
const COTE = 26;

export interface ImageDeRepere {
  readonly width: number;
  readonly height: number;
  readonly data: Uint8ClampedArray;
}

/**
 * Image d'un repère de visite (ADR-0097) : un disque blanc cerclé de la couleur de la route, et le rang de la visite en
 * texte foncé — 16:1 sur le blanc. Dessinée dans le navigateur parce que le fond de carte n'embarque aucune police :
 * c'est le numéro, et non la couleur, qui dit la séquence (WCAG 1.4.1).
 */
export function imageDuRepere(rang: number, couleur: string, document: Document): ImageDeRepere {
  return dessiner(document, (contexte, cote) => {
    contexte.beginPath();
    contexte.arc(cote / 2, cote / 2, cote / 2 - 3 * DENSITE_DES_REPERES, 0, 2 * Math.PI);
    contexte.fillStyle = '#ffffff';
    contexte.fill();
    contexte.lineWidth = 3 * DENSITE_DES_REPERES;
    contexte.strokeStyle = couleur;
    contexte.stroke();
    contexte.fillStyle = '#1a1a1a';
    contexte.font = `bold ${(rang > 9 ? 10 : 12) * DENSITE_DES_REPERES}px sans-serif`;
    contexte.textAlign = 'center';
    contexte.textBaseline = 'middle';
    contexte.fillText(String(rang), cote / 2, cote / 2 + DENSITE_DES_REPERES);
  });
}

/** Image du point de départ : un carré plein de la couleur de la route, comme sur le schéma et dans la légende. */
export function imageDuDepart(couleur: string, document: Document): ImageDeRepere {
  return dessiner(document, (contexte, cote) => {
    const marge = 7 * DENSITE_DES_REPERES;
    contexte.fillStyle = couleur;
    contexte.fillRect(marge, marge, cote - 2 * marge, cote - 2 * marge);
    contexte.lineWidth = 2 * DENSITE_DES_REPERES;
    contexte.strokeStyle = '#ffffff';
    contexte.strokeRect(marge, marge, cote - 2 * marge, cote - 2 * marge);
  });
}

function dessiner(document: Document, trait: (contexte: CanvasRenderingContext2D, cote: number) => void): ImageDeRepere {
  const cote = COTE * DENSITE_DES_REPERES;
  const toile = document.createElement('canvas');
  toile.width = cote;
  toile.height = cote;
  const contexte = toile.getContext('2d');
  if (!contexte) {
    throw new Error('Dessin 2D indisponible : les repères de la carte ne peuvent pas être produits.');
  }
  trait(contexte, cote);
  const image = contexte.getImageData(0, 0, cote, cote);
  return { width: image.width, height: image.height, data: image.data };
}
