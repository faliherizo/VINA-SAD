/**
 * Produit les icônes de l'application, à partir d'une seule source vectorielle.
 *
 * <p>Écrit plutôt que dessiné à la main, et versionné avec le reste : une icône déposée dans un
 * dossier sans script associé se retrouve, six mois plus tard, sans personne pour dire comment la
 * refaire à une autre taille — et l'on finit par en agrandir une petite, ce que les magasins
 * refusent.
 *
 * <p>Trois formats, parce que les deux systèmes n'en demandent pas les mêmes :
 *
 * <ul>
 *   <li><strong>icon.png</strong> — 1024 × 1024, sans transparence : iOS refuse un canal alpha, et
 *       arrondit lui-même les coins. Un carré aux coins déjà arrondis se retrouve doublement
 *       rogné ;</li>
 *   <li><strong>adaptive-icon.png</strong> — 1024 × 1024 avec marge : Android rogne l'icône selon
 *       la forme du lanceur (cercle, écusson, goutte), et ce qui touche le bord disparaît. La
 *       marque tient donc dans les deux tiers centraux ;</li>
 *   <li><strong>splash.png</strong> — l'écran d'attente, sur fond plein.</li>
 * </ul>
 *
 * <p>Exécution : <code>node outils/produire-les-icones.mjs</code>. Les fichiers produits sont
 * versionnés — la chaîne de construction des magasins ne doit pas dépendre de rsvg.
 */
import { execFileSync } from 'node:child_process';
import { mkdirSync, writeFileSync, unlinkSync } from 'node:fs';
import { dirname, join } from 'node:path';
import { fileURLToPath } from 'node:url';

const RACINE = join(dirname(fileURLToPath(import.meta.url)), '..');
const ASSETS = join(RACINE, 'assets');

/** L'accent de l'application, repris de src/theme.ts : une marque d'une autre couleur détonnerait. */
const ACCENT = '#0d6270';
const ENCRE = '#ffffff';

/**
 * La marque : deux lettres, comme sur le site et dans l'en-tête de l'application web.
 *
 * @param {number} marge part du côté laissée vide autour de la marque, de 0 à 0,5
 */
function marque(cote, fond, marge) {
  const utile = cote * (1 - 2 * marge);
  const taille = utile * 0.46;
  return `<svg xmlns="http://www.w3.org/2000/svg" width="${cote}" height="${cote}" viewBox="0 0 ${cote} ${cote}">
  <rect width="${cote}" height="${cote}" fill="${fond}"/>
  <text x="50%" y="50%" fill="${ENCRE}" font-family="Helvetica, Arial, sans-serif"
        font-size="${taille}" font-weight="700" letter-spacing="${taille * 0.06}"
        text-anchor="middle" dominant-baseline="central">VT</text>
</svg>`;
}

function produire(nom, svg) {
  const source = join(ASSETS, `${nom}.svg`);
  writeFileSync(source, svg);
  execFileSync('rsvg-convert', ['-o', join(ASSETS, `${nom}.png`), source]);
  // Le SVG intermédiaire ne sert qu'au rendu : le laisser ferait croire à une source modifiable,
  // alors que la source est ce fichier-ci.
  unlinkSync(source);
  process.stdout.write(`  ${nom}.png\n`);
}

mkdirSync(ASSETS, { recursive: true });
process.stdout.write('Icônes produites :\n');

// iOS : la marque occupe la surface, le système arrondit.
produire('icon', marque(1024, ACCENT, 0.06));
// Android : un tiers de marge, sans quoi le rognage du lanceur ampute les lettres.
produire('adaptive-icon', marque(1024, ACCENT, 0.17));
// Écran d'attente : la même marque, plus petite, sur le même fond.
produire('splash', marque(1024, ACCENT, 0.3));
// Icône du navigateur, pour la version web de démonstration.
produire('favicon', marque(48, ACCENT, 0.04));
