import assert from 'node:assert/strict';
import { spawnSync } from 'node:child_process';
import { chmodSync, mkdirSync, mkdtempSync, readFileSync, rmSync, writeFileSync } from 'node:fs';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { after, describe, it } from 'node:test';
import { ACTIONS } from './retour-arriere.mjs';
import { CommandesOvh, DeploiementOvh, argumentsSsh, contenuDeLaLivraison } from './ovh.mjs';
import { manifeste } from './essais/doublures.mjs';

const M = manifeste('1.2.3', 'ghcr.io/vina/soins-virtuel');
const HOTE = { racine: 'telesoin-dev', projet: 'telesoin-dev', nginx: 'vina_nginx' };
const DEMANDE = { manifeste: M, horodatage: '20261128120000', paquet: Buffer.from('tar'), hote: HOTE, registre: null };

// Hôte simulé : chaque commande distante reçoit la réponse de la première règle qui la reconnaît.
function hote(regles = {}) {
  const appels = [];
  const distant = (commande, options) => {
    appels.push({ commande, ...options });
    for (const [motif, reponse] of Object.entries(regles)) {
      if (commande.includes(motif)) return { code: 0, sortie: '', erreur: '', ...(typeof reponse === 'function' ? reponse(commande) : reponse) };
    }
    if (commande.includes('docker inspect')) return { code: 0, sortie: 'healthy\n', erreur: '' };
    if (commande.includes('readlink')) return { code: 0, sortie: 'versions/1.2.2-20261101000000\n', erreur: '' };
    return { code: 0, sortie: '', erreur: '' };
  };
  return { distant, appels, commandes: () => appels.map((a) => a.commande) };
}

function deploiement(h, options = {}) {
  return new DeploiementOvh({ distant: h.distant, attendre: async () => {}, essaisDeSante: 3, pauseMs: 1, ...options });
}

