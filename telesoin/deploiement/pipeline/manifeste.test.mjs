import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { ErreurDeManifeste, ImagePromue, ManifesteDeLivraison } from './manifeste.mjs';
import { EMPREINTE, images } from './essais/doublures.mjs';

describe('ImagePromue', () => {
  it('découpe registre, dépôt et empreinte', () => {
    const image = new ImagePromue('api', `ghcr.io/vina/soins-virtuel/telesoin-api@${EMPREINTE}`);
    assert.deepEqual({ ...image }, {
      nom: 'api', reference: `ghcr.io/vina/soins-virtuel/telesoin-api@${EMPREINTE}`,
      registre: 'ghcr.io/vina/soins-virtuel', depot: 'telesoin-api', empreinte: EMPREINTE,
    });
  });

  it('admet un registre à port', () => {
    assert.equal(new ImagePromue('ui', `registre.local:5000/telesoin-ui@${EMPREINTE}`).registre, 'registre.local:5000');
  });

  it('refuse une étiquette, une empreinte tronquée ou une image sans registre', () => {
    for (const reference of ['acr.io/telesoin-api:1.2.3', `acr.io/telesoin-api@sha256:${'a'.repeat(63)}`, `telesoin-api@${EMPREINTE}`, undefined]) {
      assert.throws(() => new ImagePromue('api', reference), (e) => e instanceof ErreurDeManifeste && /image « api »/.test(e.message));
    }
  });
});

describe('ManifesteDeLivraison', () => {
  it('lit le manifeste écrit par le gabarit des images, et le réécrit à l\'identique', () => {
    const texte = JSON.stringify({ version: '1.2.3', images: images() });
    const manifeste = ManifesteDeLivraison.lire(texte);
    assert.equal(manifeste.version, '1.2.3');
    assert.deepEqual(manifeste.images.map((i) => i.nom), ['api', 'ui', 'base', 'outillage']);
    assert.equal(manifeste.image('base').depot, 'telesoin-base');
    assert.equal(manifeste.registreUnique(), 'acrtelesoin.azurecr.io');
    assert.equal(manifeste.enJson(), `${texte}\n`);
    assert.ok(Object.isFrozen(manifeste) && Object.isFrozen(manifeste.images));
  });

  it('refuse un JSON illisible', () => {
    assert.throws(() => ManifesteDeLivraison.lire('{'), /manifeste illisible/);
    assert.throws(() => ManifesteDeLivraison.lire('null'), /version invalide/);
  });

  it('refuse une image manquante, en la nommant', () => {
    const { ui, ...sansUi } = images();
    assert.ok(ui);
    assert.throws(() => new ManifesteDeLivraison('1.2.3', sansUi), /images manquantes au manifeste : ui/);
  });

  it('refuse une version qui ne serait pas une étiquette Kubernetes valide', () => {
    for (const version of ['', '1.2.3+build', 'x'.repeat(64), '-1']) {
      assert.throws(() => new ManifesteDeLivraison(version, images()), /version invalide/);
    }
    assert.equal(new ManifesteDeLivraison('0.0.0-develop.0123456789ab', images()).version, '0.0.0-develop.0123456789ab');
  });

  it('refuse des images venues de plusieurs registres (le chart n\'en connaît qu\'un)', () => {
    const melange = { ...images(), ui: `ghcr.io/vina/telesoin-ui@${EMPREINTE}` };
    assert.throws(() => new ManifesteDeLivraison('1.2.3', melange).registreUnique(), /plusieurs registres/);
  });
});
