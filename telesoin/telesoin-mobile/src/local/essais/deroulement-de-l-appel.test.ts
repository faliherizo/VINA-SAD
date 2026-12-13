import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  avis,
  EtatDeLAppel,
  etatInitial,
  Evenement,
  explication,
  libelleDeLaPhase,
  Phase,
  pistesAPublier,
  suivant,
} from '../deroulement-de-l-appel';

const TOUT = { camera: true, micro: true };
const RIEN = { camera: false, micro: false };
const jouer = (depart: EtatDeLAppel, ...evenements: Evenement[]) => evenements.reduce(suivant, depart);

describe('Déroulement de l’appel sur l’application installée (US-634)', () => {
  it('DA-01 : l’explication précède la première demande, et seulement elle', () => {
    assert.equal(etatInitial(true, RIEN).phase, 'explication');
    assert.equal(etatInitial(true, { camera: false, micro: true }).phase, 'explication');
    assert.equal(etatInitial(false, { camera: false, micro: true }).phase, 'connexion');
    assert.equal(etatInitial(true, TOUT).phase, 'connexion');
    assert.match(explication(true), /caméra et au micro.*audio seulement/);
    assert.doesNotMatch(explication(false), /caméra/);
  });

  it('DA-02 : caméra refusée, l’appel vidéo continue en audio et le dit', () => {
    const etat = jouer(etatInitial(true, RIEN), { type: 'explication-lue' },
      { type: 'permissions', accords: { camera: false, micro: true } });
    assert.equal(etat.phase, 'connexion');
    assert.deepEqual(pistesAPublier(etat), { micro: true, camera: false });
    assert.deepEqual(avis(etat, true), ['Caméra indisponible ou refusée : l’appel continue en audio.']);
  });

  it('DA-03 : tout accordé, l’appel vidéo publie caméra et micro, sans avis', () => {
    const etat = jouer(etatInitial(true, RIEN), { type: 'explication-lue' }, { type: 'permissions', accords: TOUT });
    assert.deepEqual(pistesAPublier(etat), { micro: true, camera: true });
    assert.deepEqual(avis(etat, true), []);
  });

  it('DA-04 : micro refusé, l’écran dit que l’équipe ne vous entendra pas', () => {
    const etat = jouer(etatInitial(false, RIEN), { type: 'explication-lue' }, { type: 'permissions', accords: RIEN });
    assert.deepEqual(pistesAPublier(etat), { micro: false, camera: false });
    assert.equal(avis(etat, false).length, 1);
    assert.match(avis(etat, false)[0]!, /Micro refusé/);
  });

  it('DA-05 : une caméra en panne en cours de route bascule en audio', () => {
    const etat = jouer(etatInitial(true, TOUT), { type: 'camera-indisponible' });
    assert.equal(etat.audioSeul, true);
    assert.deepEqual(avis(etat, true).length, 1);
  });

  it('DA-06 : connexion, attente, arrivée, départ de l’équipe', () => {
    const depart = etatInitial(false, TOUT);
    assert.equal(jouer(depart, { type: 'connecte', autres: 0 }).phase, 'en-attente');
    assert.equal(jouer(depart, { type: 'connecte', autres: 1 }).phase, 'en-cours');
    assert.equal(jouer(depart, { type: 'connecte', autres: 0 }, { type: 'participant-arrive' }).phase, 'en-cours');
    assert.equal(jouer(depart, { type: 'connecte', autres: 1 }, { type: 'participant-parti', autres: 0 }).phase,
      'en-attente');
  });

  it('DA-07 : le réseau qui tombe passe en reconnexion, puis reprend où il en était', () => {
    const enCours = jouer(etatInitial(false, TOUT), { type: 'connecte', autres: 1 });
    const coupe = suivant(enCours, { type: 'reconnexion' });
    assert.equal(coupe.phase, 'reconnexion');
    assert.equal(suivant(coupe, { type: 'reconnecte', autres: 1 }).phase, 'en-cours');
    assert.equal(suivant(coupe, { type: 'reconnecte', autres: 0 }).phase, 'en-attente');
  });

  it('DA-08 : échec puis fin; une fois fini, rien ne rouvre l’appel', () => {
    const echoue = suivant(etatInitial(false, TOUT), { type: 'echec' });
    assert.equal(echoue.phase, 'echec');
    const fini = suivant(echoue, { type: 'deconnecte' });
    assert.equal(fini.phase, 'fin');
    assert.equal(suivant(fini, { type: 'connecte', autres: 1 }), fini);
  });

  it('DA-09 : chaque phase a un libellé pour le lecteur d’écran', () => {
    const phases: Phase[] = ['explication', 'permissions', 'connexion', 'en-attente', 'en-cours', 'reconnexion',
      'echec', 'fin'];
    for (const phase of phases) {
      assert.ok(libelleDeLaPhase(phase).length > 5, phase);
    }
    assert.equal(libelleDeLaPhase('reconnexion'), 'Réseau perdu : reconnexion…');
  });

  it('DA-10 : un appel audio ne parle jamais de caméra', () => {
    const etat = jouer(etatInitial(false, RIEN), { type: 'explication-lue' },
      { type: 'permissions', accords: { camera: false, micro: true } });
    assert.deepEqual(avis(etat, false), []);
    assert.equal(etat.phase, 'connexion');
    assert.equal(suivant(etatInitial(true, RIEN), { type: 'explication-lue' }).phase, 'permissions');
  });
});