describe('CommandesOvh', () => {
  const c = new CommandesOvh(HOTE);

  it('compose le projet du palier avec les deux fichiers d\'environnement et les trois surcharges', () => {
    assert.equal(c.compose(), 'docker compose -p telesoin-dev --project-directory telesoin-dev/courante --env-file telesoin-dev/.env '
      + '--env-file telesoin-dev/.env.livraison -f telesoin-dev/courante/docker-compose.yml -f telesoin-dev/courante/deploiement/ovh/docker-compose.production.yml '
      + '-f telesoin-dev/courante/deploiement/ovh/docker-compose.livraison.yml '
      + '$(test -f telesoin-dev/surcharge.yml && echo "-f telesoin-dev/surcharge.yml") --profile auto-heberge');
  });

  it('reprend la composition propre à l\'hôte quand elle existe, et l\'ignore sinon', () => {
    const dossier = mkdtempSync(join(tmpdir(), 'surcharge-'));
    try {
      mkdirSync(join(dossier, 'telesoin-dev'));
      const jouee = () => spawnSync('sh', ['-c', `docker() { echo "$#:$*"; }; ${c.demarrage()}`],
        { cwd: dossier, encoding: 'utf8' }).stdout.trim();
      const sans = jouee();
      assert.ok(!sans.includes('surcharge.yml'));
      writeFileSync(join(dossier, 'telesoin-dev', 'surcharge.yml'), 'services: {}\n');
      const avec = jouee();
      assert.match(avec, /livraison\.yml -f telesoin-dev\/surcharge\.yml --profile/);
      assert.equal(Number.parseInt(avec, 10), Number.parseInt(sans, 10) + 2);
    } finally {
      rmSync(dossier, { recursive: true, force: true });
    }
  });

  it('démarre sans construire, et ne supprime jamais un volume (le coffre de clés y vit)', () => {
    const toutes = [c.preparation(), c.depotDuPaquet('v'), c.tirage(M), c.versionPrecedente(), c.sauvegarde('f.dump'), c.memoriserLaVersionCourante(),
      c.activation('v'), c.retablissement(), c.demarrage(), c.etat('api'), c.rechargementDuRelais(), c.menage(), c.connexionAuRegistre('ghcr.io', 'u'), c.deconnexion('ghcr.io')];
    assert.match(c.demarrage(), /up -d --no-build --remove-orphans$/);
    for (const commande of toutes) {
      assert.doesNotMatch(commande, /\bdown\b|volume rm|volume prune|system prune|\s-v(\s|$)/, commande);
    }
  });

  it('sauvegarde la base par pg_dump seulement si elle tourne, et vérifie que le vidage n\'est pas vide', () => {
    assert.equal(c.sauvegarde('avant.dump'), 'conteneur="$(docker ps -q --filter label=com.docker.compose.project=telesoin-dev --filter label=com.docker.compose.service=base)"; '
      + 'if [ -n "$conteneur" ]; then docker exec "$conteneur" sh -c \'pg_dump -U "$POSTGRES_USER" -d "$POSTGRES_DB" -Fc\' > telesoin-dev/sauvegardes/avant.dump '
      + '&& test -s telesoin-dev/sauvegardes/avant.dump; fi');
  });

  it('tire les images par empreinte, recharge le relais après contrôle de sa configuration', () => {
    assert.equal(c.tirage(M).split(' && ').length, 4);
    assert.ok(c.tirage(M).split(' && ').every((t) => /^docker pull ghcr\.io\/vina\/soins-virtuel\/telesoin-[a-z]+@sha256:/.test(t)));
    assert.equal(c.rechargementDuRelais(), 'docker exec vina_nginx nginx -t && docker exec vina_nginx nginx -s reload');
    assert.equal(new CommandesOvh({ ...HOTE, nginx: '' }).rechargementDuRelais(), '');
  });

  it('refuse toute valeur qui pourrait sortir de la commande prévue', () => {
    assert.throws(() => new CommandesOvh({ ...HOTE, racine: '../etc' }), /racine invalide/);
    assert.throws(() => new CommandesOvh({ ...HOTE, racine: 'a;rm' }), /racine invalide/);
    assert.throws(() => new CommandesOvh({ ...HOTE, projet: 'Telesoin' }), /nom de projet Compose invalide/);
    assert.throws(() => new CommandesOvh({ ...HOTE, nginx: 'x y' }), /conteneur nginx invalide/);
    assert.throws(() => c.connexionAuRegistre('ghcr.io/x', 'u'), /registre invalide/);
    assert.throws(() => c.connexionAuRegistre('ghcr.io', 'u;x'), /utilisateur du registre invalide/);
    assert.throws(() => new CommandesOvh({}), /racine invalide «  »/);
  });
});

describe('contenuDeLaLivraison', () => {
  it('ne porte que les images promues et la version — rien de secret', () => {
    assert.deepEqual(contenuDeLaLivraison(M).trim().split('\n').map((l) => l.split('=')[0]),
      ['TELESOIN_IMAGE_API', 'TELESOIN_IMAGE_UI', 'TELESOIN_IMAGE_BASE', 'TELESOIN_IMAGE_OUTILLAGE', 'TELESOIN_VERSION']);
  });
});

