import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { compterLesMessagesALire, estALire, lireCeQuiAttend } from '../messages-a-lire';

const LOUISE = '11111111-1111-4111-8111-111111111111';
const EQUIPE = 'INTERVENANT';

describe('Messages à lire : jamais les siens (US-610, constat sur l’API OVH)', () => {
  it('ML-01 : un message de l’équipe non lu est à lire; lu, il ne l’est plus', () => {
    assert.equal(estALire({ auteur: 'inf.tremblay', lu: false, roleAuteur: EQUIPE }, LOUISE), true);
    assert.equal(estALire({ auteur: 'inf.tremblay', lu: true, roleAuteur: EQUIPE }, LOUISE), false);
  });

  it('ML-02 : son propre message, que l’équipe n’a pas encore ouvert, n’est pas à lire', () => {
    assert.equal(estALire({ auteur: LOUISE, lu: false, roleAuteur: 'USAGER' }, LOUISE), false);
  });

  it('ML-03 : le compte ne retient que les messages de l’équipe, non lus (US-632 : pas ceux du proche)', () => {
    const messages = [
      { auteur: LOUISE, lu: false, roleAuteur: 'USAGER' },
      { auteur: LOUISE, lu: false, roleAuteur: 'USAGER' },
      { auteur: 'inf.tremblay', lu: true, roleAuteur: EQUIPE },
      { auteur: 'inf.tremblay', lu: false, roleAuteur: EQUIPE },
      { auteur: 'proche.demonstration', lu: false, roleAuteur: 'PROCHE_AIDANT' },
    ];
    assert.equal(compterLesMessagesALire(messages, LOUISE), 1);
    assert.equal(compterLesMessagesALire(messages, 'proche.demonstration'), 1);
    assert.equal(compterLesMessagesALire([], LOUISE), 0);
  });

  it('ML-04 : ouvrir ses messages lit ceux de l’équipe, et eux seuls (US-632)', async () => {
    const marques: string[] = [];
    const messages = [
      { identifiant: 'equipe', auteur: 'inf.tremblay', lu: false, roleAuteur: EQUIPE },
      { identifiant: 'proche', auteur: 'proche.demonstration', lu: false, roleAuteur: 'PROCHE_AIDANT' },
      { identifiant: 'moi', auteur: LOUISE, lu: false, roleAuteur: 'USAGER' },
      { identifiant: 'deja', auteur: 'inf.tremblay', lu: true, roleAuteur: EQUIPE },
    ];
    const lus = await lireCeQuiAttend(messages, LOUISE, async (identifiant) => {
      marques.push(identifiant);
    });
    assert.deepEqual(marques, ['equipe']);
    assert.deepEqual([...lus], ['equipe']);
  });

  it('ML-05 : une lecture refusée ou coupée laisse le message à lire', async () => {
    const messages = [
      { identifiant: 'a', auteur: 'inf.tremblay', lu: false, roleAuteur: EQUIPE },
      { identifiant: 'b', auteur: 'inf.lavoie', lu: false, roleAuteur: EQUIPE },
    ];
    const lus = await lireCeQuiAttend(messages, LOUISE, async (identifiant) => {
      if (identifiant === 'a') throw new Error('réseau');
    });
    assert.deepEqual([...lus], ['b']);
  });
});
