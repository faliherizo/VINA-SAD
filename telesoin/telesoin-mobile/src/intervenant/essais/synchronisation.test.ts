import assert from 'node:assert/strict';
import { beforeEach, describe, it } from 'node:test';

import { ContenuDeConfirmation, ContenuDeNote, ResultatDeSaisie, SaisieDeTerrain } from '../contrats';
import { FileDeSaisies, FilePleine, MAXIMUM_DE_TRACES, MAXIMUM_EN_ATTENTE, TAILLE_DU_LOT } from '../file-de-saisies';
import { statutDe, Synchroniseur } from '../synchroniseur';
import { coffreChiffre, coffreEnMemoire, HorlogeReglable, identifiantsSuivis, StockageEnMemoire, VISITE } from './doublures';

const CONFIRMATION: ContenuDeConfirmation = {
  statut: 'statut-realise',
  debut: '2026-11-20T09:00',
  fin: '2026-11-20T10:00',
  dureeMinutes: 60,
  motif: null,
  precision: null,
};
const NOTE: ContenuDeNote = {
  type: 'type-visite',
  resume: 'Plaie propre, pansement refait.',
  dureeMinutes: 30,
  realiseeA: '2026-11-20T14:00:00.000Z',
};

/** L'erreur que lève `fetch` en mode avion. */
const RESEAU_ABSENT = () => Promise.reject(new TypeError('Network request failed'));

function refus(statut: number) {
  return Object.assign(new Error(`Envoi refusé (${statut})`), { statut });
}

function accuse(saisies: readonly SaisieDeTerrain[], issue: ResultatDeSaisie['issue'] = 'APPLIQUEE') {
  return {
    resultats: saisies.map((saisie) => ({
      identifiantClient: saisie.identifiantClient,
      issue,
      dejaRecue: false,
      motif: issue === 'APPLIQUEE' ? null : 'Le service a été confirmé depuis le téléchargement.',
      tache: issue === 'EN_CONFLIT' ? 'tache-1' : null,
    })),
  };
}

describe('File des saisies hors ligne', () => {
  let temps: HorlogeReglable;
  let file: FileDeSaisies;
  let stockage: StockageEnMemoire;

  beforeEach(() => {
    temps = new HorlogeReglable(new Date('2026-11-20T15:00:00Z'));
    const coffre = coffreChiffre(temps);
    stockage = coffre.stockage;
    file = new FileDeSaisies(coffre.coffre, identifiantsSuivis(), temps.horloge);
  });

  it('met la saisie en file avec son identifiant client, sa version attendue et l’heure de saisie', async () => {
    const trace = await file.confirmer({ ...VISITE, versionDuService: 2 }, CONFIRMATION);
    assert.equal(trace.etat, 'en-attente');
    const [saisie] = await file.enAttente();
    assert.deepEqual(saisie, {
      identifiantClient: '00000000-0000-4000-8000-000000000001',
      nature: 'CONFIRMATION_DE_SERVICE',
      occurrence: 'occ-1',
      versionAttendue: 2,
      saisieA: '2026-11-20T15:00:00.000Z',
      confirmation: CONFIRMATION,
    });
    assert.equal(stockage.toutLeTexte().includes('statut-realise'), false);
  });

  it('montre les saisies en attente avant les traces, les plus récentes d’abord', async () => {
    await file.confirmer(VISITE, CONFIRMATION);
    await file.noter(VISITE, NOTE);
    const etats = await file.etats();
    assert.deepEqual(etats.map((etat) => etat.nature), ['NOTE_D_INTERVENTION', 'CONFIRMATION_DE_SERVICE']);
  });

  it('retire la saisie accusée et n’en garde qu’une trace sans contenu', async () => {
    await file.noter(VISITE, NOTE);
    const [note] = await file.enAttente();
    await file.accuser(accuse([note!], 'EN_CONFLIT').resultats);
    assert.deepEqual(await file.enAttente(), []);
    const [trace] = await file.etats();
    assert.equal(trace!.etat, 'en-conflit');
    assert.equal(trace!.tache, 'tache-1');
    assert.equal(JSON.stringify(trace).includes('pansement'), false);
  });

  it('découpe en lots de cent et refuse au-delà du plafond', async () => {
    file = new FileDeSaisies(coffreEnMemoire(temps), identifiantsSuivis(), temps.horloge);
    for (let rang = 0; rang < MAXIMUM_EN_ATTENTE; rang += 1) {
      await file.noter(VISITE, NOTE);
    }
    const lots = await file.lots();
    assert.deepEqual(lots.map((lot) => lot.length), [100, 100, 100, 100, 100]);
    assert.equal(TAILLE_DU_LOT, 100);
    await assert.rejects(file.noter(VISITE, NOTE), FilePleine);
  });

  it('ne garde que les traces les plus récentes', async () => {
    file = new FileDeSaisies(coffreEnMemoire(temps), identifiantsSuivis(), temps.horloge);
    for (let rang = 0; rang < MAXIMUM_DE_TRACES + 5; rang += 1) {
      await file.noter(VISITE, NOTE);
    }
    await file.accuser(accuse(await file.enAttente()).resultats);
    assert.equal((await file.etats()).length, MAXIMUM_DE_TRACES);
  });
});

