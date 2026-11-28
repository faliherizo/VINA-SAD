import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { ErreurDEtape, executerLesEtapes, substituer } from './etapes.mjs';
import { ExecuteurDeSimulation } from './executeur.mjs';
import { ExecuteurDeDoublure } from './essais/doublures.mjs';

const APPLICATION = {
  titre: 'application', capturer: 'appli',
  lire: ['az', 'ad', 'app', 'list'], creer: ['az', 'ad', 'app', 'create'],
};
const PRINCIPAL = { titre: 'principal', lire: ['az', 'ad', 'sp', 'show', '--id', '{{appli}}'], creer: ['az', 'ad', 'sp', 'create', '--id', '{{appli}}'] };

describe('substituer', () => {
  it('remplace les valeurs citées, et refuse une valeur pas encore produite', () => {
    assert.deepEqual(substituer(['--id', 'x{{a}}y'], { a: '1' }), ['--id', 'x1y']);
    assert.throws(() => substituer(['{{b}}'], {}), (e) => e instanceof ErreurDEtape && /\{\{b\}\}/.test(e.message));
  });
});

describe('executerLesEtapes', () => {
  it('ne crée pas ce qui existe déjà, et en reprend la valeur (rejouable sans effet)', () => {
    const e = new ExecuteurDeDoublure((argv) => ({ sortie: argv[3] === 'list' ? 'app-1\n' : 'principal-1\n' }));
    const journal = [];
    const valeurs = executerLesEtapes([APPLICATION, PRINCIPAL], { executeur: e, journal: (l) => journal.push(l) });
    assert.deepEqual(valeurs, { appli: 'app-1' });
    assert.deepEqual(e.lignes(), ['az ad app list', 'az ad sp show --id app-1']);
    assert.deepEqual(journal, ['déjà en place : application', 'déjà en place : principal']);
  });

  it('crée ce qui manque — lecture vide ou en échec — et transmet la valeur produite', () => {
    const e = new ExecuteurDeDoublure((argv) => {
      if (argv[3] === 'list') return { sortie: '' };
      if (argv[3] === 'show') return { code: 3, erreur: 'introuvable' };
      return { sortie: argv[3] === 'create' && argv[2] === 'app' ? 'app-neuve\n' : '' };
    });
    const valeurs = executerLesEtapes([APPLICATION, PRINCIPAL], { executeur: e, valeurs: { deja: 'x' } });
    assert.deepEqual(valeurs, { deja: 'x', appli: 'app-neuve' });
    assert.deepEqual(e.lignes(), ['az ad app list', 'az ad app create', 'az ad sp show --id app-neuve', 'az ad sp create --id app-neuve']);
  });

  it('refuse une création muette quand une valeur est attendue, et dit l\'échec d\'une création', () => {
    assert.throws(() => executerLesEtapes([APPLICATION], { executeur: new ExecuteurDeDoublure() }), /application : aucune valeur rendue/);
    const refus = new ExecuteurDeDoublure((argv) => (argv[3] === 'create' ? { code: 1, erreur: 'Insufficient privileges\n' } : {}));
    assert.throws(() => executerLesEtapes([APPLICATION], { executeur: refus }), /application : échec \(code 1\) Insufficient privileges$/);
  });

  it('rejoue toujours une étape « toujours », sans lecture préalable', () => {
    const e = new ExecuteurDeDoublure();
    executerLesEtapes([{ titre: 'mise à jour', toujours: true, lire: ['lire'], creer: ['ecrire'] }], { executeur: e });
    assert.deepEqual(e.lignes(), ['ecrire']);
  });

  it('verse une valeur par l\'entrée standard, jamais en argument', () => {
    const e = new ExecuteurDeDoublure();
    executerLesEtapes([{ titre: 's', creer: ['az', 'keyvault', 'secret', 'set'], entree: () => 'tres-secret' }], { executeur: e });
    assert.equal(e.appels[0].entree, 'tres-secret');
    assert.ok(!e.lignes().join(' ').includes('tres-secret'));
  });

  it('verse un secret produit par Entra au coffre, sans le retenir ni le journaliser', () => {
    const e = new ExecuteurDeDoublure((argv) => (argv[0] === 'reset' ? { sortie: 'mot-de-passe-client\n' } : {}));
    const journal = [];
    const valeurs = executerLesEtapes([{ titre: 'secret client', creer: ['reset'], versLeCoffre: ['kv', 'set'] }], { executeur: e, journal: (l) => journal.push(l) });
    assert.deepEqual(e.appels[1], { argv: ['kv', 'set'], entree: 'mot-de-passe-client' });
    assert.deepEqual(valeurs, {});
    assert.ok(!journal.join('').includes('mot-de-passe-client'));
  });

  it('dit l\'échec du dépôt au coffre', () => {
    const e = new ExecuteurDeDoublure((argv) => (argv[0] === 'kv' ? { code: 1 } : { sortie: 'x' }));
    assert.throws(() => executerLesEtapes([{ titre: 'secret client', creer: ['reset'], versLeCoffre: ['kv'] }], { executeur: e }), /dépôt au coffre en échec \(code 1\)/);
  });

  it('en simulation : affiche lectures et créations, valeurs remplacées par <nom>', () => {
    const lignes = [];
    const journal = [];
    const valeurs = executerLesEtapes([APPLICATION, PRINCIPAL], {
      executeur: new ExecuteurDeSimulation({ ecrire: (l) => lignes.push(l) }), simulation: true, journal: (l) => journal.push(l),
    });
    assert.deepEqual(valeurs, { appli: '<appli>' });
    assert.deepEqual(lignes, ['[simulation] az ad app list', '[simulation] az ad app create', '[simulation] az ad sp show --id <appli>', '[simulation] az ad sp create --id <appli>']);
    assert.deepEqual(journal, ['serait fait : application', 'serait fait : principal']);
  });

  it('accepte une étape sans lecture ni capture', () => {
    assert.deepEqual(executerLesEtapes([{ titre: 't', creer: ['x'] }], { executeur: new ExecuteurDeDoublure() }), {});
  });
});
