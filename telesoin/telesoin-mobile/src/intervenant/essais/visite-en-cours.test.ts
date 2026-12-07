import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { DossierDeTournee } from '../contrats';
import {
  RangementDesVisites,
  cocher,
  debutDeLaConfirmation,
  interventionsDe,
  lireLaVisite,
  noterSurPlace,
  phraseDesInterventions,
} from '../visite-en-cours';

const EXPIRE_A = '2026-11-21T12:00:00Z';

function coffre(): RangementDesVisites & { echeances: (string | null)[] } {
  let garde: unknown = null;
  const c = {
    echeances: [] as (string | null)[],
    lire: async <T,>() => garde as T | null,
    ecrire: async (_entree: 'visitesEnCours', donnees: unknown, expireA: string | null) => {
      c.echeances.push(expireA);
      garde = donnees;
    },
  };
  return c;
}

const DOSSIER: DossierDeTournee = {
  usager: 'u-1',
  nom: 'Tremblay, Louise',
  adresse: null,
  consignes: [],
  plans: ['PTI'],
  plansALire: [
    {
      type: 'PTI', titre: 'PTI', version: 3, enVigueurDepuis: '2026-11-01',
      elements: [
        { probleme: 'Plaie', objectif: 'Cicatrisation', moyens: 'Pansement à l’argent', echeance: null, resultatAttendu: null },
        { probleme: 'Douleur', objectif: 'Douleur ≤ 3', moyens: '', echeance: null, resultatAttendu: null },
        { probleme: 'Vide', objectif: ' ', moyens: '  ', echeance: null, resultatAttendu: null },
      ],
    },
  ],
};

describe('US-593 — la visite en cours (M04)', () => {
  it('CE-01 : les interventions viennent des moyens du plan, à défaut de son objectif', () => {
    assert.deepEqual(interventionsDe(DOSSIER), [
      { cle: 'PTI:3:0', libelle: 'Pansement à l’argent' },
      { cle: 'PTI:3:1', libelle: 'Douleur ≤ 3' },
    ]);
    assert.deepEqual(interventionsDe(null), []);
    assert.deepEqual(interventionsDe({ ...DOSSIER, plansALire: undefined }), []);
  });

  it('CE-02 : « sur place » se note une fois, chiffré au coffre jusqu’à l’échéance du paquet', async () => {
    const c = coffre();
    assert.deepEqual(await lireLaVisite(c, 'o-1'), { surPlaceA: null, faites: [] });
    const premiere = await noterSurPlace(c, 'o-1', new Date('2026-11-20T13:58:00Z'), EXPIRE_A);
    assert.equal(premiere.surPlaceA, '2026-11-20T13:58:00.000Z');
    await noterSurPlace(c, 'o-1', new Date('2026-11-20T14:30:00Z'), EXPIRE_A);
    assert.equal((await lireLaVisite(c, 'o-1')).surPlaceA, '2026-11-20T13:58:00.000Z', 'la seconde pression ne déplace rien');
    assert.deepEqual(c.echeances, [EXPIRE_A, EXPIRE_A]);
    assert.deepEqual(await lireLaVisite(c, 'o-2'), { surPlaceA: null, faites: [] }, 'chaque visite pour soi');
  });

  it('CE-03 : cocher et décocher, sans doublon, puis la phrase dans l’ordre du plan', async () => {
    const c = coffre();
    await cocher(c, 'o-1', 'PTI:3:1', true, EXPIRE_A);
    await cocher(c, 'o-1', 'PTI:3:0', true, EXPIRE_A);
    await cocher(c, 'o-1', 'PTI:3:0', true, EXPIRE_A);
    assert.deepEqual((await lireLaVisite(c, 'o-1')).faites, ['PTI:3:1', 'PTI:3:0']);
    const interventions = interventionsDe(DOSSIER);
    assert.equal(phraseDesInterventions(interventions, ['PTI:3:1', 'PTI:3:0']),
      'Interventions faites : Pansement à l’argent; Douleur ≤ 3.');
    await cocher(c, 'o-1', 'PTI:3:1', false, EXPIRE_A);
    assert.deepEqual((await lireLaVisite(c, 'o-1')).faites, ['PTI:3:0']);
    assert.equal(phraseDesInterventions(interventions, []), null);
  });

  it('CE-04 : le début de la confirmation est l’arrivée, à l’heure de l’établissement', () => {
    assert.equal(debutDeLaConfirmation('2026-11-20T13:58:00Z', 'America/Toronto'), '2026-11-20T08:58');
    assert.equal(debutDeLaConfirmation('2026-11-20T13:58:00Z', 'America/Vancouver'), '2026-11-20T05:58');
  });
});
