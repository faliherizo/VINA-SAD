// Essais de deploiement/ovh/preparer-le-palier.sh, exécuté pour de vrai dans un dossier temporaire (bash, openssl).
import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { mkdtempSync, readFileSync, rmSync, statSync, writeFileSync, mkdirSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, describe, it } from 'node:test';
import { fileURLToPath } from 'node:url';

const SCRIPT = fileURLToPath(new URL('../ovh/preparer-le-palier.sh', import.meta.url));
const RACINE = mkdtempSync(join(tmpdir(), 'paliers-ovh-'));
after(() => rmSync(RACINE, { recursive: true, force: true }));

function preparer(...args) {
  return spawnSync('bash', [SCRIPT, ...args], { encoding: 'utf8', env: { ...process.env, TELESOIN_RACINE_DES_PALIERS: RACINE } });
}

function lireEnv(racine) {
  return Object.fromEntries(readFileSync(join(RACINE, racine, '.env'), 'utf8').split('\n')
    .filter((l) => l && !l.startsWith('#')).map((l) => [l.slice(0, l.indexOf('=')), l.slice(l.indexOf('=') + 1)]));
}

describe('preparer-le-palier.sh', () => {
  it('prépare dev : .env en 0600, secrets tirés, ports et environnement du palier, rien d\'affiché', () => {
    const r = preparer('dev', 'dev.telesoin.exemple', '192.0.2.10');
    assert.equal(r.status, 0, r.stderr);
    const env = lireEnv('telesoin-dev');
    assert.equal(statSync(join(RACINE, 'telesoin-dev', '.env')).mode & 0o777, 0o600);
    assert.equal(env.TELESOIN_ENVIRONNEMENT, 'developpement');
    assert.equal(env.TELESOIN_PORT_UI, '4320');
    assert.equal(env.TELESOIN_RESEAU_PARTAGE, 'telesoin-dev_partage');
    assert.equal(env.TELESOIN_FEDERATION_RETOUR, 'https://dev.telesoin.exemple/api/session/federation/retour');
    assert.match(env.TELESOIN_BD_MOTDEPASSE, /^[0-9a-f]{64}$/);
    assert.notEqual(env.TELESOIN_BD_MOTDEPASSE, env.TELESOIN_BD_EXECUTION_MOTDEPASSE);
    assert.match(env.TELESOIN_MEDIA_SECRET, /^[0-9a-f]{96}$/);
    for (const [cle, valeur] of Object.entries(env)) {
      assert.notEqual(valeur, '', `${cle} vide`);
      if (/MOTDEPASSE|SECRET/.test(cle)) assert.ok(!r.stdout.includes(valeur) && !r.stderr.includes(valeur), `${cle} affiché`);
    }
    assert.ok(!('TELESOIN_CLES_PART_DE_DESCELLEMENT' in env), 'la part de descellement ne s\'invente pas');
    assert.ok(statSync(join(RACINE, 'telesoin-dev', 'versions')).isDirectory());
  });

  it('prépare preprod et prod (serveur de démonstration existant : racine et réseau « telesoin »)', () => {
    assert.equal(preparer('preprod', 'preprod.telesoin.exemple', '192.0.2.10').status, 0);
    assert.equal(lireEnv('telesoin-preprod').TELESOIN_ENVIRONNEMENT, 'recette');
    assert.equal(preparer('prod', 'telesoin.exemple', '192.0.2.10').status, 0);
    const prod = lireEnv('telesoin');
    assert.deepEqual([prod.TELESOIN_ENVIRONNEMENT, prod.TELESOIN_PORT_UI, prod.TELESOIN_RESEAU_PARTAGE], ['production', '4300', 'telesoin_partage']);
  });

  it('refuse d\'écraser un .env existant (base et coffre déjà initialisés)', () => {
    mkdirSync(join(RACINE, 'telesoin-dev'), { recursive: true });
    writeFileSync(join(RACINE, 'telesoin-dev', '.env'), 'EXISTANT=1\n');
    const r = preparer('dev', 'dev.telesoin.exemple', '192.0.2.10');
    assert.equal(r.status, 73);
    assert.equal(readFileSync(join(RACINE, 'telesoin-dev', '.env'), 'utf8'), 'EXISTANT=1\n');
  });

  it('refuse un usage, un palier, un nom public ou une IP invalides', () => {
    assert.equal(preparer('dev').status, 64);
    assert.match(preparer('qa', 'x.exemple', '192.0.2.1').stderr, /palier inconnu « qa »/);
    assert.match(preparer('dev', 'Pas un nom', '192.0.2.1').stderr, /nom public invalide/);
    assert.match(preparer('dev', 'x.exemple', '192.0.2').stderr, /IP publique invalide/);
  });
});
