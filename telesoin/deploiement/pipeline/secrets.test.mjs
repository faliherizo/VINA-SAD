import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { describe, it } from 'node:test';
import { ErreurDeSecret, SECRETS_FOURNIS, SECRETS_PRODUITS, etapesDesSecrets, rappelsApresLesSecrets, verifierLaRotation, verifierLeCoffre } from './secrets.mjs';
import { executerLesEtapes } from './etapes.mjs';
import { ExecuteurDeDoublure } from './essais/doublures.mjs';

const VALUES = readFileSync(new URL('../kubernetes/telesoin/values.yaml', import.meta.url), 'utf8');
const sequence = () => { let n = 0; return (taille) => Buffer.alloc(taille, ++n); };

describe('etapesDesSecrets', () => {
  it('couvre exactement les secrets du chart (secrets.objetsKeyVault), produits ou fournis', () => {
    const section = VALUES.slice(VALUES.indexOf('  objetsKeyVault:'), VALUES.indexOf('\nidentites:'));
    const duChart = new Set([...section.matchAll(/:\s+(telesoin-[a-z-]+)\s*$/gm)].map((m) => m[1]));
    const connus = new Set([...Object.keys(SECRETS_PRODUITS), ...SECRETS_FOURNIS]);
    assert.deepEqual([...duChart].sort(), [...connus].sort());
  });

  it('amorce seulement ce qui manque, valeurs tirées au hasard et versées par l\'entrée standard', () => {
    const e = new ExecuteurDeDoublure((argv) => (argv[3] === 'show' ? { sortie: argv[7] === 'telesoin-media-cle' ? 'https://kv/secrets/x\n' : '' } : {}));
    executerLesEtapes(etapesDesSecrets({ coffre: 'kv-telesoin-dev' }, { aleatoire: sequence() }), { executeur: e });
    const ecritures = e.appels.filter((a) => a.argv[3] === 'set');
    assert.equal(ecritures.length, Object.keys(SECRETS_PRODUITS).length - 1, 'la clé du média, déjà là, n\'est pas touchée');
    assert.ok(ecritures.every((a) => a.argv.includes('/dev/stdin') && /^[0-9a-f]{64}$/.test(a.entree)));
    assert.equal(new Set(ecritures.map((a) => a.entree)).size, ecritures.length, 'une valeur différente par secret');
    assert.ok(!e.lignes().some((l) => ecritures.some((a) => l.includes(a.entree))), 'aucune valeur en argument');
  });

  it('préfixe la clé du serveur média (identifiant LiveKit lisible)', () => {
    const etape = etapesDesSecrets({ coffre: 'kv-x' }, { aleatoire: sequence() }).find((x) => x.titre.includes('telesoin-media-cle'));
    assert.match(etape.entree(), /^telesoin-[0-9a-f]{64}$/);
  });

  it('emploie le CSPRNG du système par défaut', () => {
    assert.match(etapesDesSecrets({ coffre: 'kv-x' })[0].entree(), /^[0-9a-f]{64}$/);
  });

  it('tourne nommément un secret déjà présent', () => {
    const e = new ExecuteurDeDoublure((argv) => (argv[3] === 'show' ? { sortie: 'present' } : {}));
    executerLesEtapes(etapesDesSecrets({ coffre: 'kv-x', rotation: ['telesoin-media-secret'] }, { aleatoire: sequence() }), { executeur: e });
    assert.deepEqual(e.appels.filter((a) => a.argv[3] === 'set').map((a) => a.argv[7]), ['telesoin-media-secret']);
  });
});

describe('verifierLaRotation et verifierLeCoffre', () => {
  it('refuse la rotation des mots de passe de la base et des noms inconnus', () => {
    assert.throws(() => verifierLaRotation(['telesoin-bd-execution-motdepasse', 'inconnu']), (e) => e instanceof ErreurDeSecret
      && /telesoin-bd-execution-motdepasse, inconnu/.test(e.message));
    assert.deepEqual(verifierLaRotation(['telesoin-supervision-jeton']), ['telesoin-supervision-jeton']);
  });

  it('refuse un nom de Key Vault invalide', () => {
    assert.equal(verifierLeCoffre('kv-telesoin-prod'), 'kv-telesoin-prod');
    for (const nom of ['kv', '1kv-x', 'kv_x', 'k'.repeat(25), undefined]) assert.throws(() => verifierLeCoffre(nom), /nom de Key Vault invalide/);
  });
});

describe('rappelsApresLesSecrets', () => {
  it('nomme ce qui reste à fournir, et le redémarrage après une rotation', () => {
    assert.equal(rappelsApresLesSecrets({}).length, 2);
    assert.match(rappelsApresLesSecrets({ rotation: ['x'] }).at(-1), /rollout restart/);
  });
});
