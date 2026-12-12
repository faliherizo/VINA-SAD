// Essais du client de relevé, de bout en bout contre une plateforme simulée : node --test 'outils/releve-des-horaires/*.test.mjs'
import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { mkdtemp, readdir, readFile, rm } from 'node:fs/promises';
import { spawn } from 'node:child_process';
import { createServer } from 'node:http';
import { fileURLToPath } from 'node:url';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { afterEach, beforeEach, describe, it } from 'node:test';
import { depotDesReleves } from './depot.mjs';
import {
  ErreurDeFormat, dansLeFuseau, doitRelever, fenetreDemandee, interruptible, journalVers, principal, relever,
  releverEtConsigner, tourner,
} from './releve.mjs';

const EXEMPLE = JSON.parse(readFileSync(new URL('./exemple/releve-exemple.json', import.meta.url), 'utf8'));
const CONFIG = { fuseau: 'America/Toronto', heure: { heures: 2, minutes: 30 }, joursAvant: null, joursApres: null,
  taille: 2, conservationJours: 30 };

let racine;
beforeEach(async () => {
  racine = await mkdtemp(join(tmpdir(), 'releve-'));
});
afterEach(async () => {
  await rm(racine, { recursive: true, force: true });
});

/** La plateforme simulée côté client : découpe l'exemple en pages de `taille`, comme l'API. */
function plateforme(exemple = EXEMPLE) {
  const appels = [];
  const decouper = ({ page, taille }) => {
    const rendezVous = exemple.rendezVous.slice(page * taille, (page + 1) * taille);
    const pages = Math.max(1, Math.ceil(exemple.rendezVous.length / taille));
    return { ...exemple, page: { numero: page, taille, elements: rendezVous.length, total: exemple.rendezVous.length,
      pages, suivante: page + 1 < pages }, rendezVous };
  };
  return {
    appels,
    async pageJson(parametres) {
      appels.push(['json', parametres]);
      return decouper(parametres);
    },
    async pageCsv(parametres) {
      appels.push(['csv', parametres]);
      const lignes = decouper(parametres).rendezVous.map((rv) => `${rv.identifiant};${rv.date}`);
      return `﻿identifiant;date\r\n${lignes.map((l) => `${l}\r\n`).join('')}`;
    },
  };
}

describe('dansLeFuseau et fenetreDemandee', () => {
  it('lit la date et l\'heure locales, passage à l\'heure normale compris', () => {
    assert.deepEqual(dansLeFuseau(new Date('2026-12-12T07:30:00Z'), 'America/Toronto'),
      { jour: '2026-12-12', minutes: 150 });
    assert.deepEqual(dansLeFuseau(new Date('2026-12-12T03:00:00Z'), 'America/Toronto'),
      { jour: '2026-12-11', minutes: 22 * 60 });
    assert.deepEqual(dansLeFuseau(new Date('2026-07-01T06:30:00Z'), 'America/Toronto'),
      { jour: '2026-07-01', minutes: 150 });
  });

  it('laisse la plateforme choisir la fenêtre si rien ne la fixe', () => {
    assert.deepEqual(fenetreDemandee(CONFIG, new Date('2026-12-12T07:30:00Z')), {});
  });

  it('calcule la fenêtre au fuseau de l\'organisme, l\'autre borne par défaut', () => {
    const instant = new Date('2026-12-31T23:30:00-05:00');
    assert.deepEqual(fenetreDemandee({ ...CONFIG, joursAvant: 0, joursApres: 30 }, instant),
      { du: '2026-12-31', au: '2027-01-30' });
    assert.deepEqual(fenetreDemandee({ ...CONFIG, joursAvant: 3 }, instant), { du: '2026-12-28', au: '2027-01-14' });
    assert.deepEqual(fenetreDemandee({ ...CONFIG, joursApres: 7 }, instant), { du: '2026-12-30', au: '2027-01-07' });
  });
});

