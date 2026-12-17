import assert from 'node:assert/strict';
import { readdirSync, readFileSync } from 'node:fs';
import { join, resolve } from 'node:path';
import { describe, it } from 'node:test';

/**
 * Clavier ouvert, un bouton répond au premier appui.
 *
 * <p>Par défaut, un `ScrollView` consomme ce premier appui pour fermer le clavier : « Me connecter » semblait alors ne
 * rien faire. Les essais compilés vivent trois niveaux sous la racine du projet.
 */
const ECRANS = join(resolve(__dirname, '../../..'), 'src', 'ecrans');

describe('Clavier ouvert, le premier appui atteint le bouton', () => {
  it('chaque zone défilante d’un écran laisse passer l’appui', () => {
    const zones = readdirSync(ECRANS)
      .filter((nom) => nom.endsWith('.tsx'))
      .flatMap((nom) => [...readFileSync(join(ECRANS, nom), 'utf8').matchAll(/<ScrollView\b[^]*?>\n/g)]
        .map((trouvee) => ({ nom, balise: trouvee[0] })));
    assert.ok(zones.length > 0, 'aucune zone défilante trouvée : la règle ne vérifie plus rien');
    const sourdes = zones.filter(({ balise }) => !balise.includes('keyboardShouldPersistTaps="handled"'));
    assert.deepEqual(sourdes.map(({ nom }) => nom), []);
  });
});
