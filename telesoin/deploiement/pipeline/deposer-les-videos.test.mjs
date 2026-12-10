// Essais de deploiement/ovh/deposer-les-videos.sh (US-611), exécuté pour de vrai : l'« hôte » est un dossier
// temporaire, joint par un faux ssh qui exécute la commande localement, et docker est un faux qui consigne.
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { chmodSync, existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, beforeEach, describe, it } from 'node:test';
import { fileURLToPath } from 'node:url';

const SCRIPT = fileURLToPath(new URL('../ovh/deposer-les-videos.sh', import.meta.url));
const TEMP = mkdtempSync(join(tmpdir(), 'videos-ovh-'));
after(() => rmSync(TEMP, { recursive: true, force: true }));

const SOURCE = join(TEMP, 'source');
const HOTE = join(TEMP, 'hote');
const OUTILS = join(TEMP, 'outils');
const JOURNAL_DOCKER = join(TEMP, 'docker.log');
const PUBLIE = join(HOTE, 'telesoin', 'videos-des-exigences');

function executable(chemin, contenu) {
  writeFileSync(chemin, contenu);
  chmodSync(chemin, 0o755);
}

mkdirSync(OUTILS, { recursive: true });
executable(join(OUTILS, 'ssh'), `#!/usr/bin/env bash\nwhile [ "$1" = -o ]; do shift 2; done\nshift\nHOME=${HOTE} PATH=${OUTILS}:$PATH exec bash -c "$*"\n`);
executable(join(OUTILS, 'docker'), `#!/bin/sh\necho "$@" >> ${JOURNAL_DOCKER}\n`);

function preparerLaSource({ sans = [], manifeste = '{\n  "version": 1,\n  "criteres": []\n}\n' } = {}) {
  rmSync(SOURCE, { recursive: true, force: true });
  for (const dossier of ['film', 'criteres', 'cas', '.travail']) mkdirSync(join(SOURCE, dossier), { recursive: true });
  const fichiers = { 'manifeste.json': manifeste, 'montage.json': '{}', 'film/film-complet.mp4': 'film', 'film/film-complet.jpg': 'image',
    'criteres/1.1.mp4': 'critère', 'cas/OVH-1.1-1.mp4': 'cas', 'cas/OVH-1.1-1.jpg': 'vignette', '.travail/OVH-1.1-1.aiff': 'voix' };
  for (const [f, contenu] of Object.entries(fichiers)) if (!sans.includes(f)) writeFileSync(join(SOURCE, f), contenu);
}

function deposer(...args) {
  return spawnSync('bash', [SCRIPT, ...args], {
    encoding: 'utf8',
    env: { ...process.env, TELESOIN_VIDEOS_SOURCE: SOURCE, TELESOIN_SSH: `${join(OUTILS, 'ssh')} -o BatchMode=yes` },
  });
}

const lireEnv = () => readFileSync(join(HOTE, 'telesoin', '.env'), 'utf8');

beforeEach(() => {
  rmSync(HOTE, { recursive: true, force: true });
  rmSync(JOURNAL_DOCKER, { force: true });
  mkdirSync(join(HOTE, 'telesoin'), { recursive: true });
  writeFileSync(join(HOTE, 'telesoin', '.env'), 'TELESOIN_BD_NOM=telesoin\n');
  preparerLaSource();
});