describe('doitRelever', () => {
  const a = (iso) => new Date(iso);

  it('relève tout de suite au premier démarrage', () => {
    assert.equal(doitRelever({}, CONFIG, a('2026-12-12T15:00:00Z')), true);
  });

  it('relève à l\'heure prévue, une fois par jour local', () => {
    const hier = { dernierSucces: '2026-12-11T07:30:05Z' };
    assert.equal(doitRelever(hier, CONFIG, a('2026-12-12T07:29:00Z')), false, '02:29 : pas encore');
    assert.equal(doitRelever(hier, CONFIG, a('2026-12-12T07:30:00Z')), true, '02:30 : maintenant');
    const fait = { dernierSucces: '2026-12-12T07:30:05Z' };
    assert.equal(doitRelever(fait, CONFIG, a('2026-12-12T20:00:00Z')), false, 'déjà fait aujourd\'hui');
  });

  it('rattrape dès que le dernier succès a 24 h, même avant l\'heure prévue', () => {
    const tard = { dernierSucces: '2026-12-11T06:00:00Z' };
    assert.equal(doitRelever(tard, CONFIG, a('2026-12-12T06:00:00Z')), true);
  });

  it('attend 15 min après un échec, puis reprend', () => {
    const echoue = { dernierSucces: '2026-12-10T07:30:00Z', dernierEchec: '2026-12-12T07:30:00Z' };
    assert.equal(doitRelever(echoue, CONFIG, a('2026-12-12T07:44:59Z')), false);
    assert.equal(doitRelever(echoue, CONFIG, a('2026-12-12T07:45:00Z')), true);
    assert.equal(doitRelever({ dernierEchec: '2026-12-12T07:30:00Z' }, CONFIG, a('2026-12-12T07:31:00Z')), false);
  });

  it('ignore un échec plus ancien que le dernier succès', () => {
    const repris = { dernierEchec: '2026-12-12T07:30:00Z', dernierSucces: '2026-12-12T07:31:00Z' };
    assert.equal(doitRelever(repris, CONFIG, a('2026-12-12T07:32:00Z')), false);
    assert.equal(doitRelever({ ...repris, dernierSucces: '2026-12-11T07:31:00Z' }, CONFIG, a('2026-12-12T07:46:00Z')),
      true);
  });
});

