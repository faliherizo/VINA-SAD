import assert from 'node:assert/strict';
import { test } from 'node:test';

import { manifesteDeLaVitrine, titreDuProfil } from './vitrine-du-film-par-profil.mjs';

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
      { id: 'DEMO-SEC-01', titre: 'Second facteur', criteres: ['17.6'], debut: 5, duree: 50, description: 'Le code.', video: 'z' },
    ] },
  ],
};

test('situe chaque acte où finit le précédent, et chaque diapositive depuis le début du film', () => {
  const { film } = manifesteDeLaVitrine(CAMPAGNE, FILM, [40.25, 59.8]);
  assert.deepEqual(film.actes.map((acte) => [acte.titre, acte.debut]), [
    ['Super-administration de la plateforme', 0],
    ['Sécurité du compte, VINA Time et IA', 40.3],
  ]);
  assert.deepEqual(film.actes[0].chapitres[1], {
    id: 'DEMO-SUP-02', titre: 'Établissements', criteres: ['1.2'], debut: 29.1, description: 'Deux.' });
  assert.equal(film.actes[1].chapitres[0].debut, 45.3);
});

test('remplace le film de la campagne et sa durée, garde les critères et le bilan', () => {
  const manifeste = manifesteDeLaVitrine(CAMPAGNE, FILM, [40, 60]);
  assert.equal(manifeste.version, 1);
  assert.equal(manifeste.film.duree, 100);
  assert.equal(manifeste.totaux.dureeDuFilm, 100);
  assert.equal(manifeste.totaux.reussis, 98);
  assert.deepEqual(manifeste.criteres, CAMPAGNE.criteres);
  assert.equal(manifeste.film.mp4, 'film/film-complet.mp4');
});

test('refuse des durées qui ne répondent pas aux actes', () => {
  assert.throws(() => manifesteDeLaVitrine(CAMPAGNE, FILM, [40]), /une durée par acte/);
});

test('nomme un profil inconnu par son dossier, lisiblement', () => {
  assert.equal(titreDuProfil('application installee'), 'Application mobile installée');
  assert.equal(titreDuProfil('nouveau-profil'), 'Nouveau profil');
});
