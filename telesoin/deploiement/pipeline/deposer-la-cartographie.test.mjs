// Essais de deploiement/ovh/deposer-la-cartographie.sh (US-612, ADR-0212), exécuté pour de vrai : l'« hôte » est un
// dossier temporaire, joint par un faux ssh qui exécute la commande localement, et docker est un faux qui consigne.
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { chmodSync, existsSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, beforeEach, describe, it } from 'node:test';
import { fileURLToPath } from 'node:url';

const SCRIPT = fileURLToPath(new URL('../ovh/deposer-la-cartographie.sh', import.meta.url));
const TEMP = mkdtempSync(join(tmpdir(), 'cartographie-ovh-'));
after(() => rmSync(TEMP, { recursive: true, force: true }));

const SOURCE = join(TEMP, 'source');
const HOTE = join(TEMP, 'hote');
const OUTILS = join(TEMP, 'outils');
const JOURNAL_DOCKER = join(TEMP, 'docker.log');

function executable(chemin, contenu) {
  writeFileSync(chemin, contenu);
  chmodSync(chemin, 0o755);
}

// Faux ssh : ignore l'option et l'hôte, exécute la commande avec HOME = l'hôte simulé.
mkdirSync(OUTILS, { recursive: true });
executable(join(OUTILS, 'ssh'), `#!/usr/bin/env bash\nwhile [ "$1" = -o ]; do shift 2; done\nshift\nHOME=${HOTE} PATH=${OUTILS}:$PATH exec bash -c "$*"\n`);
executable(join(OUTILS, 'docker'), `#!/bin/sh\necho "$@" >> ${JOURNAL_DOCKER}\n`);

function preparerLaSource({ sans = [] } = {}) {
  rmSync(SOURCE, { recursive: true, force: true });
  mkdirSync(join(SOURCE, 'tuiles', 'glyphes', 'Noto Sans Regular'), { recursive: true });
  const fichiers = ['rimouski.osrm.properties', 'rimouski.osrm.mldgr', 'rimouski.osrm.partition', 'rimouski.osrm.cells',
    'rimouski.osrm.names', 'rimouski-adresses.osm.bz2', 'rimouski.osm.bz2', 'tuiles/rimouski.pmtiles', 'tuiles/glyphes/Noto Sans Regular/0-255.pbf'];
  for (const f of fichiers.filter((x) => !sans.includes(x))) writeFileSync(join(SOURCE, f), `contenu de ${f}`);
}

function deposer(...args) {
  return spawnSync('bash', [SCRIPT, ...args], {
    encoding: 'utf8',
    env: { ...process.env, TELESOIN_CARTOGRAPHIE_SOURCE: SOURCE, TELESOIN_SSH: `${join(OUTILS, 'ssh')} -o BatchMode=yes` },
  });
}

function lireEnv() {
  return readFileSync(join(HOTE, 'telesoin', '.env'), 'utf8');
}

beforeEach(() => {
  rmSync(HOTE, { recursive: true, force: true });
  rmSync(JOURNAL_DOCKER, { force: true });
  mkdirSync(join(HOTE, 'telesoin'), { recursive: true });
  writeFileSync(join(HOTE, 'telesoin', '.env'), 'TELESOIN_BD_NOM=telesoin\nTELESOIN_ROUTES_GEOCODEUR=http://geocodeur-maison:8080\n');
  preparerLaSource();
});

