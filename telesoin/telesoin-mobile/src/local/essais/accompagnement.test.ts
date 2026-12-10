import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  estAccompagnant,
  libellesDeLAccompagnement,
  nomAccessibleDuChoix,
  nomDeLaPersonne,
  personnesAProposer,
  precisionDuChoix,
} from '../accompagnement';

// « usager » est l'identifiant du dossier, comme le serveur le rend; le nom vient de « nomUsager » (US-610).
const LOUISE = { usager: 'u-louise', nomUsager: 'Tremblay, Louise', libelleLien: 'Fille', peutSaisir: true,
  suiviOuvert: true };
const ROGER = { usager: 'u-roger', nomUsager: 'Gagnon, Roger', libelleLien: 'Voisin', peutSaisir: false,
  suiviOuvert: false };
const ANNE = { usager: 'u-anne', nomUsager: 'Côté, Anne', libelleLien: 'Résidence', peutSaisir: false,
  suiviOuvert: true };

describe('Proche aidant et personne accompagnée (US-553)', () => {
  it('PA-01 : l’usagère et l’intervenant n’accompagnent personne; les autres, oui', () => {
    assert.equal(estAccompagnant(['ROLE_TS_USAGER']), false);
    assert.equal(estAccompagnant(['ROLE_TS_INTERVENANT', 'ROLE_AUTRE']), false);
    assert.equal(estAccompagnant(['ROLE_TS_PROCHE']), true);
    assert.equal(estAccompagnant([]), true);
    assert.equal(estAccompagnant(undefined), true);
  });

  it('PA-02 : la précision dit le lien et ce que le consentement permet', () => {
    assert.equal(precisionDuChoix(LOUISE), `Fille — ${libellesDeLAccompagnement.saisie}`);
    assert.equal(precisionDuChoix(ROGER), `Voisin — ${libellesDeLAccompagnement.consultation}`);
  });

  it('PA-03 : chaque bouton porte le nom de la personne; la personne affichée est dite telle', () => {
    assert.equal(nomAccessibleDuChoix(LOUISE, null), 'Continuer avec Tremblay, Louise');
    assert.equal(nomAccessibleDuChoix(LOUISE, 'u-roger'), 'Continuer avec Tremblay, Louise');
    assert.equal(nomAccessibleDuChoix(LOUISE, 'u-louise'),
      'Continuer avec Tremblay, Louise, affichée en ce moment');
  });

  it('PA-04 : la personne affichée en tête, puis les suivis ouverts, puis les suivis terminés', () => {
    assert.deepEqual(personnesAProposer([ROGER, ANNE, LOUISE], null).map((p) => p.usager),
      ['u-anne', 'u-louise', 'u-roger']);
    assert.deepEqual(personnesAProposer([ROGER, ANNE, LOUISE], 'u-roger').map((p) => p.usager),
      ['u-roger', 'u-anne', 'u-louise']);
    assert.deepEqual(personnesAProposer([], 'x'), []);
  });

  it('PA-05 : la personne se choisit par son nom, jamais par l’identifiant de son dossier (US-610)', () => {
    // Sur la démonstration, l'écran proposait « 11111111-1111-4111-8111-111111111111 ».
    const sansNom = { usager: '11111111-1111-4111-8111-111111111111', libelleLien: 'Proche aidant', peutSaisir: true,
      suiviOuvert: true };
    assert.equal(nomDeLaPersonne(LOUISE), 'Tremblay, Louise');
    for (const personne of [sansNom, { ...sansNom, nomUsager: null }, { ...sansNom, nomUsager: '  ' }]) {
      assert.equal(nomDeLaPersonne(personne), libellesDeLAccompagnement.sansNom);
      assert.equal(nomAccessibleDuChoix(personne, null), `Continuer avec ${libellesDeLAccompagnement.sansNom}`);
      assert.ok(!nomAccessibleDuChoix(personne, null).includes(personne.usager));
    }
  });
});