describe('deposer-les-videos.sh', () => {
  it('publie le manifeste, le film, les critères et les cas hors des livraisons, sans le travail du montage', () => {
    const r = deposer('--sans-demarrage', 'deploy@hote.exemple', 'telesoin');
    assert.equal(r.status, 0, r.stderr);
    for (const f of ['manifeste.json', 'film/film-complet.mp4', 'film/film-complet.jpg', 'criteres/1.1.mp4', 'cas/OVH-1.1-1.mp4']) {
      assert.ok(existsSync(join(PUBLIE, f)), `${f} absent`);
    }
    assert.ok(!existsSync(join(PUBLIE, '.travail')), 'le dossier de travail reste sur le poste');
    assert.ok(!existsSync(join(PUBLIE, 'montage.json')), 'seul le manifeste de la vitrine est publié');
    assert.ok(!existsSync(JOURNAL_DOCKER), 'sans démarrage, docker n\'est pas appelé');
  });

  it('remplace une publication précédente sans en garder de reste', () => {
    mkdirSync(join(PUBLIE, 'cas'), { recursive: true });
    writeFileSync(join(PUBLIE, 'cas', 'OVH-9.9-9.mp4'), 'ancien');
    assert.equal(deposer('--sans-demarrage', 'deploy@hote.exemple', 'telesoin').status, 0);
    assert.ok(!existsSync(join(PUBLIE, 'cas', 'OVH-9.9-9.mp4')));
    assert.ok(!existsSync(`${PUBLIE}.ancien`) && !existsSync(`${PUBLIE}.nouveau`));
  });

  it('pose le dossier monté dans le .env une seule fois, sans écraser une valeur posée à la main', () => {
    assert.equal(deposer('--sans-demarrage', 'deploy@hote.exemple', 'telesoin').status, 0);
    assert.equal(deposer('--sans-demarrage', 'deploy@hote.exemple', 'telesoin').status, 0);
    assert.match(lireEnv(), new RegExp(`^TELESOIN_DOSSIER_DES_VIDEOS=${PUBLIE}$`, 'm'));
    assert.equal(lireEnv().match(/^TELESOIN_DOSSIER_DES_VIDEOS=/gm).length, 1);
    assert.match(lireEnv(), /^TELESOIN_BD_NOM=telesoin$/m);

    writeFileSync(join(HOTE, 'telesoin', '.env'), 'TELESOIN_DOSSIER_DES_VIDEOS=/ailleurs\n');
    assert.equal(deposer('--sans-demarrage', 'deploy@hote.exemple', 'telesoin').status, 0);
    assert.equal(lireEnv(), 'TELESOIN_DOSSIER_DES_VIDEOS=/ailleurs\n');
  });

  it('recrée l\'interface avec la composition de la livraison', () => {
    const r = deposer('deploy@hote.exemple', 'telesoin');
    assert.equal(r.status, 0, r.stderr);
    const appel = readFileSync(JOURNAL_DOCKER, 'utf8').trim();
    assert.match(appel, /^compose -p telesoin --project-directory \S+\/telesoin\/courante --env-file \S+\/telesoin\/\.env --env-file \S+\/telesoin\/\.env\.livraison /);
    assert.match(appel, /docker-compose\.livraison\.yml --profile auto-heberge up -d --no-build --force-recreate ui$/);
  });

  it('refuse de partir sans film ni manifeste, et ne publie rien', () => {
    preparerLaSource({ sans: ['film/film-complet.mp4', 'manifeste.json'] });
    const r = deposer('deploy@hote.exemple', 'telesoin');
    assert.equal(r.status, 66);
    assert.match(r.stderr, /manifeste\.json film\/film-complet\.mp4/);
    assert.match(r.stderr, /npm run videos:ovh/);
    assert.ok(!existsSync(PUBLIE));
  });

  it('refuse un manifeste qui n\'est pas celui de la vitrine', () => {
    preparerLaSource({ manifeste: '{ "campagne": "OVH" }\n' });
    const r = deposer('deploy@hote.exemple', 'telesoin');
    assert.equal(r.status, 65);
    assert.ok(!existsSync(PUBLIE));
  });

  it('refuse un palier non préparé (.env absent)', () => {
    rmSync(join(HOTE, 'telesoin', '.env'));
    const r = deposer('--sans-demarrage', 'deploy@hote.exemple', 'telesoin');
    assert.notEqual(r.status, 0);
    assert.match(r.stderr, /palier non préparé/);
  });

  it('refuse un usage, un hôte ou une racine invalides', () => {
    assert.equal(deposer().status, 64);
    assert.equal(deposer('deploy@hote.exemple').status, 64);
    assert.equal(deposer('hote.exemple', 'telesoin').status, 64);
    assert.equal(deposer('deploy@hote.exemple', '../telesoin').status, 64);
    assert.equal(deposer('deploy@hote.exemple', 'telesoin; rm -rf ~').status, 64);
  });
});
