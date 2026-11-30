import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { MESSAGERIE_AVEC_L_USAGER, messagerieAMontrer } from '../messagerie-offerte';

const AVEC = new Set(['communication', MESSAGERIE_AVEC_L_USAGER]);
const RETIREE = new Set(['communication']);

describe('Messagerie de l’usager retirable par l’établissement (US-567)', () => {
  it('MO-01 : offerte, l’usager, le proche et le milieu de vie la voient', () => {
    assert.equal(messagerieAMontrer(AVEC, ['ROLE_TS_USAGER']), true);
    assert.equal(messagerieAMontrer(AVEC, ['ROLE_TS_PROCHE']), true);
    assert.equal(messagerieAMontrer(AVEC, ['ROLE_TS_MILIEU_VIE']), true);
  });

  it('MO-02 : retirée, l’usager et le proche ne la voient plus; le milieu de vie, si', () => {
    assert.equal(messagerieAMontrer(RETIREE, ['ROLE_TS_USAGER']), false);
    assert.equal(messagerieAMontrer(RETIREE, ['ROLE_TS_PROCHE']), false);
    assert.equal(messagerieAMontrer(RETIREE, ['ROLE_TS_MILIEU_VIE']), true);
    assert.equal(messagerieAMontrer(RETIREE, undefined), true);
  });

  it('MO-03 : sans le module, personne; offre inconnue, on attend; offre illisible, rien ne se retire', () => {
    assert.equal(messagerieAMontrer(new Set(['education']), ['ROLE_TS_MILIEU_VIE']), false);
    assert.equal(messagerieAMontrer(undefined, ['ROLE_TS_USAGER']), null);
    assert.equal(messagerieAMontrer(null, ['ROLE_TS_USAGER']), true);
  });
});
