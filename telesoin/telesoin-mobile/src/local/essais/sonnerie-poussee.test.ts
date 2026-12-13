import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  InscriptionDeSonnerie,
  inscrireLAppareil,
  lireLeSignal,
  PasserelleDeSonnerie,
  retirerLAppareil,
  suiteDuSignal,
} from '../sonnerie-poussee';

const APPEL = '6f1d2c3b-4a5e-4f60-8a7b-9c0d1e2f3a4b';
const poussee = (champs: Record<string, unknown> = {}) =>
  ({ type: 'appel', appel: APPEL, geste: 'SONNER', video: 'oui', expireA: '2026-12-13T15:02:00Z', ...champs });

const passerelle = (voie: PasserelleDeSonnerie['voie'], jeton: () => Promise<string | null>): PasserelleDeSonnerie =>
  ({ voie, jeton, ecouter: () => () => undefined });

describe('Sonnerie d’appel par notification poussée (US-634)', () => {
  it('SP-01 : une poussée d’appel se lit en signal, sans rien de clinique', () => {
    assert.deepEqual(lireLeSignal(poussee()),
      { appel: APPEL, geste: 'SONNER', avecVideo: true, expireA: new Date('2026-12-13T15:02:00Z') });
    assert.deepEqual(lireLeSignal(poussee({ geste: 'TAIRE', video: 'non' }))?.avecVideo, false);
  });

  it('SP-02 : toute autre poussée, ou une poussée mal formée, ne fait jamais sonner', () => {
    for (const donnees of [null, undefined, 'appel', 42, {}, poussee({ type: 'tournee' }), poussee({ appel: 'a1' }),
      poussee({ appel: 7 }), poussee({ geste: 'DECROCHER' }), poussee({ video: 'peut-etre' }),
      poussee({ expireA: 'demain' }), poussee({ expireA: undefined })]) {
      assert.equal(lireLeSignal(donnees), null, JSON.stringify(donnees));
    }
  });

  it('SP-03 : sonner relit les appels ouverts; taire, échu ou déjà écarté se décident sur l’appareil', () => {
    const avant = new Date('2026-12-13T15:01:00Z');
    const signal = lireLeSignal(poussee())!;
    assert.equal(suiteDuSignal(signal, avant, new Set()), 'relever');
    assert.equal(suiteDuSignal(signal, new Date('2026-12-13T15:02:00Z'), new Set()), 'ignorer');
    assert.equal(suiteDuSignal(signal, avant, new Set([APPEL])), 'ignorer');
    assert.equal(suiteDuSignal({ ...signal, geste: 'TAIRE' }, new Date('2030-01-01'), new Set([APPEL])), 'taire');
  });

  it('SP-04 : l’appareil s’inscrit avec sa voie et son jeton pour la personne suivie', async () => {
    const recues: InscriptionDeSonnerie[] = [];
    const faite = await inscrireLAppareil(passerelle('FCM', async () => 'jeton-fcm'), 'usager-1',
      async (inscription) => { recues.push(inscription); });
    assert.deepEqual(faite, { usager: 'usager-1', jeton: 'jeton-fcm', voie: 'FCM' });
    assert.deepEqual(recues, [faite]);
  });

  it('SP-05 : sans voie, sans jeton, ou si l’inscription échoue, rien n’est inscrit et rien ne casse', async () => {
    let appels = 0;
    const inscrire = async () => { appels += 1; };
    assert.equal(await inscrireLAppareil(passerelle(null, async () => 'x'), 'u', inscrire), null);
    assert.equal(await inscrireLAppareil(passerelle('APNS_VOIP', async () => null), 'u', inscrire), null);
    assert.equal(await inscrireLAppareil(passerelle('APNS_VOIP', async () => { throw new Error('PushKit'); }), 'u',
      inscrire), null);
    assert.equal(appels, 0);
    assert.equal(await inscrireLAppareil(passerelle('FCM', async () => 'j'), 'u',
      async () => { throw new Error('hors réseau'); }), null);
  });

  it('SP-06 : la déconnexion retire le jeton inscrit; un échec ne l’empêche pas', async () => {
    const retires: string[] = [];
    await retirerLAppareil({ usager: 'u', jeton: 'j1', voie: 'FCM' }, async (jeton) => { retires.push(jeton); });
    await retirerLAppareil(null, async (jeton) => { retires.push(jeton); });
    await retirerLAppareil({ usager: 'u', jeton: 'j2', voie: 'FCM' }, async () => { throw new Error('hors réseau'); });
    assert.deepEqual(retires, ['j1']);
  });
});
