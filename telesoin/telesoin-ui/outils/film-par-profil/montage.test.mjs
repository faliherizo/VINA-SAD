import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { readFileSync, readdirSync } from 'node:fs';
import { join } from 'node:path';
import { test } from 'node:test';

import {
  effacerLeRepere, ordonnerLesActes, planifierLaDiapositive, refuserUnChangementDeVitesse, retenirLesPrises, situerLesDiapositives,
  trouverLesCartons,
} from './montage.mjs';

const DONNEES = join(import.meta.dirname, '../../e2e/demonstration/donnees');
const SCENARIOS = readdirSync(DONNEES).filter((nom) => nom.startsWith('profil-')).map((fichier) => JSON.parse(readFileSync(join(DONNEES, fichier), 'utf8')));

/** Une prise faite d'images unies : « c » carton, « . » écran. */
const images = (...suites) => Uint8Array.from(suites.flatMap(([genre, nombre]) =>
  Array.from({ length: nombre }, () => (genre === 'c' ? [250, 5, 250] : [240, 240, 240])).flat()));

test('chaque carton est trouvé à sa première image, un éclat de couleur est ignoré', () => {
  assert.deepEqual(trouverLesCartons(images(['.', 50], ['c', 100], ['.', 25], ['c', 10], ['.', 15], ['c', 100])), [2, 8]);
});

test('une prise dont l’image avance plus vite que l’horloge est refusée', () => {
  const journal = [{ id: 'A', cartonA: 1000 }, { id: 'B', cartonA: 31_000 }];
  assert.equal(situerLesDiapositives(journal, [2, 32.1])[1].debut, 32.1);
  assert.throws(() => situerLesDiapositives(journal, [2, 20]), /B : 18\.0 s dans l'image pour 30\.0 s/);
});

test('un carton manquant est refusé, une diapositive jamais montrée n’en attend pas', () => {
  const journal = [{ id: 'A', cartonA: 1000 }, { id: 'B', cartonA: null }];
  assert.equal(situerLesDiapositives(journal, [3]).length, 1);
  assert.throws(() => situerLesDiapositives(journal, []), /0 cartons dans l'image, 1 au journal/);
});

test('la dernière prise réussie l’emporte, un échec plus récent ne l’efface pas', () => {
  const prise = (video, statut) => ({ video, diapositives: [{ id: 'A', statut }] });
  const retenues = retenirLesPrises([prise('1', 'reussie'), prise('2', 'reussie'), prise('3', 'echouee')]);
  assert.equal(retenues.get('A').video, '2');
});

test('la voix prolonge l’image de deux secondes au plus', () => {
  const une = { id: 'A', dureeMs: 10_000, phrases: [{ debutMs: 8000 }] };
  assert.equal(planifierLaDiapositive(une, [1]).prolongation, 0);
  assert.ok(Math.abs(planifierLaDiapositive(une, [3]).total - 11.6) < 1e-9);
  assert.throws(() => planifierLaDiapositive(une, [6]), /dépasse l'image/);
});

test('aucun filtre de vitesse n’entre au montage', () => {
  assert.throws(() => refuserUnChangementDeVitesse(['-vf', 'setpts=0.5*PTS']), /jamais la vitesse/);
  assert.deepEqual(refuserUnChangementDeVitesse(['-vf', 'fps=25']), ['-vf', 'fps=25']);
});

test('les actes reprennent chaque diapositive une fois, dans l’ordre du film', () => {
  const actes = ordonnerLesActes(SCENARIOS);
  assert.deepEqual(actes.map((acte) => acte.numero), [1, 2, 3, 4, 5, 6, 7, 8, 9, 10, 11, 12, 13, 14, 15]);
  const montrees = actes.flatMap((acte) => acte.diapositives.map((une) => une.id));
  assert.equal(new Set(montrees).size, montrees.length);
  assert.equal(montrees.length, SCENARIOS.reduce((somme, un) => somme + un.diapositives.length, 0));
});

test('les 70 critères fonctionnels sont montrés, et chaque phrase a sa clé', () => {
  const criteres = new Set(SCENARIOS.flatMap((un) => un.diapositives.flatMap((une) => une.criteres)));
  // Les actes 12 et 13 y ajoutent des exigences des sections 13, 18 et 19, hors de la grille fonctionnelle.
  assert.equal([...criteres].filter((un) => Number(un.split('.')[0]) <= 12).length, 70);
  for (const une of SCENARIOS.flatMap((un) => un.diapositives)) {
    assert.equal(new Set(une.gestes.map((geste) => geste.cle)).size, une.gestes.length, une.id);
  }
});

const SANS_FFMPEG = spawnSync('ffmpeg', ['-version']).error ? 'ffmpeg absent de ce poste' : false;

/** Couleur du pixel (8, 8) d'une image au coin peint, une fois le repère effacé. */
function coinApresMontage(couleurDuCoin) {
  const { stdout } = spawnSync('ffmpeg', ['-v', 'error', '-f', 'lavfi', '-i',
    `color=0x0b2f4a:s=200x120:d=0.1,format=rgb24,drawbox=0:0:32:32:${couleurDuCoin}:fill`,
    '-filter_complex', `${effacerLeRepere('0:v', 'net')};[net]crop=1:1:8:8,format=rgb24[pixel]`,
    '-map', '[pixel]', '-frames:v', '1', '-f', 'rawvideo', '-']);
  return [...stdout];
}

const presqueEgal = (obtenu, attendu) => obtenu.length === 3 && obtenu.every((canal, rang) => Math.abs(canal - attendu[rang]) <= 8);

test('le repère magenta prend la couleur du carton, l’écran du produit reste intact', { skip: SANS_FFMPEG }, () => {
  const carton = coinApresMontage('0xff00ff');
  assert.ok(presqueEgal(carton, [0x0b, 0x2f, 0x4a]), `carton : ${carton}`);
  const ecran = coinApresMontage('0xffffff');
  assert.ok(presqueEgal(ecran, [255, 255, 255]), `écran : ${ecran}`);
});
