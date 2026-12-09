import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  REFUS_D_IDENTITE, SERVEUR_INDISPONIBLE, TROP_DE_TENTATIVES, messageDuRefusDeConnexion,
} from '../refus-de-connexion';

describe('Refus de connexion', () => {
  it('un refus d’identité garde un seul message, quoi que le serveur en dise', () => {
    assert.equal(messageDuRefusDeConnexion(401, 'Compte inconnu'), REFUS_D_IDENTITE);
    assert.equal(messageDuRefusDeConnexion(400, null), REFUS_D_IDENTITE);
    assert.equal(messageDuRefusDeConnexion(423, undefined), REFUS_D_IDENTITE);
  });

  it('trop d’essais : attendre, dans les mots du serveur s’il en donne', () => {
    assert.equal(messageDuRefusDeConnexion(429, 'Trop de tentatives. Patientez dix minutes.'),
      'Trop de tentatives. Patientez dix minutes.');
    assert.equal(messageDuRefusDeConnexion(429, '  '), TROP_DE_TENTATIVES);
    assert.equal(messageDuRefusDeConnexion(429, null), TROP_DE_TENTATIVES);
  });

  it('un serveur indisponible n’a rien jugé', () => {
    assert.equal(messageDuRefusDeConnexion(502, 'Bad Gateway'), SERVEUR_INDISPONIBLE);
    assert.equal(messageDuRefusDeConnexion(500, null), SERVEUR_INDISPONIBLE);
  });
});
