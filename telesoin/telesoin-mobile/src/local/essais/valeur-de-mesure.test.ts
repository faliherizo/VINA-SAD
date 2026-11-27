import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { libellesDeLaMesure, lireLaMesure } from '../valeur-de-mesure';

describe('Valeur inscrite dans « Mes mesures » (US-552)', () => {
  it('ME-01 : un entier ou un décimal, virgule ou point, espaces autour', () => {
    assert.deepEqual(lireLaMesure('72'), { valeur: 72 });
    assert.deepEqual(lireLaMesure(' 36,8 '), { valeur: 36.8 });
    assert.deepEqual(lireLaMesure('36.8'), { valeur: 36.8 });
  });

  it('ME-02 : un champ vide dit qu’il faut une valeur', () => {
    assert.deepEqual(lireLaMesure(''), { erreur: libellesDeLaMesure.vide });
    assert.deepEqual(lireLaMesure('   '), { erreur: libellesDeLaMesure.vide });
  });

  it('ME-03 : des lettres, une notation savante ou un signe disent quoi inscrire', () => {
    for (const saisie of ['abc', '1e3', '0x10', '-5', '12,', '7 2', '36,8,1']) {
      assert.deepEqual(lireLaMesure(saisie), { erreur: libellesDeLaMesure.pasUnNombre }, saisie);
    }
  });

  it('ME-04 : zéro n’est pas une mesure', () => {
    assert.deepEqual(lireLaMesure('0'), { erreur: libellesDeLaMesure.negative });
    assert.deepEqual(lireLaMesure('0,0'), { erreur: libellesDeLaMesure.negative });
  });
});
