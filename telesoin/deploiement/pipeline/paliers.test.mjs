// Essais des paliers et des versions : node --test deploiement/pipeline/
import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { CIBLES, ErreurDePalier, Palier, noms, verifierLaCible, versionDeLaReference } from './paliers.mjs';

describe('Palier', () => {
  it('connaît les trois paliers, dans l\'ordre de promotion', () => {
    assert.deepEqual(noms(), ['dev', 'preprod', 'prod']);
    assert.deepEqual(Palier.tous().map((p) => p.rang), [0, 1, 2]);
  });

  it('refuse un palier inconnu, en nommant les paliers admis', () => {
    assert.throws(() => Palier.depuis('recette'), (e) => e instanceof ErreurDePalier && /admis dev, preprod, prod/.test(e.message));
    assert.throws(() => Palier.depuis(undefined), /palier inconnu «  »/);
  });

  it('exige une approbation humaine au-dessus de dev seulement', () => {
    assert.deepEqual(Palier.tous().map((p) => [p.nom, p.exigeApprobation]), [['dev', false], ['preprod', true], ['prod', true]]);
  });

  it('exige une étiquette signée pour la production seulement', () => {
    assert.deepEqual(Palier.tous().filter((p) => p.exigeEtiquetteSignee).map((p) => p.nom), ['prod']);
  });

  it('chaîne les paliers : prod après preprod, preprod après dev, rien avant dev', () => {
    assert.equal(Palier.depuis('prod').precedent.nom, 'preprod');
    assert.equal(Palier.depuis('preprod').precedent.nom, 'dev');
    assert.equal(Palier.depuis('dev').precedent, null);
    assert.ok(Palier.depuis('prod').estAuDessusDe(Palier.depuis('dev')));
    assert.ok(!Palier.depuis('dev').estAuDessusDe(Palier.depuis('preprod')));
  });

  it('déclare l\'environnement de l\'application de chaque palier (ADR-0086)', () => {
    assert.deepEqual(Palier.tous().map((p) => p.environnement), ['developpement', 'recette', 'production']);
  });

  it('admet develop et main en dev, main en preprod, une étiquette de version partout', () => {
    const dev = Palier.depuis('dev');
    const preprod = Palier.depuis('preprod');
    const prod = Palier.depuis('prod');
    assert.ok(dev.admetLaReference('refs/heads/develop') && dev.admetLaReference('refs/heads/main'));
    assert.ok(!dev.admetLaReference('refs/heads/story/US-1'));
    assert.ok(!preprod.admetLaReference('refs/heads/develop') && preprod.admetLaReference('refs/heads/main'));
    assert.ok(prod.admetLaReference('refs/tags/v1.2.3'));
    assert.ok(!prod.admetLaReference('refs/heads/main'));
    assert.ok(!prod.admetLaReference('refs/tags/v1.2'));
    assert.ok(!prod.admetLaReference('refs/tags/v01.2.3'));
    assert.ok(!prod.admetLaReference(undefined));
  });

  it('nomme les valeurs Helm et la disposition OVH de chaque palier', () => {
    const prod = Palier.depuis('prod');
    assert.deepEqual(prod.valeursHelm, ['values-production.yaml']);
    assert.deepEqual(Palier.depuis('dev').valeursHelm, ['values-dev.yaml']);
    assert.equal(prod.projetOvh, 'telesoin');
    assert.equal(prod.racineOvh, 'telesoin');
    assert.equal(Palier.depuis('preprod').racineOvh, 'telesoin-preprod');
    prod.valeursHelm.push('autre.yaml');
    assert.deepEqual(prod.valeursHelm, ['values-production.yaml'], 'copie défensive');
  });

  it('est immuable', () => {
    assert.throws(() => { Palier.depuis('dev').nouveau = 1; }, TypeError);
  });
});

describe('verifierLaCible', () => {
  it('admet azure et ovh seulement', () => {
    assert.deepEqual(CIBLES, ['azure', 'ovh']);
    assert.equal(verifierLaCible('ovh'), 'ovh');
    assert.throws(() => verifierLaCible('aws'), /cible inconnue « aws »/);
    assert.throws(() => verifierLaCible(undefined), /cible inconnue «  »/);
  });
});

describe('versionDeLaReference', () => {
  it('prend la version de l\'étiquette', () => {
    assert.equal(versionDeLaReference('refs/tags/v1.20.3', 'abc'), '1.20.3');
  });

  it('compose branche et commit court hors étiquette, jamais « latest »', () => {
    assert.equal(versionDeLaReference('refs/heads/develop', '0123456789abcdef0123'), '0.0.0-develop.0123456789ab');
    assert.equal(versionDeLaReference('refs/heads/lot_x.y', '0123456789'), '0.0.0-lot-x-y.0123456789');
  });

  it('refuse une référence ou un commit inexploitable', () => {
    assert.throws(() => versionDeLaReference('refs/pull/1/merge', '0123456'), ErreurDePalier);
    assert.throws(() => versionDeLaReference('refs/heads/develop', 'zz'), /commit « zz »/);
    assert.throws(() => versionDeLaReference(undefined, undefined), /référence «  »/);
  });
});