describe('DeploiementOvh.deployer', () => {
  it('déploie dans l\'ordre : préparation, paquet, tirage, sauvegarde, activation, démarrage, santé, relais, vérification, ménage', async () => {
    const h = hote();
    const r = await deploiement(h).deployer(DEMANDE, async () => []);
    assert.deepEqual(r, { reussi: true, action: ACTIONS.AUCUNE, motifs: [] });
    const ordre = ['test -f telesoin-dev/.env', 'tar -xzf -', 'docker pull', 'pg_dump', 'readlink telesoin-dev/courante', 'cp telesoin-dev/.env.livraison telesoin-dev/.env.livraison.precedente',
      'cat > telesoin-dev/.env.livraison', 'up -d --no-build', 'docker inspect', 'nginx -t', 'ls -1dt', 'docker rmi'];
    const commandes = h.commandes();
    const rangs = ordre.map((m) => commandes.findIndex((c) => c.includes(m)));
    assert.ok(rangs.every((rang, i) => rang >= 0 && (i === 0 || rang > rangs[i - 1])), rangs.join(','));
    assert.equal(h.appels.find((a) => a.commande.includes('tar -xzf')).entree.toString(), 'tar');
    assert.match(h.appels.find((a) => a.commande.includes('cat >')).entree, /TELESOIN_VERSION=1\.2\.3/);
    assert.ok(commandes.some((c) => c.includes('versions/1.2.3-20261128120000')));
  });

  it('se connecte au registre par l\'entrée standard, et se déconnecte même si le tirage échoue', async () => {
    const h = hote({ 'docker pull': { code: 1, erreur: 'manifest unknown' } });
    const demande = { ...DEMANDE, registre: { adresse: 'ghcr.io', utilisateur: 'vina', jeton: 'jeton-ephemere' } };
    await assert.rejects(deploiement(h).deployer(demande, async () => []), /tirage des images en échec \(code 1\) manifest unknown/);
    const connexion = h.appels.find((a) => a.commande.startsWith('docker login'));
    assert.equal(connexion.entree, 'jeton-ephemere');
    assert.ok(!connexion.commande.includes('jeton-ephemere'), 'jamais dans la commande');
    assert.equal(h.commandes().at(-1), 'docker logout ghcr.io');
  });

  it('se déconnecte du registre après un tirage réussi', async () => {
    const h = hote();
    await deploiement(h).deployer({ ...DEMANDE, registre: { adresse: 'ghcr.io', utilisateur: 'vina', jeton: 'j' } }, async () => []);
    const commandes = h.commandes();
    assert.ok(commandes.indexOf('docker logout ghcr.io') > commandes.findIndex((c) => c.includes('docker pull')));
  });

  it('refuse un palier non préparé (pas de .env sur l\'hôte), avant tout changement', async () => {
    const h = hote({ 'test -f telesoin-dev/.env': { code: 3, erreur: 'palier non préparé' } });
    await assert.rejects(deploiement(h).deployer(DEMANDE, async () => []), /préparation du palier en échec \(code 3\) palier non préparé/);
    assert.equal(h.appels.length, 1);
  });

  it('n\'active rien si la sauvegarde de la base échoue', async () => {
    const h = hote({ pg_dump: { code: 1 } });
    await assert.rejects(deploiement(h).deployer(DEMANDE, async () => []), /sauvegarde de la base \(pg_dump\) en échec/);
    assert.ok(!h.commandes().some((c) => c.includes('up -d')));
  });

  it('premier déploiement par la chaîne : sauvegarde de la base si elle tourne (serveur mis en place à la main), rien à mémoriser, aucun retour possible', async () => {
    const h = hote({ readlink: { code: 1 }, 'docker inspect': { sortie: 'starting' } });
    const r = await deploiement(h).deployer(DEMANDE, async () => []);
    assert.equal(r.action, ACTIONS.IMPOSSIBLE);
    assert.ok(h.commandes().some((c) => c.includes('pg_dump')));
    assert.ok(!h.commandes().some((c) => c.includes('.precedente')));
  });

  it('lien courant vide : traité comme premier déploiement', async () => {
    const h = hote({ readlink: { code: 0, sortie: '  ' } });
    await deploiement(h).deployer(DEMANDE, async () => []);
    assert.ok(!h.commandes().some((c) => c.startsWith('cp ')));
  });

  it('revient à la version précédente quand l\'API ne devient pas saine, sans vérifier ni recharger le relais', async () => {
    let demarrages = 0;
    const h = hote({ 'up -d': () => { demarrages += 1; return {}; }, 'docker inspect': () => ({ sortie: demarrages > 1 ? 'healthy' : 'unhealthy' }) });
    let verifie = false;
    const r = await deploiement(h).deployer(DEMANDE, async () => { verifie = true; return []; });
    assert.deepEqual(r, { reussi: false, action: ACTIONS.RETOUR_ARRIERE, motifs: ['les services ne sont pas devenus sains'] });
    assert.ok(!verifie);
    const commandes = h.commandes();
    const retablissement = commandes.findIndex((c) => c.startsWith('cp telesoin-dev/.env.livraison.precedente'));
    assert.ok(retablissement > 0 && commandes.slice(retablissement).some((c) => c.includes('up -d')));
    assert.match(commandes[retablissement], /ln -sfn "\$\(cat telesoin-dev\/courante\.precedente\)" telesoin-dev\/courante/);
  });

  it('revient en arrière quand l\'essai de fumée échoue, ou quand le relais refuse sa configuration', async () => {
    const fumee = await deploiement(hote()).deployer(DEMANDE, async () => ['version servie « 1.2.2 »']);
    assert.deepEqual([fumee.action, fumee.motifs], [ACTIONS.RETOUR_ARRIERE, ['version servie « 1.2.2 »']]);
    const relais = await deploiement(hote({ 'nginx -t': { code: 1 } })).deployer(DEMANDE, async () => []);
    assert.deepEqual(relais.motifs, ['relais vina_nginx : configuration refusée ou rechargement en échec']);
  });

  it('revient en arrière quand Compose refuse de démarrer', async () => {
    let demarrages = 0;
    const h = hote({ 'up -d': () => ({ code: ++demarrages === 1 ? 1 : 0 }) });
    const r = await deploiement(h).deployer(DEMANDE, async () => []);
    assert.deepEqual([r.action, r.motifs], [ACTIONS.RETOUR_ARRIERE, ['la mise en place a échoué']]);
  });

  it('dit l\'échec du retour arrière : rétablissement refusé, ou version précédente malade', async () => {
    const refuse = await deploiement(hote({ 'cp telesoin-dev/.env.livraison.precedente': { code: 1 } })).deployer(DEMANDE, async () => ['x']);
    assert.equal(refuse.action, 'retour-arriere-en-echec');
    const malade = await deploiement(hote({ 'docker inspect': { sortie: 'unhealthy' } })).deployer(DEMANDE, async () => []);
    assert.equal(malade.action, 'retour-arriere-en-echec');
  });

  it('attend entre deux sondes de santé, et journalise le retour arrière', async () => {
    const pauses = [];
    const journal = [];
    let sondes = 0;
    const h = hote({ 'docker inspect': () => ({ sortie: ++sondes < 3 ? 'starting' : 'healthy' }) });
    const r = await deploiement(h, { attendre: async (ms) => pauses.push(ms), journal: (l) => journal.push(l), pauseMs: 5 }).deployer(DEMANDE, async () => ['x']);
    assert.equal(r.action, ACTIONS.RETOUR_ARRIERE);
    assert.deepEqual(pauses, [5]);
    assert.match(journal[0], /base et coffre inchangés/);
  });

  it('refuse un horodatage mal formé', async () => {
    await assert.rejects(deploiement(hote()).deployer({ ...DEMANDE, horodatage: 'hier' }, async () => []), /horodatage invalide/);
  });

  it('a des réglages par défaut (60 sondes de 10 s)', () => {
    const d = new DeploiementOvh({ distant: () => ({}), attendre: async () => {} });
    assert.deepEqual([d.essaisDeSante, d.pauseMs], [60, 10_000]);
  });
});

