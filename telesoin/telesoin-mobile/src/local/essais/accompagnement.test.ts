import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  estAccompagnant,
  libellesDeLAccompagnement,
  nomAccessibleDuChoix,
  personnesAProposer,
  precisionDuChoix,
} from '../accompagnement';

const LOUISE = { usager: 'Tremblay, Louise', libelleLien: 'Fille', peutSaisir: true, suiviOuvert: true };
const ROGER = { usager: 'Gagnon, Roger', libelleLien: 'Voisin', peutSaisir: false, suiviOuvert: false };
const ANNE = { usager: 'Côté, Anne', libelleLien: 'Résidence', peutSaisir: false, suiviOuvert: true };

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
    assert.equal(nomAccessibleDuChoix(LOUISE, 'Gagnon, Roger'), 'Continuer avec Tremblay, Louise');
    assert.equal(nomAccessibleDuChoix(LOUISE, 'Tremblay, Louise'),
      'Continuer avec Tremblay, Louise, affichée en ce moment');
  });

  it('PA-04 : la personne affichée en tête, puis les suivis ouverts, puis les suivis terminés', () => {
    assert.deepEqual(personnesAProposer([ROGER, ANNE, LOUISE], null).map((p) => p.usager),
      ['Côté, Anne', 'Tremblay, Louise', 'Gagnon, Roger']);
    assert.deepEqual(personnesAProposer([ROGER, ANNE, LOUISE], 'Gagnon, Roger').map((p) => p.usager),
      ['Gagnon, Roger', 'Côté, Anne', 'Tremblay, Louise']);
    assert.deepEqual(personnesAProposer([], 'x'), []);
  });
});