describe('Synchronisation au retour du réseau', () => {
  let file: FileDeSaisies;
  let envoyes: (readonly SaisieDeTerrain[])[];

  beforeEach(() => {
    const temps = new HorlogeReglable(new Date('2026-11-20T15:00:00Z'));
    file = new FileDeSaisies(coffreChiffre(temps).coffre, identifiantsSuivis(), temps.horloge);
    envoyes = [];
  });

  it('en mode avion, ne perd rien : tout reste en attente, puis part au retour du réseau', async () => {
    await file.confirmer(VISITE, CONFIRMATION);
    await file.noter(VISITE, NOTE);

    const horsLigne = await new Synchroniseur(file, RESEAU_ABSENT).synchroniser();
    assert.equal(horsLigne.horsLigne, true);
    assert.equal(horsLigne.restantes, 2);

    const retour = await new Synchroniseur(file, async (lot) => {
      envoyes.push(lot);
      return accuse(lot);
    }).synchroniser();
    assert.deepEqual(retour, { envoyees: 2, enConflit: 0, refusees: 0, restantes: 0, horsLigne: false,
      refusDuServeur: null });
    assert.equal(envoyes[0]![0]!.saisieA, '2026-11-20T15:00:00.000Z');
  });

  it('envoie par lots de cent et s’arrête au premier lot sans réseau', async () => {
    const temps = new HorlogeReglable(new Date('2026-11-20T15:00:00Z'));
    file = new FileDeSaisies(coffreEnMemoire(temps), identifiantsSuivis(), temps.horloge);
    for (let rang = 0; rang < 250; rang += 1) {
      await file.noter(VISITE, NOTE);
    }
    let appels = 0;
    const bilan = await new Synchroniseur(file, async (lot) => {
      appels += 1;
      if (appels === 2) {
        throw new TypeError('Network request failed');
      }
      return accuse(lot);
    }).synchroniser();
    assert.equal(appels, 2);
    assert.equal(bilan.envoyees, 100);
    assert.equal(bilan.restantes, 150);
    assert.equal(bilan.horsLigne, true);
  });

  it('compte conflits et refus, et garde ce que la réponse ne nomme pas', async () => {
    await file.confirmer(VISITE, CONFIRMATION);
    await file.noter(VISITE, NOTE);
    await file.noter(VISITE, NOTE);
    const bilan = await new Synchroniseur(file, async (lot) => ({
      resultats: [accuse([lot[0]!], 'EN_CONFLIT').resultats[0]!, accuse([lot[1]!], 'REFUSEE').resultats[0]!],
    })).synchroniser();
    assert.equal(bilan.enConflit, 1);
    assert.equal(bilan.refusees, 1);
    assert.equal(bilan.restantes, 1);
    assert.deepEqual((await file.etats()).map((etat) => etat.etat), ['en-attente', 'refusee', 'en-conflit']);
  });

  it('est idempotent : un lot renvoyé repart sous les mêmes identifiants', async () => {
    await file.noter(VISITE, NOTE);
    await new Synchroniseur(file, async (lot) => {
      envoyes.push(lot);
      throw refus(503);
    }).synchroniser();
    const bilan = await new Synchroniseur(file, async (lot) => {
      envoyes.push(lot);
      return { resultats: accuse(lot).resultats.map((resultat) => ({ ...resultat, dejaRecue: true })) };
    }).synchroniser();
    assert.equal(envoyes[0]![0]!.identifiantClient, envoyes[1]![0]!.identifiantClient);
    assert.equal(bilan.envoyees, 1);
  });

  it('s’arrête sur un refus du serveur et le dit, sans rien retirer', async () => {
    await file.noter(VISITE, NOTE);
    const bilan = await new Synchroniseur(file, () => Promise.reject(refus(422))).synchroniser();
    assert.equal(bilan.refusDuServeur, 422);
    assert.equal(bilan.horsLigne, false);
    assert.equal(bilan.restantes, 1);
  });

  it('sur un 409, renvoie une à une et donne un nouvel identifiant à la seule saisie fautive', async () => {
    await file.noter(VISITE, NOTE);
    await file.confirmer(VISITE, CONFIRMATION);
    const [premiere, fautive] = await file.enAttente();
    const bilan = await new Synchroniseur(file, async (lot) => {
      envoyes.push(lot);
      if (lot.some((saisie) => saisie.identifiantClient === fautive!.identifiantClient)) {
        throw refus(409);
      }
      return accuse(lot);
    }).synchroniser();
    assert.deepEqual(envoyes.map((lot) => lot.length), [2, 1, 1]);
    assert.equal(bilan.envoyees, 1);
    const [restante] = await file.enAttente();
    assert.notEqual(restante!.identifiantClient, fautive!.identifiantClient);
    assert.notEqual(restante!.identifiantClient, premiere!.identifiantClient);
    assert.equal(restante!.nature, 'CONFIRMATION_DE_SERVICE');
  });

  it('arrête l’envoi une à une au premier échec', async () => {
    await file.noter(VISITE, NOTE);
    await file.noter(VISITE, NOTE);
    let appels = 0;
    const bilan = await new Synchroniseur(file, async () => {
      appels += 1;
      throw appels === 1 ? refus(409) : new TypeError('Network request failed');
    }).synchroniser();
    assert.equal(appels, 2);
    assert.equal(bilan.horsLigne, true);
    assert.equal(bilan.restantes, 2);
  });

  it('ne lance qu’une synchronisation à la fois', async () => {
    await file.noter(VISITE, NOTE);
    let appels = 0;
    const synchroniseur = new Synchroniseur(file, async (lot) => {
      appels += 1;
      return accuse(lot);
    });
    const [a, b] = await Promise.all([synchroniseur.synchroniser(), synchroniseur.synchroniser()]);
    assert.equal(appels, 1);
    assert.deepEqual(a, b);
    assert.equal((await synchroniseur.synchroniser()).restantes, 0);
  });

  it('lit le code HTTP d’une erreur, ou rien pour une erreur de réseau', () => {
    assert.equal(statutDe(refus(403)), 403);
    assert.equal(statutDe(new TypeError('x')), null);
    assert.equal(statutDe(null), null);
  });
});
