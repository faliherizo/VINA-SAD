import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { fichesSelon, filtreRetenu, libellesDesFiches, nombreALire } from '../fiches';

const LUE = { identifiant: 'a', lueA: '2026-11-20T10:00:00Z' };
const NOUVELLE = { identifiant: 'b' };
const NOUVELLE_NULLE = { identifiant: 'c', lueA: null };

describe('Filtres des fiches d’information (US-595, M15)', () => {
  it('FI-01 : les fiches à lire sont celles sans date de lecture, champ omis ou nul', () => {
    assert.equal(nombreALire([LUE, NOUVELLE, NOUVELLE_NULLE]), 2);
    assert.equal(nombreALire([]), 0);
  });

  it('FI-02 : la liste s’ouvre sur « À lire » s’il en reste, sinon sur « Toutes »; un choix fait demeure', () => {
    assert.equal(filtreRetenu([LUE, NOUVELLE], null), 'a-lire');
    assert.equal(filtreRetenu([LUE], null), 'toutes');
    assert.equal(filtreRetenu([], null), 'toutes');
    assert.equal(filtreRetenu([LUE, NOUVELLE], 'toutes'), 'toutes');
    assert.equal(filtreRetenu([LUE], 'a-lire'), 'a-lire');
  });

  it('FI-03 : « À lire » garde l’ordre et retire les lues; « Toutes » rend tout', () => {
    assert.deepEqual(fichesSelon([NOUVELLE, LUE, NOUVELLE_NULLE], 'a-lire'), [NOUVELLE, NOUVELLE_NULLE]);
    assert.deepEqual(fichesSelon([NOUVELLE, LUE], 'toutes'), [NOUVELLE, LUE]);
  });

  it('FI-04 : les libellés disent le nombre', () => {
    assert.equal(libellesDesFiches.aLire(2), 'À lire (2)');
    assert.equal(libellesDesFiches.toutes(3), 'Toutes (3)');
  });
});
