import assert from 'node:assert/strict';
import { readdirSync, readFileSync, statSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { describe, it } from 'node:test';

/**
 * Règles de source qui gardent chaque écran utilisable couché (Devis 23.6, WCAG 1.3.4).
 *
 * <p>Les essais compilés vivent dans `.essais/mise-en-page/essais` : la racine du projet est trois
 * niveaux plus haut.
 */
const RACINE = resolve(__dirname, '../../..');
const SOURCES = join(RACINE, 'src');
const ECRANS = join(SOURCES, 'ecrans');

function fichiers(repertoire: string): string[] {
  return readdirSync(repertoire).flatMap((entree) => {
    const chemin = join(repertoire, entree);
    if (statSync(chemin).isDirectory()) return entree === 'essais' ? [] : fichiers(chemin);
    return /\.tsx?$/.test(chemin) ? [chemin] : [];
  });
}

const lire = (chemin: string) => readFileSync(chemin, 'utf8');
const ecrans = readdirSync(ECRANS).filter((nom) => nom.endsWith('.tsx'));

/** Un écran défile s'il s'enveloppe d'`Ecran` ou d'un `ScrollView`. */
const defile = (source: string) => /<(Ecran|ScrollView)\b/.test(source);

describe('Chaque écran reste utilisable en paysage', () => {
  it('l’application accepte les deux orientations (app.json)', () => {
    const configuration = JSON.parse(lire(join(RACINE, 'app.json'))) as { expo: { orientation: string } };
    assert.equal(configuration.expo.orientation, 'default');
  });

  it('aucune dimension d’écran n’est figée au démarrage (Dimensions.get)', () => {
    const figees = fichiers(SOURCES).filter((chemin) => /Dimensions\.get\(/.test(lire(chemin)));
    assert.deepEqual(figees, []);
  });

  it('chaque écran défile, lui-même ou par l’écran qui l’accueille', () => {
    const autonomes = ecrans.filter((nom) => defile(lire(join(ECRANS, nom))));
    const sansDefilement = ecrans.filter((nom) => !autonomes.includes(nom));
    for (const nom of sansDefilement) {
      const composant = nom.replace(/\.tsx$/, '');
      const hotes = autonomes.filter((hote) =>
        new RegExp(`<${composant}\\b`).test(lire(join(ECRANS, hote))),
      );
      // Un écran qui ne fait que choisir lequel montrer (« Documents », US-594) défile par l'écran qu'il rend.
      const rendus = autonomes.filter((rendu) =>
        new RegExp(`<${rendu.replace(/\.tsx$/, '')}\\b`).test(lire(join(ECRANS, nom))),
      );
      assert.ok(hotes.length > 0 || rendus.length > 0,
        `${nom} ne défile pas, ne rend aucun écran défilant, et aucun écran défilant ne l'accueille`);
    }
    assert.ok(autonomes.length >= 9, `${autonomes.length} écrans défilants seulement`);
  });

  it('aucune hauteur ni largeur fixe ne dépasse le plus petit côté d’un téléphone couché', () => {
    const PLUS_PETIT_COTE = 320;
    const excessives = fichiers(SOURCES).flatMap((chemin) =>
      [...lire(chemin).matchAll(/\b(height|width|minHeight|minWidth):\s*(\d+)/g)]
        .filter((trouvee) => Number(trouvee[2]) > PLUS_PETIT_COTE)
        .map((trouvee) => `${chemin.slice(SOURCES.length + 1)} ${trouvee[0]}`),
    );
    assert.deepEqual(excessives, []);
  });
});