describe('relever', () => {
  it('relève toutes les pages, en JSON et en CSV, et les dépose d\'un bloc', async () => {
    const client = plateforme();
    const depot = depotDesReleves(racine, { maintenant: () => new Date('2026-12-12T07:30:00Z') });
    await depot.preparer();
    const journal = [];

    const resume = await relever(CONFIG, { client, depot, maintenant: () => new Date('2026-12-12T07:30:00Z'),
      journal: (...e) => journal.push(e) });

    assert.deepEqual(resume, { etablissement: 'CISSS-GASPESIE', fenetre: EXEMPLE.fenetre, rendezVous: 3,
      produitLe: EXEMPLE.produitLe, format: 'telesoin.releve-des-horaires 1.0' });
    assert.deepEqual(client.appels, [['json', { page: 0, taille: 2 }], ['json', { page: 1, taille: 2 }],
      ['csv', { du: '2026-12-11', au: '2026-12-26', page: 0, taille: 2 }],
      ['csv', { du: '2026-12-11', au: '2026-12-26', page: 1, taille: 2 }]]);
    const dernier = join(racine, 'dernier');
    const json = JSON.parse(await readFile(join(dernier, 'releve.json'), 'utf8'));
    assert.equal(json.rendezVous.length, 3);
    assert.deepEqual(json.page, { numero: 0, taille: 2, elements: 3, total: 3, pages: 1, suivante: false });
    const csv = await readFile(join(dernier, 'releve.csv'), 'utf8');
    assert.equal(csv.split('\r\n').filter(Boolean).length, 4, 'un en-tête et trois lignes');
    assert.equal((csv.match(/﻿/g) ?? []).length, 1);
    assert.match(await readFile(join(dernier, 'releve.html'), 'utf8'), /Louise Tremblay/);
    assert.equal((await depot.lireLEtat()).dernierResume.rendezVous, 3);
    assert.equal(journal[0][1], 'relevé déposé');
  });

  it('ne compte qu\'une fois un rendez-vous revu d\'une page à l\'autre', async () => {
    const client = plateforme();
    const pageJson = client.pageJson;
    client.pageJson = async (p) => {
      const lu = await pageJson(p);
      return p.page === 1 ? { ...lu, rendezVous: [EXEMPLE.rendezVous[1], ...lu.rendezVous] } : lu;
    };
    const depot = depotDesReleves(racine);
    await depot.preparer();
    assert.equal((await relever(CONFIG, { client, depot })).rendezVous, 3);
  });

  it('transmet la fenêtre réglée par l\'organisme', async () => {
    const client = plateforme();
    const depot = depotDesReleves(racine);
    await depot.preparer();
    await relever({ ...CONFIG, joursAvant: 0, joursApres: 7, taille: 1000 },
      { client, depot, maintenant: () => new Date('2026-12-12T07:30:00Z') });
    assert.deepEqual(client.appels[0], ['json', { du: '2026-12-12', au: '2026-12-19', page: 0, taille: 1000 }]);
  });

  it('refuse un format qu\'il ne connaît pas, sans rien déposer', async () => {
    for (const autre of [{ ...EXEMPLE, version: '2.0' }, { ...EXEMPLE, format: 'autre' }]) {
      const depot = depotDesReleves(racine);
      await depot.preparer();
      await assert.rejects(relever(CONFIG, { client: plateforme(autre), depot }), ErreurDeFormat);
      assert.deepEqual(await readdir(join(racine, 'historique')), []);
    }
    const suiteEtrangere = plateforme();
    const premiere = suiteEtrangere.pageJson;
    suiteEtrangere.pageJson = async (p) => (p.page === 0 ? premiere(p) : { format: 'autre' });
    await assert.rejects(relever(CONFIG, { client: suiteEtrangere, depot: depotDesReleves(racine) }), /Format inattendu/);
  });
});

describe('releverEtConsigner et tourner', () => {
  it('consigne l\'échec, garde le dernier relevé réussi et ne propage rien', async () => {
    const depot = depotDesReleves(racine);
    await depot.preparer();
    const journal = [];
    await releverEtConsigner(CONFIG, { client: plateforme(), depot, journal: () => {} });
    const echoue = { pageJson: async () => { throw new Error('403 insufficient_scope'); } };

    const issue = await releverEtConsigner(CONFIG, { client: echoue, depot, journal: (...e) => journal.push(e) });

    assert.deepEqual(issue, { reussi: false });
    const etat = await depot.lireLEtat();
    assert.equal(etat.derniereCause, '403 insufficient_scope');
    assert.equal(etat.echecsConsecutifs, 1);
    assert.equal(JSON.parse(await readFile(join(racine, 'dernier', 'releve.json'), 'utf8')).rendezVous.length, 3);
    assert.deepEqual(journal[0].slice(0, 2), ['erreur', 'relevé manqué']);
  });

  it('relève quand il le faut, puis attend jusqu\'à l\'arrêt', async () => {
    const depot = depotDesReleves(racine, { maintenant: () => new Date('2026-12-12T07:30:00Z') });
    await depot.preparer();
    const client = plateforme();
    const arret = new AbortController();
    let tours = 0;
    await tourner(CONFIG, { client, depot, journal: () => {}, maintenant: () => new Date('2026-12-12T07:30:00Z') }, {
      signal: arret.signal, periodeMs: 1, attendre: async () => {
        tours += 1;
        if (tours === 2) arret.abort();
      },
    });
    assert.equal(tours, 2);
    assert.equal(client.appels.filter(([nature, p]) => nature === 'json' && p.page === 0).length, 1,
      'un seul relevé : le second tour le trouve fait');
  });

  it('tourne par défaut à l\'horloge et à l\'attente de Node', async () => {
    const depot = depotDesReleves(racine);
    await depot.preparer();
    await depot.succes({ rendezVous: 0 });
    const arret = new AbortController();
    setTimeout(() => arret.abort(), 20);
    await tourner(CONFIG, { client: plateforme(), depot, journal: () => {} }, { signal: arret.signal, periodeMs: 5 });
  });

  it('abrège l\'attente à l\'arrêt, et retire son écoute après une attente complète', async () => {
    const arret = new AbortController();
    const attendre = interruptible(arret.signal);
    await attendre(1);
    const debut = Date.now();
    setTimeout(() => arret.abort(), 10);
    await attendre(60_000);
    assert.ok(Date.now() - debut < 5_000);
  });
});

