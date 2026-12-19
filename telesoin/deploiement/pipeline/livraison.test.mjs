import assert from 'node:assert/strict';
import { describe, it } from 'node:test';
import { execFileSync } from 'node:child_process';
import { existsSync, mkdtempSync, rmSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';

import { COMMANDES, ErreurDUsage, FICHIERS_DU_PAQUET_OVH, SIGNATAIRES_PAR_DEFAUT, commandeDuPaquetOvh, environnementAttendu, executerLaCommande } from './livraison.mjs';
import { Palier } from './paliers.mjs';
import { CommandesOvh } from './ovh.mjs';
import { TYPE_DE_PREDICAT } from './promotion.mjs';
import { ExecuteurDeDoublure, enveloppe, manifeste, reponse } from './essais/doublures.mjs';

const M = manifeste('1.2.3');
const SIGNATAIRE = 'moi@vina namespaces="git" ssh-ed25519 AAAA\n';

function dependances({ env = {}, fichiers = {}, repondre, obtenir } = {}) {
  const sorties = [];
  const erreurs = [];
  const ecrits = {};
  const executeur = new ExecuteurDeDoublure(repondre);
  return {
    sorties, erreurs, ecrits, executeur, env,
    lireFichier: (f) => {
      if (f in fichiers) return fichiers[f];
      throw new Error(`fichier absent : ${f}`);
    },
    lireOctets: () => Buffer.from('paquet'),
    ecrireFichier: (f, contenu) => { ecrits[f] = contenu; },
    dossierTemporaire: () => '/tmp/essai',
    sortie: (l) => sorties.push(l),
    erreur: (l) => erreurs.push(l),
    obtenir: obtenir ?? (async (adresse) => {
      if (adresse.endsWith('/connexion')) return reponse(200, '<ts-racine>');
      if (adresse.endsWith('configuration.json')) return reponse(200, JSON.stringify({ version: '1.2.3', environnement: 'recette' }));
      return reponse(401);
    }),
    attendre: async () => {},
    maintenant: () => '2026-11-28T12:00:00.000Z',
    horodatage: () => '20261128120000',
    aleatoire: (n) => Buffer.alloc(n, 7),
    reglagesDeVerification: { essais: 1 },
    reglagesOvh: { essaisDeSante: 1, pauseMs: 1 },
  };
}

const FICHIERS = { '/m.json': M.enJson(), [SIGNATAIRES_PAR_DEFAUT]: SIGNATAIRE, '/s-vide': '# rien\n' };

function preuvesPour(palier) {
  return (argv) => {
    if (argv[0] !== 'cosign') return {};
    const image = M.images.find((i) => i.reference === argv.at(-1));
    return { sortie: enveloppe({ palier, version: '1.2.3', resultat: 'reussi' }, [image.empreinte], TYPE_DE_PREDICAT) };
  };
}

describe('executerLaCommande', () => {
  it('refuse une commande inconnue en nommant les commandes', async () => {
    await assert.rejects(executerLaCommande(['detruire'], dependances()), (e) => e instanceof ErreurDUsage && /promouvoir, deployer/.test(e.message));
    await assert.rejects(executerLaCommande([], dependances()), /commande inconnue «  »/);
  });

  it('refuse une option inconnue ou manquante', async () => {
    await assert.rejects(executerLaCommande(['version', '--reference', 'x', '--forcer'], dependances()), ErreurDUsage);
    await assert.rejects(executerLaCommande(['version', '--reference', 'refs/heads/develop'], dependances()), /option\(s\) requise\(s\) : --commit/);
  });

  it('version : écrit la version de la référence', async () => {
    const d = dependances();
    assert.equal(await executerLaCommande(['version', '--reference', 'refs/tags/v2.0.1', '--commit', 'abcdef1'], d), 0);
    assert.deepEqual(d.sorties, ['2.0.1']);
  });

  it('verifier-palier : décrit le palier, refuse une cible inconnue', async () => {
    const d = dependances();
    await executerLaCommande(['verifier-palier', '--palier', 'preprod', '--cible', 'ovh'], d);
    assert.deepEqual(JSON.parse(d.sorties[0]), { palier: 'preprod', cible: 'ovh', environnement: 'recette', exigeApprobation: true });
    await assert.rejects(executerLaCommande(['verifier-palier', '--palier', 'preprod', '--cible', 'gcp'], d), /cible inconnue/);
  });
});

describe('parametres', () => {
  it('écrit les sorties de l\'orchestrateur', async () => {
    const d = dependances();
    await executerLaCommande(['parametres', '--evenement', 'poussee', '--reference', 'refs/heads/main', '--commit', 'abcdef1234', '--format', 'github',
      '--cible-par-defaut', 'ovh', '--depot', 'Vina/Soins-Virtuel'], d);
    assert.deepEqual(d.sorties, ['version=0.0.0-main.abcdef1234', 'cible=ovh', 'registre=ghcr.io/vina/soins-virtuel', 'construire=true', 'dev=true', 'preprod=true', 'prod=false']);
  });
});

describe('promouvoir', () => {
  const avec = (palier, reference, extra = {}) => ['promouvoir', '--palier', palier, '--reference', reference, '--manifeste', '/m.json', ...Object.entries(extra).flat()];

  it('admet dev sans lire d\'attestation', async () => {
    const d = dependances({ fichiers: FICHIERS });
    assert.equal(await executerLaCommande(avec('dev', 'refs/heads/develop'), d), 0);
    assert.equal(d.executeur.appels.length, 0);
    assert.match(d.sorties[0], /promotion admise : version 1\.2\.3 au palier dev/);
  });

  it('admet preprod sur preuve cosign de dev, vérifiée contre l\'identité du gabarit', async () => {
    const env = { TELESOIN_COSIGN_IDENTITE: '^https://github.com/o/r/', TELESOIN_COSIGN_EMETTEUR: 'https://token.actions.githubusercontent.com' };
    const d = dependances({ env, fichiers: FICHIERS, repondre: preuvesPour('dev') });
    assert.equal(await executerLaCommande(avec('preprod', 'refs/heads/main'), d), 0);
    assert.equal(d.executeur.appels.length, 4);
    assert.ok(d.executeur.appels.every((a) => a.argv.includes('--certificate-identity-regexp')));
  });

  it('refuse preprod quand cosign ne trouve aucune attestation, en nommant chaque image', async () => {
    const d = dependances({ env: { TELESOIN_COSIGN_CLE: 'azurekms://kv/cle' }, fichiers: FICHIERS, repondre: () => ({ code: 1 }) });
    assert.equal(await executerLaCommande(avec('preprod', 'refs/heads/main'), d), 1);
    assert.equal(d.erreurs.length, 4);
    assert.match(d.erreurs[0], /^promotion refusée : api .* n'a pas franchi le palier dev/);
  });

  it('production : vérifie l\'étiquette signée (git verify-tag) et la preuve de preprod, par la clé publique', async () => {
    const d = dependances({ env: { TELESOIN_COSIGN_CLE: 'azurekms://kv/cle', TELESOIN_COSIGN_CLE_PUBLIQUE: '/cle.pub' }, fichiers: FICHIERS, repondre: preuvesPour('preprod') });
    assert.equal(await executerLaCommande(avec('prod', 'refs/tags/v1.2.3'), d), 0);
    assert.ok(d.executeur.appels.filter((a) => a.argv[0] === 'cosign').every((a) => a.argv.includes('/cle.pub')));
    assert.ok(d.executeur.lignes().includes(`git -c gpg.format=ssh -c gpg.ssh.allowedSignersFile=${SIGNATAIRES_PAR_DEFAUT} verify-tag v1.2.3`));
  });

  it('production refusée : signature invalide', async () => {
    const repondre = (argv) => (argv[0] === 'git' ? { code: 1 } : preuvesPour('preprod')(argv));
    const d = dependances({ env: { TELESOIN_COSIGN_CLE: 'k' }, fichiers: FICHIERS, repondre });
    assert.equal(await executerLaCommande(avec('prod', 'refs/tags/v1.2.3'), d), 1);
    assert.match(d.erreurs[0], /étiquette de version signée/);
  });

  it('production refusée sans aucun signataire autorisé, sans même appeler git', async () => {
    const d = dependances({ env: { TELESOIN_COSIGN_CLE: 'k' }, fichiers: FICHIERS, repondre: preuvesPour('preprod') });
    assert.equal(await executerLaCommande(avec('prod', 'refs/tags/v1.2.3', { '--signataires': '/s-vide' }), d), 1);
    assert.match(d.erreurs[0], /aucun signataire autorisé dans \/s-vide/);
    assert.ok(!d.executeur.lignes().some((l) => l.startsWith('git')));
  });
});

const ENV_AZURE = { TELESOIN_VALEURS_ABONNEMENT: '/v.yaml', TELESOIN_AKS_GROUPE: 'rg', TELESOIN_AKS_NOM: 'aks' };
const ENV_OVH = { TELESOIN_OVH_HOTE: 'vps.exemple', TELESOIN_OVH_UTILISATEUR: 'deploiement', TELESOIN_OVH_CLE: '/cle', TELESOIN_OVH_KNOWN_HOSTS: '/kh' };

describe('deployer', () => {
  const deployer = (palier, cible) => ['deployer', '--palier', palier, '--cible', cible, '--manifeste', '/m.json', '--adresse', 'https://preprod.telesoin.exemple'];

  it('Azure : helm puis vérification publique de la version et de l\'environnement du palier', async () => {
    const d = dependances({ env: ENV_AZURE, fichiers: FICHIERS });
    assert.equal(await executerLaCommande(deployer('preprod', 'azure'), d), 0);
    assert.ok(d.executeur.lignes().some((l) => l.startsWith('helm upgrade --install telesoin')));
    assert.match(d.sorties[0], /déploiement réussi : version 1\.2\.3, palier preprod, cible azure/);
  });

  it('Azure : exige les variables de la cible', async () => {
    await assert.rejects(executerLaCommande(deployer('preprod', 'azure'), dependances({ fichiers: FICHIERS })), /TELESOIN_VALEURS_ABONNEMENT/);
  });

  it('OVH : SSH épinglé, paquet de composition par git archive, disposition du palier par défaut', async () => {
    const repondre = (argv) => (argv.at(-1).includes('docker inspect') ? { sortie: 'healthy' } : {});
    const d = dependances({ env: ENV_OVH, fichiers: FICHIERS, repondre });
    assert.equal(await executerLaCommande(deployer('preprod', 'ovh'), d), 0);
    const archive = d.executeur.appels[0].argv;
    assert.deepEqual(archive.slice(0, 2), ['git', '-C']);
    assert.deepEqual(archive.slice(-FICHIERS_DU_PAQUET_OVH.length), FICHIERS_DU_PAQUET_OVH.map((f) => `:(top)${f}`));
    assert.ok(archive.includes('--prefix=livraison/'), 'un dossier de tête, celui qu\'ôte --strip-components=1');
    const distant = d.executeur.appels.slice(1);
    assert.ok(distant.every((a) => a.argv[0] === 'ssh' && a.argv.includes('StrictHostKeyChecking=yes') && a.argv.includes('UserKnownHostsFile=/kh')));
    assert.ok(distant.some((a) => a.argv.at(-1).startsWith('test -f telesoin-preprod/.env')));
    assert.ok(distant.some((a) => a.argv.at(-1).includes('docker exec vina_nginx nginx -t')));
    assert.ok(!distant.some((a) => a.argv.at(-1).startsWith('docker login')), 'sans jeton : aucun login');
  });

  it('OVH : réglages de l\'environnement (racine, projet, relais, port, registre privé)', async () => {
    const env = { ...ENV_OVH, TELESOIN_OVH_RACINE: 'livraisons/dev', TELESOIN_OVH_PROJET: 'tdev', TELESOIN_OVH_NGINX: '', TELESOIN_OVH_PORT: '2222',
      TELESOIN_REGISTRE_UTILISATEUR: 'vina', TELESOIN_REGISTRE_JETON: 'jeton' };
    const repondre = (argv) => (argv.at(-1).includes('docker inspect') ? { sortie: 'healthy' } : {});
    const d = dependances({ env, fichiers: FICHIERS, repondre });
    assert.equal(await executerLaCommande(deployer('dev', 'ovh').map((a) => (a === 'https://preprod.telesoin.exemple' ? 'https://dev.telesoin.exemple' : a)), d), 1, 'environnement servi « recette » ≠ developpement');
    const distant = d.executeur.appels.slice(1).map((a) => a.argv.at(-1));
    assert.ok(distant.some((c) => c.startsWith('test -f livraisons/dev/.env')));
    assert.ok(distant.some((c) => c.includes('-p tdev ')));
    assert.ok(!distant.some((c) => c.includes('nginx')));
    assert.ok(d.executeur.appels[1].argv.includes('2222'));
    assert.equal(d.executeur.appels.find((a) => a.argv.at(-1).startsWith('docker login acrtelesoin.azurecr.io -u vina')).entree, 'jeton');
    assert.match(d.erreurs.join('\n'), /issue : impossible/, 'premier déploiement : aucun retour possible');
  });

  it('OVH : la démonstration du palier dev peut déclarer un autre environnement, jamais preprod ni prod', async () => {
    const repondre = (argv) => (argv.at(-1).includes('docker inspect') ? { sortie: 'healthy' } : {});
    const d = dependances({ env: { ...ENV_OVH, TELESOIN_ENVIRONNEMENT_SERVI: 'recette' }, fichiers: FICHIERS, repondre });
    assert.equal(await executerLaCommande(deployer('dev', 'ovh'), d), 0, 'servi « recette », attendu « recette »');
    assert.equal(environnementAttendu(Palier.depuis('dev'), {}), 'developpement');
    assert.equal(environnementAttendu(Palier.depuis('dev'), { TELESOIN_ENVIRONNEMENT_SERVI: '' }), 'developpement');
    assert.throws(() => environnementAttendu(Palier.depuis('preprod'), { TELESOIN_ENVIRONNEMENT_SERVI: 'production' }), /qu'au palier dev, pas au palier preprod/);
    await assert.rejects(executerLaCommande(deployer('preprod', 'ovh'), dependances({ env: { ...ENV_OVH, TELESOIN_ENVIRONNEMENT_SERVI: 'recette' }, fichiers: FICHIERS })), /TELESOIN_ENVIRONNEMENT_SERVI/);
  });

  it('OVH : jeton du registre sans utilisateur refusé', async () => {
    const d = dependances({ env: { ...ENV_OVH, TELESOIN_REGISTRE_JETON: 'j' }, fichiers: FICHIERS });
    await assert.rejects(executerLaCommande(deployer('dev', 'ovh'), d), /TELESOIN_REGISTRE_UTILISATEUR/);
  });

  it('OVH : le paquet réel, extrait par la commande même de l\'hôte, pose la composition à la racine de la livraison', () => {
    // Livraison du 2026-12-07 : extrait sur l'hôte, le paquet n'avait plus de docker-compose.yml. Essai sur le vrai git.
    const dossier = mkdtempSync(join(tmpdir(), 'paquet-ovh-'));
    try {
      const fichier = join(dossier, 'paquet.tar.gz');
      const [programme, ...argv] = commandeDuPaquetOvh(fichier);
      execFileSync(programme, argv);
      const extraction = new CommandesOvh({ racine: 'hote', projet: 'telesoin' }).depotDuPaquet('v1');
      execFileSync('sh', ['-c', `cd "${dossier}" && ${extraction} < "${fichier}"`]);
      const livraison = join(dossier, 'hote/versions/v1');
      for (const chemin of ['docker-compose.yml', 'deploiement/ovh/docker-compose.production.yml',
        'deploiement/ovh/docker-compose.livraison.yml', 'media/livekit.yaml', 'outils']) {
        assert.ok(existsSync(join(livraison, chemin)), `${chemin} absent de la livraison extraite`);
      }
    } finally {
      rmSync(dossier, { recursive: true, force: true });
    }
  });

  it('OVH : git archive en échec', async () => {
    const d = dependances({ env: ENV_OVH, fichiers: FICHIERS, repondre: (argv) => (argv[0] === 'git' ? { code: 128, erreur: 'pas un dépôt' } : {}) });
    await assert.rejects(executerLaCommande(deployer('dev', 'ovh'), d), /git archive en échec pas un dépôt/);
  });
});

describe('attester', () => {
  const attester = ['attester', '--palier', 'dev', '--cible', 'ovh', '--manifeste', '/m.json', '--execution', 'https://ci/1'];

  it('écrit le prédicat du palier et l\'attache à chaque image (sans clé : identité OIDC de l\'orchestrateur)', async () => {
    const d = dependances({ fichiers: FICHIERS });
    assert.equal(await executerLaCommande(attester, d), 0);
    assert.deepEqual(JSON.parse(d.ecrits['/tmp/essai/predicat.json']),
      { palier: 'dev', version: '1.2.3', cible: 'ovh', resultat: 'reussi', execution: 'https://ci/1', horodatage: '2026-11-28T12:00:00.000Z' });
    assert.equal(d.executeur.appels.length, 4);
    assert.ok(d.executeur.appels.every((a) => a.argv.slice(0, 3).join(' ') === 'cosign attest --yes' && !a.argv.includes('--key')));
  });

  it('signe avec la clé du Key Vault si elle est donnée, et dit chaque échec', async () => {
    const d = dependances({ env: { TELESOIN_COSIGN_CLE: 'azurekms://kv/cle' }, fichiers: FICHIERS, repondre: (argv) => ({ code: argv.at(-1).includes('telesoin-ui') ? 1 : 0 }) });
    assert.equal(await executerLaCommande(attester.slice(0, 7), d), 1);
    assert.ok(d.executeur.appels[0].argv.includes('azurekms://kv/cle'));
    assert.deepEqual(d.erreurs, ['attestation du palier dev en échec pour ui']);
    assert.equal(JSON.parse(d.ecrits['/tmp/essai/predicat.json']).execution, '');
  });
});

describe('verifier-apres-deploiement', () => {
  const verifier = (environnement) => ['verifier-apres-deploiement', '--adresse', 'https://x.exemple', '--version', '1.2.3', '--environnement', environnement];

  it('réussit et échoue selon ce que sert l\'adresse publique', async () => {
    const d = dependances();
    assert.equal(await executerLaCommande(verifier('recette'), d), 0);
    assert.equal(await executerLaCommande(verifier('production'), d), 1);
    assert.match(d.erreurs.at(-1), /vérification en échec : environnement servi « recette »/);
  });
});

describe('configurer-entra et amorcer-les-secrets', () => {
  const CONFIGURATION = JSON.stringify({
    palier: 'dev', locataire: 't', abonnement: 's', groupeDeRessources: 'rg', keyVault: 'kv-dev',
    aks: { nom: 'aks', emetteurOidc: 'https://oidc/' }, hotePublic: 'dev.exemple', orchestrateur: { github: { depot: 'o/r' } },
  });

  it('simule la configuration d\'Entra sans rien exécuter, puis dit quoi reporter', async () => {
    const d = dependances({ fichiers: { '/c.json': CONFIGURATION } });
    assert.equal(await executerLaCommande(['configurer-entra', '--configuration', '/c.json', '--simulation'], d), 0);
    assert.equal(d.executeur.appels.length, 0, 'l\'exécuteur réel n\'est pas touché');
    assert.ok(d.sorties.some((l) => l.startsWith('[simulation] az ad app create --display-name telesoin-livraison-dev')));
    assert.match(d.sorties.at(-1), /identites\.\{api,migration,services\}\.clientId/);
  });

  it('exécute réellement par l\'exécuteur du processus hors simulation', async () => {
    const d = dependances({ fichiers: { '/c.json': CONFIGURATION }, repondre: () => ({ sortie: 'present' }) });
    await executerLaCommande(['configurer-entra', '--configuration', '/c.json', '--rotation-oidc'], d);
    assert.ok(d.executeur.appels.length > 0);
    assert.match(d.sorties[0], /AZURE_CLIENT_ID=present/);
  });

  it('amorce les secrets en simulation, valeurs jamais affichées', async () => {
    const d = dependances();
    assert.equal(await executerLaCommande(['amorcer-les-secrets', '--key-vault', 'kv-telesoin-dev', '--simulation'], d), 0);
    assert.ok(d.sorties.some((l) => l.includes('az keyvault secret set --vault-name kv-telesoin-dev --name telesoin-media-secret')));
    assert.ok(!d.sorties.join('').includes('0707070707'), 'aucune valeur tirée affichée');
  });

  it('tourne les secrets nommés, et refuse ceux de la base', async () => {
    const d = dependances({ repondre: () => ({ sortie: 'present' }) });
    await executerLaCommande(['amorcer-les-secrets', '--key-vault', 'kv-x', '--rotation', 'telesoin-media-secret, telesoin-supervision-jeton'], d);
    assert.equal(d.executeur.appels.filter((a) => a.argv[3] === 'set').length, 2);
    assert.match(d.sorties.at(-1), /rollout restart/);
    await assert.rejects(executerLaCommande(['amorcer-les-secrets', '--key-vault', 'kv-x', '--rotation', 'telesoin-bd-execution-motdepasse'], d), /rotation refusée/);
  });

  it('déclare chaque commande au registre', () => {
    assert.deepEqual(Object.keys(COMMANDES), ['parametres', 'version', 'verifier-palier', 'promouvoir', 'deployer', 'attester', 'verifier-apres-deploiement', 'configurer-entra', 'amorcer-les-secrets', 'grappe-azure']);
  });
});

describe('grappe-azure', () => {
  const SORTIES = JSON.stringify({ TELESOIN_AKS_GROUPE: { value: 'rg-telesoin-test' }, TELESOIN_AKS_NOM: { value: 'aks-telesoin-test' } });

  it('écrit les variables de la grappe au format de l\'orchestrateur, depuis « terraform output -json »', async () => {
    const d = dependances({ fichiers: { '/sorties.json': SORTIES } });
    assert.equal(await executerLaCommande(['grappe-azure', '--sorties', '/sorties.json', '--format', 'github'], d), 0);
    assert.deepEqual(d.sorties, ['TELESOIN_AKS_GROUPE=rg-telesoin-test', 'TELESOIN_AKS_NOM=aks-telesoin-test']);
    const a = dependances({ fichiers: { '/sorties.json': SORTIES } });
    await executerLaCommande(['grappe-azure', '--sorties', '/sorties.json', '--format', 'azure-devops'], a);
    assert.match(a.sorties[0], /^##vso\[task\.setvariable variable=TELESOIN_AKS_GROUPE;isOutput=true\]rg-telesoin-test$/);
  });

  it('refuse des sorties sans grappe', async () => {
    const d = dependances({ fichiers: { '/vide.json': '{}' } });
    await assert.rejects(executerLaCommande(['grappe-azure', '--sorties', '/vide.json', '--format', 'github'], d), /TELESOIN_AKS_GROUPE/);
  });
});