describe('argumentsSsh', () => {
  it('épingle l\'hôte (StrictHostKeyChecking, known_hosts fourni), clé seule, sans interaction', () => {
    assert.deepEqual(argumentsSsh({ hote: 'vps.exemple', utilisateur: 'deploiement', cle: '/k', empreintesConnues: '/kh' }), [
      'ssh', '-o', 'BatchMode=yes', '-o', 'StrictHostKeyChecking=yes', '-o', 'UserKnownHostsFile=/kh', '-o', 'IdentitiesOnly=yes', '-i', '/k', '-p', '22', 'deploiement@vps.exemple',
    ]);
    assert.ok(argumentsSsh({ hote: 'h', utilisateur: 'u', port: 2222, cle: '/k', empreintesConnues: '/kh' }).includes('2222'));
  });

  it('refuse un hôte, un utilisateur ou un port piégés, ou l\'absence de clé ou d\'empreinte', () => {
    assert.throws(() => argumentsSsh({ hote: '-oProxyCommand=x', utilisateur: 'u', cle: '/k', empreintesConnues: '/kh' }), /hôte SSH invalide/);
    assert.throws(() => argumentsSsh({ hote: 'h', utilisateur: 'root;x', cle: '/k', empreintesConnues: '/kh' }), /utilisateur SSH invalide/);
    assert.throws(() => argumentsSsh({ hote: 'h', utilisateur: 'u', port: '22x', cle: '/k', empreintesConnues: '/kh' }), /port SSH invalide/);
    assert.throws(() => argumentsSsh({ hote: 'h', utilisateur: 'u', cle: '/k' }), /known_hosts épinglé requis/);
  });
});

