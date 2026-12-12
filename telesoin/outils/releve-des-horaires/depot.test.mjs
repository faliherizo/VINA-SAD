// Essais du dossier de l'organisme : node --test 'outils/releve-des-horaires/*.test.mjs'
import assert from 'node:assert/strict';
import { createHash } from 'node:crypto';
import { mkdtemp, mkdir, readdir, readFile, rm, writeFile } from 'node:fs/promises';
import { tmpdir } from 'node:os';
import { join } from 'node:path';
import { afterEach, beforeEach, describe, it } from 'node:test';
import { depotDesReleves, metriques, nomDHistorique } from './depot.mjs';

let racine;
beforeEach(async () => {
  racine = await mkdtemp(join(tmpdir(), 'releve-depot-'));
});
afterEach(async () => {
  await rm(racine, { recursive: true, force: true });
});

const horloge = (iso) => {
  const etat = { instant: new Date(iso) };
  return { etat, maintenant: () => etat.instant };
};

const RELEVE = { json: '{"a":1}\n', csv: '﻿identifiant\r\n', html: '<!DOCTYPE html>', resume: { rendezVous: 3 } };

describe('depotDesReleves', () => {
  it('range un relevé dans l\'historique et dans dernier/, avec ses empreintes', async () => {
    const { maintenant } = horloge('2026-12-12T07:30:02.123Z');
    const depot = depotDesReleves(racine, { maintenant });
    await depot.preparer();

    const { dossier, manifeste } = await depot.deposer(RELEVE);

    assert.equal(dossier, join(racine, 'historique', '2026-12-12T07-30-02Z'));
    for (const lieu of [dossier, join(racine, 'dernier')]) {
      assert.deepEqual((await readdir(lieu)).sort(), ['manifeste.json', 'releve.csv', 'releve.html', 'releve.json']);
      assert.equal(await readFile(join(lieu, 'releve.json'), 'utf8'), RELEVE.json);
    }
    assert.equal(manifeste.rendezVous, 3);
    assert.equal(manifeste.deposeLe, '2026-12-12T07:30:02.123Z');
    assert.equal(manifeste.fichiers['releve.csv'].sha256, createHash('sha256').update(RELEVE.csv).digest('hex'));
    assert.equal(manifeste.fichiers['releve.csv'].octets, Buffer.byteLength(RELEVE.csv));
    assert.deepEqual((await readdir(racine)).filter((nom) => nom.startsWith('.')), [], 'aucun reste provisoire');
  });

  it('remplace dernier/ par le relevé suivant', async () => {
    const { etat, maintenant } = horloge('2026-12-12T07:30:00Z');
    const depot = depotDesReleves(racine, { maintenant });
    await depot.preparer();
    await depot.deposer(RELEVE);
    etat.instant = new Date('2026-12-13T07:30:00Z');
    await depot.deposer({ ...RELEVE, json: '{"b":2}\n' });

    assert.equal(await readFile(join(racine, 'dernier', 'releve.json'), 'utf8'), '{"b":2}\n');
    assert.equal((await readdir(join(racine, 'historique'))).length, 2);
  });

  it('consigne succès et échecs dans etat.json et dans les métriques', async () => {
    const { etat, maintenant } = horloge('2026-12-12T07:30:00Z');
    const depot = depotDesReleves(racine, { maintenant });
    await depot.preparer();
    assert.deepEqual(await depot.lireLEtat(), {});

    await depot.echec('503');
    etat.instant = new Date('2026-12-12T07:45:00Z');
    const apresDeux = await depot.echec('504');
    assert.equal(apresDeux.echecsConsecutifs, 2);
    assert.equal(apresDeux.derniereCause, '504');

    etat.instant = new Date('2026-12-12T08:00:00Z');
    const reussi = await depot.succes({ rendezVous: 7 });
    assert.equal(reussi.echecsConsecutifs, 0);
    assert.equal(reussi.dernierEchec, '2026-12-12T07:45:00.000Z');
    assert.deepEqual(JSON.parse(await readFile(join(racine, 'etat.json'), 'utf8')), reussi);
    const prom = await readFile(join(racine, 'telesoin_releve.prom'), 'utf8');
    assert.match(prom, /^telesoin_releve_dernier_succes_secondes 1797062400$/m);
    assert.match(prom, /^telesoin_releve_rendez_vous 7$/m);
  });

  it('élague l\'historique et les journaux plus vieux que la conservation, et rien d\'autre', async () => {
    const { maintenant } = horloge('2026-12-31T12:00:00Z');
    const depot = depotDesReleves(racine, { maintenant });
    await depot.preparer();
    for (const nom of ['2026-11-30T07-30-00Z', '2026-12-01T07-30-00Z', '2026-12-30T07-30-00Z', 'a-garder']) {
      await mkdir(join(racine, 'historique', nom));
    }
    for (const nom of ['2026-11-30.log', '2026-12-30.log', 'notes.txt']) {
      await writeFile(join(racine, 'journal', nom), '');
    }

    const retires = await depot.elaguer(30);

    assert.deepEqual(retires.sort(), ['2026-11-30.log', '2026-11-30T07-30-00Z']);
    assert.deepEqual((await readdir(join(racine, 'historique'))).sort(),
      ['2026-12-01T07-30-00Z', '2026-12-30T07-30-00Z', 'a-garder']);
    assert.deepEqual((await readdir(join(racine, 'journal'))).sort(), ['2026-12-30.log', 'notes.txt']);
  });

  it('élague sans erreur un dossier jamais préparé', async () => {
    assert.deepEqual(await depotDesReleves(join(racine, 'absent')).elaguer(1), []);
  });

  it('journalise une ligne JSON par événement, au fichier du jour', async () => {
    const depot = depotDesReleves(racine);
    await depot.preparer();
    await depot.journaliser({ instant: '2026-12-12T07:30:00.000Z', niveau: 'info', message: 'un' });
    await depot.journaliser({ instant: '2026-12-12T07:31:00.000Z', niveau: 'info', message: 'deux' });
    const lignes = (await readFile(join(racine, 'journal', '2026-12-12.log'), 'utf8')).trim().split('\n');
    assert.deepEqual(lignes.map((l) => JSON.parse(l).message), ['un', 'deux']);
  });

  it('ne fait pas échouer le relevé si le journal ne s\'écrit pas', async () => {
    await depotDesReleves(join(racine, 'absent')).journaliser({ instant: '2026-12-12T00:00:00Z' });
  });
});

describe('nomDHistorique et metriques', () => {
  it('nomme l\'historique par l\'instant UTC, sans deux-points', () => {
    assert.equal(nomDHistorique(new Date('2026-01-02T03:04:05.678Z')), '2026-01-02T03-04-05Z');
  });

  it('rend des zéros quand rien n\'a encore eu lieu', () => {
    const prom = metriques({});
    assert.match(prom, /^telesoin_releve_dernier_succes_secondes 0$/m);
    assert.match(prom, /^telesoin_releve_dernier_echec_secondes 0$/m);
    assert.match(prom, /^telesoin_releve_echecs_consecutifs 0$/m);
    assert.match(prom, /^telesoin_releve_rendez_vous 0$/m);
  });
});
