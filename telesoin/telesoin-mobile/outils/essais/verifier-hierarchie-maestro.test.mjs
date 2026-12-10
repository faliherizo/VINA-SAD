/*
 * Essais du vérificateur de hiérarchie Maestro (ADR-0132, ADR-0146) : cibles de 44 points et écart de 8 points entre
 * touchables voisins. Hiérarchies au format Android de `maestro hierarchy`, densité 1 (bornes déjà en points).
 */
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { dirname, join } from 'node:path';
import { test } from 'node:test';
import { fileURLToPath } from 'node:url';

const VERIFICATEUR = join(dirname(fileURLToPath(import.meta.url)), '..', 'verifier-hierarchie-maestro.mjs');

function bouton(bornes, nom) {
  return { attributes: { bounds: bornes, clickable: 'true', accessibilityText: nom }, children: [] };
}

function verifier(enfants) {
  const dossier = mkdtempSync(join(tmpdir(), 'hierarchie-'));
  const fichier = join(dossier, 'hierarchie.json');
  writeFileSync(fichier, JSON.stringify({ attributes: { bounds: '[0,0][400,800]' }, children: enfants }));
  return spawnSync(process.execPath, [VERIFICATEUR, fichier, '1'], { encoding: 'utf8' });
}

test('deux boutons espacés de 12 points passent', () => {
  const resultat = verifier([bouton('[16,100][384,156]', 'Annuler'), bouton('[16,168][384,224]', 'Confirmer')]);
  assert.equal(resultat.status, 0, resultat.stdout);
});

test('deux boutons à 4 points l’un de l’autre sont signalés collés', () => {
  const resultat = verifier([bouton('[16,100][384,156]', 'Annuler'), bouton('[16,160][384,216]', 'Confirmer')]);
  assert.equal(resultat.status, 1);
  assert.match(resultat.stdout, /touchables collés \(4\.0 pt < 8\) : « Annuler » et « Confirmer »/);
});

test('deux boutons côte à côte qui se touchent sont signalés', () => {
  const resultat = verifier([bouton('[16,100][196,156]', 'Non'), bouton('[200,100][384,156]', 'Oui')]);
  assert.equal(resultat.status, 1);
  assert.match(resultat.stdout, /« Non » et « Oui »/);
});

test('les segments jointifs d’une barre d’onglets sont un seul contrôle', () => {
  const barre = {
    attributes: { bounds: '[0,700][400,800]' },
    children: [bouton('[0,700][200,800]', 'Ma tournée'), bouton('[200,700][400,800]', 'Mon compte')],
  };
  const resultat = verifier([barre]);
  assert.equal(resultat.status, 0, resultat.stdout);
});

test('des cibles jointives de tailles différentes ne sont pas une barre d’onglets', () => {
  const groupe = {
    attributes: { bounds: '[0,700][400,800]' },
    children: [bouton('[0,700][120,800]', 'Petit'), bouton('[120,700][400,800]', 'Grand')],
  };
  assert.equal(verifier([groupe]).status, 1);
});

test('l’écart entre une carte défilée et la barre fixe dépend du défilement : il n’est pas mesuré (US-610)', () => {
  const liste = {
    attributes: { bounds: '[0,0][400,700]', scrollable: 'true' },
    children: [bouton('[16,600][384,695]', 'Visite. Ouvrir la fiche')],
  };
  const barre = { attributes: { bounds: '[0,700][400,800]' }, children: [bouton('[0,700][400,800]', 'Ma tournée')] };
  assert.equal(verifier([liste, barre]).status, 0);
});

test('deux cartes collées dans la même liste défilante restent signalées', () => {
  const liste = {
    attributes: { bounds: '[0,0][400,700]', scrollable: 'true' },
    children: [bouton('[16,100][384,160]', 'Première'), bouton('[16,164][384,224]', 'Seconde')],
  };
  const resultat = verifier([liste]);
  assert.equal(resultat.status, 1);
  assert.match(resultat.stdout, /« Première » et « Seconde »/);
});

test('un touchable posé sur un autre est signalé, quel que soit le défilement', () => {
  const liste = {
    attributes: { bounds: '[0,0][400,700]', scrollable: 'true' },
    children: [bouton('[16,600][384,690]', 'Carte')],
  };
  const resultat = verifier([liste, bouton('[100,650][300,750]', 'Flottant')]);
  assert.equal(resultat.status, 1);
  assert.match(resultat.stdout, /touchables superposés : « Carte » et « Flottant »/);
});

test('une cible de moins de 44 points reste signalée', () => {
  const resultat = verifier([bouton('[16,100][384,130]', 'Trop bas')]);
  assert.equal(resultat.status, 1);
  assert.match(resultat.stdout, /cible de 30\.0 pt/);
});