describe('CommandesOvh.menageDesImages, exécutée pour de vrai (faux docker)', () => {
  const RACINE = mkdtempSync(join(tmpdir(), 'menage-images-'));
  after(() => rmSync(RACINE, { recursive: true, force: true }));
  const DEPOT = 'ghcr.io/vina/soins-virtuel';
  const ref = (nom, n) => `${DEPOT}/telesoin-${nom}@sha256:${String(n).repeat(64)}`;
  const id = (n) => `sha256:${String(n).repeat(64)}`;

  // Faux docker : « image inspect » rend l'empreinte de la référence, « images -q <dépôt> » liste les images de 1 à 6
  // du dépôt, « rmi » consigne.
  function executer(paliers) {
    const hoteSimule = mkdtempSync(join(RACINE, 'hote-'));
    const outils = join(hoteSimule, '.outils');
    mkdirSync(outils);
    const journal = join(hoteSimule, 'rmi.log');
    writeFileSync(join(outils, 'docker'), `#!/bin/sh
case "$1" in
  image) shift 3; for r in "$@"; do echo "sha256:\${r##*@sha256:}"; done ;;
  images) for n in 1 2 3 4 5 6; do printf 'sha256:%064d\\n' 0 | sed "s/0/$n/g"; done ;;
  rmi) shift; echo "$@" >> ${journal} ;;
esac
`);
    chmodSync(join(outils, 'docker'), 0o755);
    for (const [palier, fichiers] of Object.entries(paliers)) {
      mkdirSync(join(hoteSimule, palier));
      for (const [fichier, contenu] of Object.entries(fichiers)) writeFileSync(join(hoteSimule, palier, fichier), contenu);
    }
    const r = spawnSync('bash', ['-c', new CommandesOvh(HOTE).menageDesImages(M)], { cwd: hoteSimule, encoding: 'utf8', env: { ...process.env, PATH: `${outils}:${process.env.PATH}` } });
    assert.equal(r.status, 0, r.stderr);
    let retirees = [];
    try { retirees = readFileSync(journal, 'utf8').split(/\s+/).filter(Boolean); } catch { /* aucun retrait */ }
    return new Set(retirees);
  }

  it('garde les images des livraisons courantes et précédentes de tous les paliers, retire les autres', () => {
    const retirees = executer({
      telesoin: { '.env.livraison': `TELESOIN_IMAGE_API=${ref('api', 1)}\nTELESOIN_VERSION=1\n`, '.env.livraison.precedente': `TELESOIN_IMAGE_API=${ref('api', 2)}\n` },
      'telesoin-dev': { '.env.livraison': `TELESOIN_IMAGE_UI=${ref('ui', 3)}\n` },
    });
    for (const n of [1, 2, 3]) assert.ok(!retirees.has(id(n)), `image ${n} désignée, retirée à tort`);
    for (const n of [4, 5, 6]) assert.ok(retirees.has(id(n)), `image ${n} non désignée, gardée à tort`);
  });

  it('ne retire rien quand aucune livraison n\'est lisible', () => {
    assert.equal(executer({ telesoin: {} }).size, 0);
  });

  it('ne vise que les dépôts du manifeste, sans forcer ni toucher aux volumes', () => {
    const commande = new CommandesOvh(HOTE).menageDesImages(M);
    for (const nom of ['api', 'ui', 'base', 'outillage']) assert.ok(commande.includes(`${DEPOT}/telesoin-${nom}`), nom);
    assert.doesNotMatch(commande, /rmi -f|--force|prune|volume/);
  });
});
