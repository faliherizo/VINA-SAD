import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { racinePublique, verifierApresDeploiement } from './verification.mjs';
import { reponse } from './essais/doublures.mjs';

const ATTENDU = { adresse: 'https://dev.telesoin.exemple/', version: '1.2.3', environnement: 'developpement' };

function serveur({ connexion = reponse(200, '<html><ts-racine></ts-racine>'), configuration, session = reponse(401) } = {}) {
  const config = configuration ?? reponse(200, JSON.stringify({ version: '1.2.3', environnement: 'developpement' }));
  const appels = [];
  const obtenir = async (adresse, options) => {
    appels.push({ adresse, options });
    if (adresse.endsWith('/connexion')) return typeof connexion === 'function' ? connexion() : connexion;
    if (adresse.endsWith('/assets/configuration.json')) return config;
    return session;
  };
  return { obtenir, appels };
}

const sansPause = { attendre: async () => {}, essais: 3, pauseMs: 1 };

describe('verifierApresDeploiement', () => {
  it('réussit quand la page, la version, l\'environnement et le relais vers l\'API répondent', async () => {
    const { obtenir, appels } = serveur();
    assert.deepEqual(await verifierApresDeploiement(ATTENDU, { obtenir, ...sansPause }), []);
    assert.deepEqual(appels.map((a) => a.adresse), [
      'https://dev.telesoin.exemple/connexion', 'https://dev.telesoin.exemple/assets/configuration.json', 'https://dev.telesoin.exemple/api/session',
    ]);
    assert.equal(appels[0].options.redirect, 'manual');
  });

  it('dénonce l\'ancienne interface encore servie (version), et le mauvais environnement', async () => {
    const { obtenir } = serveur({ configuration: reponse(200, JSON.stringify({ version: '1.2.2', environnement: 'production' })) });
    assert.deepEqual(await verifierApresDeploiement(ATTENDU, { obtenir, ...sansPause }), [
      'version servie « 1.2.2 », attendue « 1.2.3 »', 'environnement servi « production », attendu « developpement »',
    ]);
  });

  it('dénonce une configuration illisible, une page sans application, une API en erreur', async () => {
    const { obtenir } = serveur({ connexion: reponse(200, 'nginx'), configuration: reponse(404, '<html>'), session: reponse(502) });
    const echecs = await verifierApresDeploiement(ATTENDU, { obtenir, ...sansPause });
    assert.deepEqual(echecs, [
      '/connexion : statut 200, application absente', 'version servie « aucune », attendue « 1.2.3 »',
      'environnement servi « aucun », attendu « developpement »', '/api/session : statut 502, API injoignable',
    ]);
  });

  it('dénonce un réseau injoignable (statut 0, message de l\'erreur)', async () => {
    const obtenir = async () => { throw new Error('ECONNREFUSED'); };
    const echecs = await verifierApresDeploiement(ATTENDU, { obtenir, ...sansPause });
    assert.equal(echecs[0], '/connexion : statut 0 (ECONNREFUSED), application absente');
    assert.equal(echecs.at(-1), '/api/session : statut 0, API injoignable');
  });

  it('réessaie, en journalisant, jusqu\'à la réussite — sans attendre après le dernier essai', async () => {
    let n = 0;
    const { obtenir } = serveur({ connexion: () => (++n < 3 ? reponse(503) : reponse(200, '<ts-racine>')) });
    const journal = [];
    const pauses = [];
    const echecs = await verifierApresDeploiement(ATTENDU, { obtenir, attendre: async (ms) => pauses.push(ms), essais: 3, pauseMs: 7, journal: (l) => journal.push(l) });
    assert.deepEqual(echecs, []);
    assert.equal(journal.length, 2);
    assert.match(journal[0], /^essai 1\/3 : \/connexion : statut 503/);
    assert.deepEqual(pauses, [7, 7]);
  });

  it('rend les échecs du dernier essai quand tout échoue', async () => {
    const { obtenir } = serveur({ connexion: reponse(500) });
    const pauses = [];
    const echecs = await verifierApresDeploiement(ATTENDU, { obtenir, attendre: async (ms) => pauses.push(ms), essais: 2, pauseMs: 1 });
    assert.equal(echecs.length, 1);
    assert.equal(pauses.length, 1);
  });

  it('emploie fetch et une vraie pause par défaut (injoignable : échec rapide)', async () => {
    const echecs = await verifierApresDeploiement({ ...ATTENDU, adresse: 'http://localhost:9' }, { essais: 1 });
    assert.equal(echecs.length, 4);
  });

  it('attend réellement entre deux essais quand aucune pause n\'est injectée', async () => {
    const { obtenir } = serveur({ connexion: reponse(500) });
    assert.equal((await verifierApresDeploiement(ATTENDU, { obtenir, essais: 2, pauseMs: 1 })).length, 1);
  });
});

describe('racinePublique', () => {
  it('exige HTTPS, sauf sur la boucle locale, et ne garde que l\'origine', () => {
    assert.equal(racinePublique('https://telesoin.exemple/connexion?x'), 'https://telesoin.exemple');
    assert.equal(racinePublique('http://localhost:4300'), 'http://localhost:4300');
    assert.throws(() => racinePublique('http://telesoin.exemple'), /HTTPS exigé/);
    assert.throws(() => racinePublique(undefined), TypeError);
  });
});
