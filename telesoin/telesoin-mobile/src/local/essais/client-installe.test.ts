import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { enTeteDuClient } from '../client-installe';

describe('Le client qui ouvre la session (ADR-0274)', () => {
  it('l’application installée se nomme : sa session survit à la fermeture', () => {
    assert.deepEqual(enTeteDuClient({ product: 'ReactNative' }), { 'X-Telesoin-Client': 'application-installee' });
  });

  it('un navigateur ne se nomme pas : sa session finit avec lui', () => {
    assert.deepEqual(enTeteDuClient({ product: 'Gecko' }), {});
    assert.deepEqual(enTeteDuClient(undefined), {});
  });
});