describe('deposer-la-cartographie.sh', () => {
  it('dépose le graphe, les adresses et le fond de carte hors des livraisons, sans l\'extrait brut des voies', () => {
    const r = deposer('--sans-demarrage', 'deploy@hote.exemple', 'telesoin');
    assert.equal(r.status, 0, r.stderr);
    const depot = join(HOTE, 'telesoin', 'cartographie');
    for (const f of ['rimouski.osrm.properties', 'rimouski.osrm.names', 'rimouski-adresses.osm.bz2', 'tuiles/rimouski.pmtiles',
      'tuiles/glyphes/Noto Sans Regular/0-255.pbf']) assert.ok(existsSync(join(depot, f)), `${f} absent`);
    assert.ok(!existsSync(join(depot, 'rimouski.osm.bz2')), 'l\'extrait brut des voies n\'a rien à faire sur l\'hôte');
    assert.equal(readFileSync(join(depot, 'tuiles/rimouski.pmtiles'), 'utf8'), 'contenu de tuiles/rimouski.pmtiles');
    assert.ok(!existsSync(JOURNAL_DOCKER), 'sans démarrage, docker n\'est pas appelé');
  });

  it('allume la cartographie dans le .env sans écraser une valeur posée à la main, et une seule fois', () => {
    assert.equal(deposer('--sans-demarrage', 'deploy@hote.exemple', 'telesoin').status, 0);
    assert.equal(deposer('--sans-demarrage', 'deploy@hote.exemple', 'telesoin').status, 0);
    const env = lireEnv();
    assert.match(env, /^TELESOIN_PROFIL_CARTOGRAPHIE=auto-heberge$/m);
    assert.match(env, new RegExp(`^TELESOIN_CARTOGRAPHIE_DONNEES=${HOTE}/telesoin/cartographie$`, 'm'));
    assert.doesNotMatch(env, /^TELESOIN_ROUTES_(ITINERAIRES|OPTIMISEUR)=/m, 'adresses dérivées par la surcharge OVH, en TLS (ADR-0277)');
    assert.match(env, /^TELESOIN_FOND_DE_CARTE=\/tuiles\/rimouski\.pmtiles$/m);
    assert.match(env, /^TELESOIN_ROUTES_GEOCODEUR=http:\/\/geocodeur-maison:8080$/m, 'un réglage existant n\'est pas touché');
    assert.equal(env.match(/^TELESOIN_ROUTES_GEOCODEUR=/gm).length, 1);
    assert.equal(env.match(/^TELESOIN_PROFIL_CARTOGRAPHIE=/gm).length, 1);
    assert.equal(env.match(/^# Cartographie de démonstration/gm).length, 1);
    assert.match(env, /^TELESOIN_BD_NOM=telesoin$/m, 'les réglages existants restent');
  });

  it('démarre les services de cartographie et recrée l\'API et l\'interface avec la composition de la livraison', () => {
    const r = deposer('deploy@hote.exemple', 'telesoin');
    assert.equal(r.status, 0, r.stderr);
    const appel = readFileSync(JOURNAL_DOCKER, 'utf8').trim();
    assert.match(appel, /^compose -p telesoin --project-directory \S+\/telesoin\/courante --env-file \S+\/telesoin\/\.env --env-file \S+\/telesoin\/\.env\.livraison /);
    assert.match(appel, /deploiement\/ovh\/docker-compose\.production\.yml -f \S+deploiement\/ovh\/docker-compose\.livraison\.yml --profile auto-heberge up -d --no-build certificats-cartographie itineraires itineraires-tls optimiseur optimiseur-tls geocodeur geocodeur-tls tuiles api ui$/);
  });

  it('garde la composition propre à l\'hôte quand elle existe : recréer l\'API ne la débranche pas', () => {
    writeFileSync(join(HOTE, 'telesoin', 'surcharge.yml'), 'services: {}\n');
    assert.equal(deposer('deploy@hote.exemple', 'telesoin').status, 0);
    assert.match(readFileSync(JOURNAL_DOCKER, 'utf8'), /docker-compose\.livraison\.yml -f \S+\/telesoin\/surcharge\.yml --profile/);
  });

  it('refuse de partir si une donnée manque, et ne dépose rien', () => {
    preparerLaSource({ sans: ['tuiles/rimouski.pmtiles', 'rimouski-adresses.osm.bz2'] });
    const r = deposer('deploy@hote.exemple', 'telesoin');
    assert.equal(r.status, 66);
    assert.match(r.stderr, /rimouski-adresses\.osm\.bz2 tuiles\/rimouski\.pmtiles/);
    assert.match(r.stderr, /preparer-la-cartographie\.sh/);
    assert.ok(!existsSync(join(HOTE, 'telesoin', 'cartographie')));
    assert.doesNotMatch(lireEnv(), /CARTOGRAPHIE/);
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

// Surcharge OVH (ADR-0277) : les moteurs que le dépôt allume ne sont joints que par leurs relais TLS, quel que soit le
// .env de l'hôte; et chaque service que le dépôt démarre est déclaré au profil interpolé du palier.
describe('surcharge OVH de la cartographie', () => {
  const SURCHARGE = readFileSync(fileURLToPath(new URL('../ovh/docker-compose.production.yml', import.meta.url)), 'utf8');

  it('dérive les adresses des moteurs de l\'interrupteur, en https sur 8443, avec l\'autorité des relais', () => {
    const routes = [...SURCHARGE.matchAll(/^\s+(TELESOIN_ROUTES_[A-Z]+): (.+)$/gm)].map(([, cle, valeur]) => [cle, valeur]);
    assert.deepEqual(Object.fromEntries(routes), {
      TELESOIN_ROUTES_GEOCODEUR: '${TELESOIN_PROFIL_CARTOGRAPHIE:+https://geocodeur:8443}',
      TELESOIN_ROUTES_ITINERAIRES: '${TELESOIN_PROFIL_CARTOGRAPHIE:+https://itineraires:8443}',
      TELESOIN_ROUTES_OPTIMISEUR: '${TELESOIN_PROFIL_CARTOGRAPHIE:+https://optimiseur:8443}',
      TELESOIN_ROUTES_AUTORITE: '${TELESOIN_PROFIL_CARTOGRAPHIE:+/certificats-cartographie/ca.crt}',
    });
  });

  it('allume les relais et leur autorité avec la cartographie', () => {
    for (const service of ['certificats-cartographie', 'geocodeur-tls', 'itineraires-tls', 'optimiseur-tls']) {
      assert.match(SURCHARGE, new RegExp(`^  ${service}:\\n    profiles: \\["\\$\\{TELESOIN_PROFIL_CARTOGRAPHIE:-cartographie\\}"\\]$`, 'm'), service);
    }
  });
});