describe('journalVers', () => {
  it('écrit une ligne JSON à la sortie et au journal du dossier', () => {
    const lignes = [];
    const consignees = [];
    const journal = journalVers({ journaliser: (e) => consignees.push(e) }, (l) => lignes.push(l),
      () => new Date('2026-12-12T07:30:00Z'));
    journal('info', 'bonjour', { n: 1 });
    journal('info', 'sans détails');
    assert.deepEqual(JSON.parse(lignes[0]), { instant: '2026-12-12T07:30:00.000Z', niveau: 'info', message: 'bonjour',
      n: 1 });
    assert.equal(consignees.length, 2);
  });

  it('écrit par défaut sur la sortie standard', (contexte) => {
    const ecrire = contexte.mock.method(process.stdout, 'write', () => true);
    journalVers({ journaliser: () => {} })('info', 'stdout');
    assert.match(ecrire.mock.calls[0].arguments[0], /"message":"stdout"/);
  });
});

/** La plateforme simulée côté serveur : un serveur de jetons et l'API du relevé, en HTTP local. */
async function serveur({ scopeAccorde = 'telesoin.horaires.relever' } = {}) {
  const requetes = [];
  const http = createServer((requete, reponse) => {
    const adresse = new URL(requete.url, 'http://localhost');
    requetes.push({ chemin: adresse.pathname, autorisation: requete.headers.authorization });
    if (adresse.pathname === '/token') {
      reponse.writeHead(200, { 'Content-Type': 'application/json' });
      return reponse.end(JSON.stringify({ access_token: 'jeton-local', expires_in: 300, scope: scopeAccorde }));
    }
    if (!scopeAccorde.includes('telesoin.horaires.relever')) {
      reponse.writeHead(403, { 'WWW-Authenticate': 'Bearer error="insufficient_scope"' });
      return reponse.end('{"title":"Accès refusé"}');
    }
    if (adresse.pathname.endsWith('/releve/horaires.csv')) {
      reponse.writeHead(200, { 'Content-Type': 'text/csv; charset=utf-8' });
      return reponse.end('﻿identifiant\r\nx\r\n');
    }
    reponse.writeHead(200, { 'Content-Type': 'application/json' });
    return reponse.end(JSON.stringify(EXEMPLE));
  });
  await new Promise((pret) => http.listen(0, '127.0.0.1', pret));
  const base = `http://127.0.0.1:${http.address().port}`;
  return { base, requetes, fermer: () => new Promise((fin) => http.close(fin)) };
}

const environnement = (base, dossier) => ({ TELESOIN_RELEVE_API: `${base}/api/externe/v1`,
  TELESOIN_RELEVE_JETON_URL: `${base}/token`, TELESOIN_RELEVE_CLIENT_ID: 'releve-des-horaires',
  TELESOIN_RELEVE_CLIENT_SECRET: 'secret-d-essai', TELESOIN_RELEVE_PERMETTRE_HTTP: 'oui',
  TELESOIN_RELEVE_DOSSIER: dossier, TELESOIN_RELEVE_ESSAIS: '1' });

