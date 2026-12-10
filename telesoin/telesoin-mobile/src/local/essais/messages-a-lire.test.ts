import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { compterLesMessagesALire, estALire } from '../messages-a-lire';

const LOUISE = '11111111-1111-4111-8111-111111111111';

describe('Messages à lire : jamais les siens (US-610, constat sur l’API OVH)', () => {
  it('ML-01 : un message de l’équipe non lu est à lire; lu, il ne l’est plus', () => {
    assert.equal(estALire({ auteur: 'inf.tremblay', lu: false }, LOUISE), true);
    assert.equal(estALire({ auteur: 'inf.tremblay', lu: true }, LOUISE), false);
  });

  it('ML-02 : son propre message, que l’équipe n’a pas encore ouvert, n’est pas à lire', () => {
    assert.equal(estALire({ auteur: LOUISE, lu: false }, LOUISE), false);
  });

  it('ML-03 : le compte ne retient que les messages des autres, non lus', () => {
    const messages = [
      { auteur: LOUISE, lu: false },
      { auteur: LOUISE, lu: false },
      { auteur: 'inf.tremblay', lu: true },
      { auteur: 'inf.tremblay', lu: false },
      { auteur: 'proche.demonstration', lu: false },
    ];
    assert.equal(compterLesMessagesALire(messages, LOUISE), 2);
    assert.equal(compterLesMessagesALire(messages, 'proche.demonstration'), 3);
    assert.equal(compterLesMessagesALire([], LOUISE), 0);
  });
});
