import assert from 'node:assert/strict';
import { test } from 'node:test';

import { manifesteDeLaVitrine, statutsDesExigences, titreDuProfil } from './vitrine-du-film-par-profil.mjs';

const CAMPAGNE = {
  version: 1, base: '',
  totaux: { criteres: 70, cas: 99, applicables: 99, reussis: 98, echoues: 0, nonFilmes: 1, nonApplicables: 0, dureeDuFilm: 5363.8 },
  film: { mp4: 'film/film-complet.mp4', poster: 'film/film-complet.jpg', duree: 5363.8 },
  criteres: [{ id: '1.1' }],
};

const FILM = {
  duree: 100.04,
  actes: [
    { profil: 'super-administration', chapitres: [
      { id: 'DEMO-SUP-01', titre: 'Français', criteres: ['1.1'], debut: 0, duree: 29, description: 'Il se connecte.', video: 'x' },
      { id: 'DEMO-SUP-02', titre: 'Établissements', criteres: ['1.2'], debut: 29.12, duree: 10, description: 'Deux.', video: 'y' },
    ] },
    { profil: 'sécurité et IA', chapitres: [
      { id: 'DEMO-SEC-01', titre: 'Second facteur', criteres: ['17.6'], debut: 40.27, duree: 50, description: 'Le code.', video: 'z' },
      { id: 'DEMO-SEC-02', titre: 'Code de secours', criteres: ['17.6'], debut: 90.27, duree: 9, description: 'Une fois.', video: 'w' },
    ] },
    { profil: 'parc', chapitres: [] },
  ],
};

test('ouvre chaque acte à sa première diapositive, et garde les débuts comptés depuis le début du film', () => {
  const { film } = manifesteDeLaVitrine(CAMPAGNE, FILM);
  assert.deepEqual(film.actes.map((acte) => [acte.titre, acte.debut]), [
    ['Super-administration de la plateforme', 0],
    ['Sécurité du compte, VINA Time et IA', 40.3],
  ]);
  assert.deepEqual(film.actes[0].chapitres[1], {
    id: 'DEMO-SUP-02', titre: 'Établissements', criteres: ['1.2'], debut: 29.1, description: 'Deux.' });
  assert.equal(film.actes[1].chapitres[1].debut, 90.3);
});

test('remplace le film de la campagne et sa durée, garde les critères et le bilan', () => {
  const manifeste = manifesteDeLaVitrine(CAMPAGNE, FILM);
  assert.equal(manifeste.version, 1);
  assert.equal(manifeste.film.duree, 100);
  assert.equal(manifeste.totaux.dureeDuFilm, 100);
  assert.equal(manifeste.totaux.reussis, 98);
  assert.deepEqual(manifeste.criteres, CAMPAGNE.criteres);
  assert.equal(manifeste.film.mp4, 'film/film-complet.mp4');
});

test('nomme un profil inconnu par son dossier, lisiblement', () => {
  assert.equal(titreDuProfil('application installee'), 'Application mobile installée');
  assert.equal(titreDuProfil('nouveau-profil'), 'Nouveau profil');
});

test('porte le statut des données des exigences du jour, pas celui figé au tournage', () => {
  const campagne = { ...CAMPAGNE, criteres: [{ id: '1.2', statut: 'partielle' }, { id: '9.9', statut: 'partielle' }] };
  const statuts = statutsDesExigences([
    { section: 1, exigences: [{ id: '1.2', statut: 'implementee', cas: [{ id: 'OVH-1.2-1', statut: 'x' }] }] },
    [{ id: '7.6', statut: 'implementee' }],
  ]);
  assert.deepEqual([...statuts], [['1.2', 'implementee'], ['7.6', 'implementee']]);
  const { criteres } = manifesteDeLaVitrine(campagne, FILM, statuts);
  assert.deepEqual(criteres.map((critere) => critere.statut), ['implementee', 'partielle']);
});
