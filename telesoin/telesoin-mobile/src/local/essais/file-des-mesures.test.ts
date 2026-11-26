import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { coffreChiffre, coffreEnMemoire, HorlogeReglable, StockageEnMemoire } from '../../intervenant/essais/doublures';
import type { Parametre } from '../../services/contrats';
import { FileDesMesures, TENTATIVES_MAXIMUM, suiteDeLEnvoi } from '../file-des-mesures';

const DEBUT = new Date('2026-11-25T12:00:00Z');
const POIDS = 'POIDS' as Parametre;
const ANCIENNE = 'telesoin.file-envoi';

function banc() {
  const temps = new HorlogeReglable(DEBUT);
  const { coffre, stockage } = coffreChiffre(temps);
  return { coffre, stockage, temps, file: new FileDesMesures(coffre, stockage, temps.horloge) };
}

describe('File des mesures de l’usager (16.11, 23.9)', () => {
  it('garde la mesure chiffrée, avec son heure de prise et son dossier', async () => {
    const { file, stockage } = banc();
    const mesure = await file.mettreEnAttente('usager-1', POIDS, 71.5);
    assert.equal(mesure.priseA, DEBUT.toISOString());
    assert.deepEqual(await file.lire(), [mesure]);
    for (const fragment of ['usager-1', 'POIDS', '71.5', 'priseA']) {
      assert.equal(stockage.toutLeTexte().includes(fragment), false, fragment);
    }
  });

  it('remplace la même mesure, retire, et laisse un coffre vide quand plus rien n’attend', async () => {
    const { file, stockage } = banc();
    await file.mettreEnAttente('u', POIDS, 70, DEBUT);
    const seconde = await file.mettreEnAttente('u', POIDS, 71, DEBUT);
    assert.deepEqual((await file.lire()).map((mesure) => mesure.valeur), [71]);
    await file.retirer(seconde.identifiantLocal);
    assert.deepEqual(await file.lire(), []);
    assert.equal(stockage.valeurs.size, 0);
  });

  it('deux mesures mises en file ensemble ne s’écrasent pas', async () => {
    const { file } = banc();
    await Promise.all([file.mettreEnAttente('a', POIDS, 1), file.mettreEnAttente('b', POIDS, 2)]);
    assert.equal((await file.lire()).length, 2);
  });

  it('oublie le dossier détruit, et lui seul', async () => {
    const { file } = banc();
    await file.mettreEnAttente('a', POIDS, 1);
    await file.mettreEnAttente('b', POIDS, 2);
    await file.oublierLeDossier('a');
    assert.deepEqual((await file.lire()).map((mesure) => mesure.usager), ['b']);
  });

  it('abandonne après trop de refus du serveur, jamais pour un réseau absent', async () => {
    const { file } = banc();
    const { identifiantLocal } = await file.mettreEnAttente('a', POIDS, 1);
    await file.mettreEnAttente('b', POIDS, 2);
    for (let rang = 0; rang < TENTATIVES_MAXIMUM - 1; rang += 1) {
      await file.compterUnRefus(identifiantLocal);
    }
    assert.equal((await file.lire()).length, 2);
    await file.compterUnRefus(identifiantLocal);
    assert.deepEqual((await file.lire()).map((mesure) => mesure.usager), ['b']);
  });

  it('verse au coffre la file laissée en clair, puis l’efface; la mesure sans dossier est écartée', async () => {
    const { coffre, stockage, temps } = banc();
    await new FileDesMesures(coffre, new StockageEnMemoire(), temps.horloge).mettreEnAttente('c', POIDS, 3);
    const commune = (await coffre.lire<{ identifiantLocal: string }[]>('mesures'))![0]!;
    await stockage.setItem(ANCIENNE, JSON.stringify([
      { identifiantLocal: 'x', usager: 'a', valeur: 1 }, { identifiantLocal: 'y', valeur: 2 },
      { identifiantLocal: commune.identifiantLocal, usager: 'c', valeur: 3 }]));
    const file = new FileDesMesures(coffre, stockage, temps.horloge);
    assert.deepEqual((await file.lire()).map((mesure) => mesure.usager), ['a', 'c']);
    assert.equal(stockage.valeurs.has(ANCIENNE), false);
    await stockage.setItem(ANCIENNE, '{');
    assert.equal((await file.lire()).length, 2, 'illisible : écartée sans perdre le reste');
  });

  it('sans trousseau, rien ne touche l’appareil', async () => {
    const stockage = new StockageEnMemoire();
    const file = new FileDesMesures(coffreEnMemoire(new HorlogeReglable(DEBUT)), stockage, () => DEBUT);
    await file.mettreEnAttente('a', POIDS, 1);
    assert.equal((await file.lire()).length, 1);
    assert.equal(stockage.valeurs.size, 0);
  });

  it('une opération qui échoue n’arrête pas la suite', async () => {
    const { coffre, temps } = banc();
    const stockage = new StockageEnMemoire();
    let panne = true;
    const casse = { ...stockage, setItem: stockage.setItem.bind(stockage), removeItem: stockage.removeItem.bind(stockage),
      getItem: async (cle: string) => {
        if (panne) throw new Error('disque');
        return stockage.getItem(cle);
      } };
    const file = new FileDesMesures(coffre, casse, temps.horloge);
    await assert.rejects(file.lire());
    panne = false;
    assert.deepEqual(await file.lire(), []);
  });

  it('décide de la suite d’un envoi', () => {
    assert.deepEqual([null, 401, 408, 429].map(suiteDeLEnvoi), Array(4).fill('garder'));
    assert.deepEqual([404, 410].map(suiteDeLEnvoi), Array(2).fill('oublier-le-dossier'));
    assert.deepEqual([403, 500, 503].map(suiteDeLEnvoi), Array(3).fill('compter'));
    assert.deepEqual([400, 422].map(suiteDeLEnvoi), Array(2).fill('retirer'));
  });
});