describe('principal, contre une plateforme HTTP locale', () => {
  it('--une-fois relève, dépose et rend 0; ni le jeton ni le secret n\'entrent au journal', async () => {
    const plateformeLocale = await serveur();
    const sorties = [];
    try {
      const code = await principal(['--une-fois'], environnement(plateformeLocale.base, racine),
        { sortie: (l) => sorties.push(l) });
      assert.equal(code, 0);
    } finally {
      await plateformeLocale.fermer();
    }
    assert.deepEqual(plateformeLocale.requetes.map((r) => r.chemin), ['/token', '/api/externe/v1/releve/horaires',
      '/api/externe/v1/releve/horaires.csv']);
    assert.equal(plateformeLocale.requetes[1].autorisation, 'Bearer jeton-local');
    assert.deepEqual((await readdir(join(racine, 'dernier'))).sort(),
      ['manifeste.json', 'releve.csv', 'releve.html', 'releve.json']);
    const journal = sorties.join('') + (await readFile(join(racine, 'journal', `${new Date().toISOString().slice(0, 10)}.log`),
      'utf8'));
    assert.match(journal, /client de relevé démarré/);
    assert.match(journal, /"heure":"02:30"/);
    assert.doesNotMatch(journal, /jeton-local|secret-d-essai/);
  });

  it('--une-fois rend 1 sans le scope, et le consigne', async () => {
    const plateformeLocale = await serveur({ scopeAccorde: 'telesoin.demandes.lire' });
    try {
      const code = await principal(['--une-fois'], environnement(plateformeLocale.base, racine), { sortie: () => {} });
      assert.equal(code, 1);
    } finally {
      await plateformeLocale.fermer();
    }
    assert.match((await depotDesReleves(racine).lireLEtat()).derniereCause, /403/);
  });

  it('tourne en continu jusqu\'au signal d\'arrêt', async () => {
    const plateformeLocale = await serveur();
    const arret = new AbortController();
    try {
      const code = await principal([], environnement(plateformeLocale.base, racine), { sortie: () => {},
        signal: arret.signal, attendre: async () => arret.abort() });
      assert.equal(code, 0);
    } finally {
      await plateformeLocale.fermer();
    }
    assert.equal((await depotDesReleves(racine).lireLEtat()).dernierResume.rendezVous, 3);
  });

  it('s\'exécute comme programme : 0 après un relevé, 2 sur un réglage invalide', async () => {
    const programme = fileURLToPath(new URL('./releve.mjs', import.meta.url));
    const executer = (env) => new Promise((fin) => {
      const enfant = spawn(process.execPath, [programme, '--une-fois'], { env: { ...process.env, ...env } });
      let erreurs = '';
      enfant.stderr.on('data', (d) => { erreurs += d; });
      enfant.on('close', (code) => fin({ code, erreurs }));
    });
    const plateformeLocale = await serveur();
    try {
      assert.equal((await executer(environnement(plateformeLocale.base, racine))).code, 0);
    } finally {
      await plateformeLocale.fermer();
    }
    const invalide = await executer({ TELESOIN_RELEVE_API: '' });
    assert.equal(invalide.code, 2);
    assert.match(invalide.erreurs, /TELESOIN_RELEVE_API est requis/);
  });

  it('s\'arrête proprement sur SIGTERM', async () => {
    const programme = fileURLToPath(new URL('./releve.mjs', import.meta.url));
    const plateformeLocale = await serveur();
    try {
      const code = await new Promise((fin) => {
        const enfant = spawn(process.execPath, [programme], { env: { ...process.env,
          ...environnement(plateformeLocale.base, racine) } });
        enfant.stdout.on('data', (d) => {
          if (String(d).includes('relevé déposé')) enfant.kill('SIGTERM');
        });
        enfant.on('close', fin);
      });
      assert.equal(code, 0);
    } finally {
      await plateformeLocale.fermer();
    }
  });

  it('refuse de démarrer sur un réglage invalide', async () => {
    await assert.rejects(principal([], {}), /TELESOIN_RELEVE_API est requis/);
  });
});
