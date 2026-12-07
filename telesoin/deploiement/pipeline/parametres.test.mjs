import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { enSorties, paliersDeLaLivraison, parametresDeLaLivraison, registreParDefaut } from './parametres.mjs';
import { manifeste } from './essais/doublures.mjs';

describe('paliersDeLaLivraison', () => {
  it('déduit les paliers de la poussée', () => {
    assert.deepEqual(paliersDeLaLivraison({ evenement: 'poussee', reference: 'refs/heads/develop' }), ['dev']);
    assert.deepEqual(paliersDeLaLivraison({ evenement: 'poussee', reference: 'refs/heads/main' }), ['dev', 'preprod']);
    assert.deepEqual(paliersDeLaLivraison({ evenement: 'poussee', reference: 'refs/tags/v2.0.0' }), ['dev', 'preprod', 'prod']);
  });

  it('refuse une poussée hors des branches et étiquettes livrées, et un événement inconnu', () => {
    assert.throws(() => paliersDeLaLivraison({ evenement: 'poussee', reference: 'refs/heads/story/US-1' }), /aucune livraison pour la référence « refs\/heads\/story\/US-1 »/);
    assert.throws(() => paliersDeLaLivraison({ evenement: 'poussee' }), /référence «  »/);
    assert.throws(() => paliersDeLaLivraison({ evenement: 'planifie', reference: 'refs/heads/main' }), /événement inconnu « planifie »/);
    assert.throws(() => paliersDeLaLivraison({}), /événement inconnu «  »/);
  });

  it('déclenchement manuel : de « depuis » à « jusqu\'à », dev seul par défaut', () => {
    assert.deepEqual(paliersDeLaLivraison({ evenement: 'manuel', reference: 'refs/tags/v1.0.0', depuis: 'preprod', jusqua: 'prod' }), ['preprod', 'prod']);
    assert.deepEqual(paliersDeLaLivraison({ evenement: 'manuel', reference: 'refs/heads/develop' }), ['dev']);
    assert.deepEqual(paliersDeLaLivraison({ evenement: 'manuel', reference: 'refs/heads/develop', depuis: '', jusqua: '' }), ['dev'], 'entrées vides de l\'orchestrateur');
    assert.deepEqual(paliersDeLaLivraison({ evenement: 'manuel', reference: 'refs/heads/main', depuis: 'preprod' }), ['preprod']);
  });

  it('refuse un intervalle inversé, ou un palier que la référence ne peut atteindre — avant toute approbation', () => {
    assert.throws(() => paliersDeLaLivraison({ evenement: 'manuel', reference: 'refs/tags/v1.0.0', depuis: 'prod', jusqua: 'dev' }), /« depuis » \(prod\) est au-dessus/);
    assert.throws(() => paliersDeLaLivraison({ evenement: 'manuel', reference: 'refs/heads/develop', jusqua: 'prod' }), /ne peut pas atteindre : preprod, prod/);
  });
});

describe('parametresDeLaLivraison', () => {
  const base = { evenement: 'poussee', reference: 'refs/tags/v1.4.0', commit: 'abcdef1', depot: 'vina/soins-virtuel' };

  it('construit : version de l\'étiquette, cible ovh par défaut (démonstration), registre GHCR du dépôt', () => {
    assert.deepEqual(parametresDeLaLivraison(base), {
      version: '1.4.0', cible: 'ovh', registre: 'ghcr.io/vina/soins-virtuel', construire: 'true', dev: 'true', preprod: 'true', prod: 'true',
    });
  });

  it('promeut un manifeste existant sans reconstruire : sa version fait foi', () => {
    const p = parametresDeLaLivraison({ ...base, evenement: 'manuel', depuis: 'preprod', jusqua: 'prod', manifeste: manifeste('1.3.9').enJson(), cible: 'ovh', registre: 'acr.azurecr.io' });
    assert.deepEqual(p, { version: '1.3.9', cible: 'ovh', registre: 'acr.azurecr.io', construire: 'false', dev: 'false', preprod: 'true', prod: 'true' });
  });

  it('prend la cible par défaut de l\'environnement, et refuse une cible inconnue', () => {
    assert.equal(parametresDeLaLivraison({ ...base, cibleParDefaut: 'azure' }).cible, 'azure');
    assert.throws(() => parametresDeLaLivraison({ ...base, cible: 'gcp' }), /cible inconnue/);
  });
});

describe('registreParDefaut et enSorties', () => {
  it('met le dépôt en minuscules (GHCR l\'exige) et refuse un dépôt mal formé', () => {
    assert.equal(registreParDefaut('Vina/Soins'), 'ghcr.io/vina/soins');
    assert.throws(() => registreParDefaut('vina'), /<organisation>\/<dépôt> attendu/);
    assert.throws(() => registreParDefaut(undefined), /dépôt «  »/);
  });

  it('écrit au format de chaque orchestrateur', () => {
    assert.deepEqual(enSorties({ dev: 'true' }, 'github'), ['dev=true']);
    assert.deepEqual(enSorties({ dev: 'true' }, 'azure-devops'), ['##vso[task.setvariable variable=dev;isOutput=true]true']);
    assert.throws(() => enSorties({}, 'jenkins'), /format de sortie inconnu « jenkins »/);
    assert.throws(() => enSorties({}), /«  »/);
  });
});
