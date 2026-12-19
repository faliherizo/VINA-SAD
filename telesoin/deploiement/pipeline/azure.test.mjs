import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { Palier } from './paliers.mjs';
import { ACTIONS } from './retour-arriere.mjs';
import { COMMANDE_DE_RETOUR, argumentsDesImages, commandeHelm, commandesDAcces, deployerSurAzure, variablesDeLaGrappe } from './azure.mjs';
import { ExecuteurDeDoublure, manifeste } from './essais/doublures.mjs';

const M = manifeste('1.2.3');
const DEMANDE = { palier: Palier.depuis('preprod'), manifeste: M, chart: '/c', valeursAbonnement: '/hors-depot/preprod.yaml', aks: { groupe: 'rg-telesoin-preprod', nom: 'aks-telesoin-preprod' } };

describe('commandeHelm', () => {
  it('installe ou met à niveau atomiquement, valeurs du palier puis de l\'abonnement, images par empreinte', () => {
    const argv = commandeHelm(DEMANDE);
    assert.deepEqual(argv.slice(0, 14), ['helm', 'upgrade', '--install', 'telesoin', '/c', '--namespace', 'telesoin', '--atomic', '--wait', '--timeout', '20m', '--history-max', '10', '-f']);
    assert.deepEqual(argv.slice(14, 17), ['/c/values-preprod.yaml', '-f', '/hors-depot/preprod.yaml']);
    assert.ok(argv.includes(`images.api.empreinte=${M.image('api').empreinte}`));
    assert.ok(argv.includes(`images.outillageBase.empreinte=${M.image('base').empreinte}`));
    assert.ok(argv.includes('images.registre=acrtelesoin.azurecr.io'));
    assert.ok(argv.includes('version=1.2.3'));
    assert.ok(!argv.some((a) => a.includes(':1.2.3')), 'aucune image par étiquette');
  });

  it('prend values-production.yaml pour la production', () => {
    assert.ok(commandeHelm({ ...DEMANDE, palier: Palier.depuis('prod') }).includes('/c/values-production.yaml'));
  });

  it('refuse sans valeurs de l\'abonnement', () => {
    assert.throws(() => commandeHelm({ ...DEMANDE, valeursAbonnement: '' }), /TELESOIN_VALEURS_ABONNEMENT/);
  });

  it('ne passe pas l\'image d\'outillage OVH au chart', () => {
    assert.equal(argumentsDesImages(M).filter((a) => a.startsWith('images.')).length, 7);
  });
});

describe('commandesDAcces', () => {
  it('lit les accès de la grappe puis convertit pour Entra ID', () => {
    assert.deepEqual(commandesDAcces(DEMANDE.aks), [
      ['az', 'aks', 'get-credentials', '--resource-group', 'rg-telesoin-preprod', '--name', 'aks-telesoin-preprod', '--overwrite-existing'],
      ['kubelogin', 'convert-kubeconfig', '--login', 'azurecli'],
    ]);
  });

  it('refuse un nom absent ou piégé', () => {
    assert.throws(() => commandesDAcces({ groupe: 'rg', nom: '' }), /TELESOIN_AKS_NOM/);
    assert.throws(() => commandesDAcces({ groupe: 'rg;rm', nom: 'a' }), /TELESOIN_AKS_GROUPE/);
    assert.throws(() => commandesDAcces({}), /requis/);
  });
});

describe('variablesDeLaGrappe', () => {
  it('reprend les sorties Terraform du palier sous les noms que lit la chaîne', () => {
    const sorties = { TELESOIN_AKS_GROUPE: { value: 'rg-telesoin-production' }, TELESOIN_AKS_NOM: { value: 'aks-telesoin-production' }, autre: { value: 1 } };
    assert.deepEqual(variablesDeLaGrappe(sorties), { TELESOIN_AKS_GROUPE: 'rg-telesoin-production', TELESOIN_AKS_NOM: 'aks-telesoin-production' });
  });

  it('refuse des sorties absentes ou piégées', () => {
    assert.throws(() => variablesDeLaGrappe({}), /TELESOIN_AKS_GROUPE/);
    assert.throws(() => variablesDeLaGrappe(undefined), /requis/);
    assert.throws(() => variablesDeLaGrappe({ TELESOIN_AKS_GROUPE: { value: 'rg;rm -rf' }, TELESOIN_AKS_NOM: { value: 'a' } }), /requis/);
  });
});

function executeur({ helm = 0, etat = 0, retour = 0, acces = 0 } = {}) {
  return new ExecuteurDeDoublure((argv) => {
    if (argv[0] === 'az' || argv[0] === 'kubelogin') return { code: acces, erreur: 'refus\n' };
    if (argv[1] === 'status') return { code: etat };
    if (argv[1] === 'upgrade') return { code: helm };
    if (argv[1] === 'rollback') return { code: retour };
    return {};
  });
}

describe('deployerSurAzure', () => {
  it('réussit : helm vert et vérification publique passée', async () => {
    const e = executeur();
    const journal = [];
    const r = await deployerSurAzure(DEMANDE, { executeur: e, verifier: async () => [], journal: (l) => journal.push(l) });
    assert.deepEqual(r, { reussi: true, action: ACTIONS.AUCUNE, motifs: [] });
    assert.deepEqual(e.appels.map((a) => a.argv[1]), ['aks', 'convert-kubeconfig', 'status', 'upgrade']);
    assert.match(journal[0], /palier preprod, version 1\.2\.3/);
  });

  it('revient en arrière (helm rollback) quand l\'essai de fumée échoue', async () => {
    const e = executeur();
    const r = await deployerSurAzure(DEMANDE, { executeur: e, verifier: async () => ['version servie « 1.2.2 »'] });
    assert.deepEqual(r, { reussi: false, action: ACTIONS.RETOUR_ARRIERE, motifs: ['version servie « 1.2.2 »'] });
    assert.deepEqual(e.appels.at(-1).argv, COMMANDE_DE_RETOUR);
  });

  it('dit l\'échec du retour arrière lui-même', async () => {
    const r = await deployerSurAzure(DEMANDE, { executeur: executeur({ retour: 1 }), verifier: async () => ['x'] });
    assert.equal(r.action, 'retour-arriere-en-echec');
  });

  it('ne double pas le retour arrière quand helm --atomic l\'a déjà fait, et ne vérifie pas', async () => {
    const e = executeur({ helm: 1 });
    let verifie = false;
    const r = await deployerSurAzure(DEMANDE, { executeur: e, verifier: async () => { verifie = true; return []; } });
    assert.deepEqual(r, { reussi: false, action: ACTIONS.DEJA_FAIT, motifs: ['la mise en place a échoué'] });
    assert.ok(!verifie);
    assert.ok(!e.appels.some((a) => a.argv[1] === 'rollback'));
  });

  it('premier déploiement en échec : aucun retour possible, et il le dit', async () => {
    const r = await deployerSurAzure(DEMANDE, { executeur: executeur({ etat: 1 }), verifier: async () => ['x'] });
    assert.equal(r.action, ACTIONS.IMPOSSIBLE);
  });

  it('s\'arrête net si l\'accès à la grappe est refusé', async () => {
    await assert.rejects(deployerSurAzure(DEMANDE, { executeur: executeur({ acces: 1 }), verifier: async () => [] }), /az aks get-credentials : échec \(code 1\) refus/);
  });
});
