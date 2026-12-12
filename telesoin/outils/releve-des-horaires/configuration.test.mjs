// Essais des réglages du client de relevé : node --test 'outils/releve-des-horaires/*.test.mjs'
import assert from 'node:assert/strict';
import { mkdtempSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { describe, it } from 'node:test';
import { ErreurDeReglage, lireLaConfiguration } from './configuration.mjs';

const MINIMUM = {
  TELESOIN_RELEVE_API: 'https://telesoin.exemple.qc.ca/api/externe/v1/',
  TELESOIN_RELEVE_JETON_URL: 'https://idp.exemple.qc.ca/realms/telesoin/protocol/openid-connect/token',
  TELESOIN_RELEVE_CLIENT_ID: 'releve-des-horaires',
  TELESOIN_RELEVE_CLIENT_SECRET: 'secret-d-essai',
};

const lire = (env) => lireLaConfiguration(env, () => { throw new Error('aucun fichier attendu'); });

describe('lireLaConfiguration', () => {
  it('rend les valeurs par défaut documentées, l\'adresse sans barre finale', () => {
    const config = lire(MINIMUM);
    assert.equal(config.api, 'https://telesoin.exemple.qc.ca/api/externe/v1');
    assert.equal(config.scope, 'telesoin.horaires.relever');
    assert.equal(config.dossier, '/releves');
    assert.deepEqual(config.heure, { heures: 2, minutes: 30 });
    assert.equal(config.fuseau, 'America/Toronto');
    assert.equal(config.conservationJours, 30);
    assert.equal(config.taille, 1000);
    assert.equal(config.joursAvant, null);
    assert.equal(config.joursApres, null);
    assert.equal(config.essais, 5);
    assert.equal(config.delaiInitialMs, 5000);
    assert.equal(config.delaiDeReponseSecondes, 60);
    assert.ok(Object.isFrozen(config));
  });

  it('lit chaque réglage fourni', () => {
    const config = lire({ ...MINIMUM, TELESOIN_RELEVE_SCOPE: 'autre', TELESOIN_RELEVE_DOSSIER: '/srv/releves',
      TELESOIN_RELEVE_HEURE: '23:05', TELESOIN_RELEVE_FUSEAU: 'America/Halifax',
      TELESOIN_RELEVE_CONSERVATION_JOURS: '90', TELESOIN_RELEVE_TAILLE: '5000', TELESOIN_RELEVE_JOURS_AVANT: '0',
      TELESOIN_RELEVE_JOURS_APRES: '30', TELESOIN_RELEVE_ESSAIS: '3', TELESOIN_RELEVE_DELAI_INITIAL_MS: '0',
      TELESOIN_RELEVE_DELAI_DE_REPONSE_SECONDES: '120' });
    assert.deepEqual({ ...config, secret: undefined }, { ...config, secret: undefined, scope: 'autre',
      dossier: '/srv/releves', heure: { heures: 23, minutes: 5 }, fuseau: 'America/Halifax', conservationJours: 90,
      taille: 5000, joursAvant: 0, joursApres: 30, essais: 3, delaiInitialMs: 0, delaiDeReponseSecondes: 120 });
  });

  it('préfère le secret d\'un fichier monté, sans ses blancs', () => {
    const config = lireLaConfiguration({ ...MINIMUM, TELESOIN_RELEVE_CLIENT_SECRET: '',
      TELESOIN_RELEVE_CLIENT_SECRET_FICHIER: '/run/secrets/releve' }, (chemin) => {
      assert.equal(chemin, '/run/secrets/releve');
      return 'du-fichier\n';
    });
    assert.equal(config.secret, 'du-fichier');
  });

  it('lit par défaut le fichier de secret sur le disque', () => {
    const dossier = mkdtempSync(join(tmpdir(), 'releve-secret-'));
    try {
      writeFileSync(join(dossier, 'secret'), 'sur-disque\n');
      assert.equal(lireLaConfiguration({ ...MINIMUM, TELESOIN_RELEVE_CLIENT_SECRET_FICHIER: join(dossier, 'secret') })
        .secret, 'sur-disque');
    } finally {
      rmSync(dossier, { recursive: true, force: true });
    }
  });

  it('refuse un fichier de secret vide', () => {
    assert.throws(() => lireLaConfiguration({ ...MINIMUM, TELESOIN_RELEVE_CLIENT_SECRET_FICHIER: '/vide' }, () => ' \n'),
      /ne contient aucun secret/);
  });

  for (const nom of ['TELESOIN_RELEVE_API', 'TELESOIN_RELEVE_JETON_URL', 'TELESOIN_RELEVE_CLIENT_ID',
    'TELESOIN_RELEVE_CLIENT_SECRET']) {
    it(`exige ${nom}`, () => {
      assert.throws(() => lire({ ...MINIMUM, [nom]: ' ' }), (e) => e instanceof ErreurDeReglage
        && e.message === `${nom} est requis.`);
    });
  }

  it('exige https, sauf essai local déclaré', () => {
    const enClair = { ...MINIMUM, TELESOIN_RELEVE_API: 'http://localhost:8080/api/externe/v1' };
    assert.throws(() => lire(enClair), /doit être en https/);
    assert.equal(lire({ ...enClair, TELESOIN_RELEVE_PERMETTRE_HTTP: 'oui' }).api, 'http://localhost:8080/api/externe/v1');
    assert.throws(() => lire({ ...MINIMUM, TELESOIN_RELEVE_JETON_URL: 'ftp://idp' , TELESOIN_RELEVE_PERMETTRE_HTTP: 'oui' }),
      /doit être en https/);
  });

  it('refuse une adresse illisible', () => {
    assert.throws(() => lire({ ...MINIMUM, TELESOIN_RELEVE_API: 'pas une adresse' }), /n'est pas une adresse/);
  });

  it('refuse une heure, un fuseau ou un entier hors des bornes', () => {
    assert.throws(() => lire({ ...MINIMUM, TELESOIN_RELEVE_HEURE: '24:00' }), /HH:MM/);
    assert.throws(() => lire({ ...MINIMUM, TELESOIN_RELEVE_FUSEAU: 'Mars/Olympus' }), /fuseau IANA/);
    assert.throws(() => lire({ ...MINIMUM, TELESOIN_RELEVE_TAILLE: '5001' }), /de 1 à 5000/);
    assert.throws(() => lire({ ...MINIMUM, TELESOIN_RELEVE_CONSERVATION_JOURS: '0' }), /de 1 à 3650/);
    assert.throws(() => lire({ ...MINIMUM, TELESOIN_RELEVE_ESSAIS: '2,5' }), /reçu « 2,5 »/);
  });
});
