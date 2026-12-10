import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { PaquetDeTournee, VisiteDeTournee } from '../contrats';
import {
  INCERTITUDE_MAXIMALE_METRES,
  POSITIONS_PAR_ENVOI,
  PositionDeTournee,
  RangementDeLaTrace,
  RecueilDeLaTrace,
  confirmeesDe,
  releverPendantLaTournee,
  surLaGrille,
  tourneeEnCours,
} from '../trace-de-tournee';

const EXPIRE_A = '2026-11-25T05:00:00Z';
const NEUF_HEURES = new Date('2026-11-24T14:00:00Z');

function coffre(): RangementDeLaTrace & { garde: PositionDeTournee[] | null; echeances: (string | null)[] } {
  const c = {
    garde: null as PositionDeTournee[] | null,
    echeances: [] as (string | null)[],
    lire: async <T,>() => c.garde as T | null,
    ecrire: async (_entree: 'traceEnAttente', donnees: unknown, expireA: string | null) => {
      c.echeances.push(expireA);
      c.garde = donnees as PositionDeTournee[];
    },
  };
  return c;
}

function visite(occurrence: string, versionDuService = 0, annulee = false): VisiteDeTournee {
  return {
    occurrence, jour: '2026-11-24', debut: '09:00', fin: '10:00', mode: null, service: null, lieu: null, usager: null,
    annulee, versionDuService,
  };
}

function paquet(recueillie: boolean | null, visites: VisiteDeTournee[]): PaquetDeTournee {
  return {
    intervenant: 'inf.a', du: '2026-11-24', au: '2026-11-24', telechargeA: '2026-11-24T12:00:00Z', expireA: EXPIRE_A,
    visites, dossiers: [], fuseau: 'America/Toronto',
    ...(recueillie === null ? {} : { traceExecutee: { recueillie, pasMetres: 50 } }),
  };
}

const SUR_PLACE = { 'v-1': { surPlaceA: '2026-11-24T13:55:00Z', faites: [] } };

describe('US-605 — le tracé de la route exécutée sur l’appareil (critère 6.6, ADR-0207)', () => {
  it('CE-01 : éteint ou absent d’un serveur antérieur, rien ne se relève', () => {
    assert.equal(tourneeEnCours(paquet(false, [visite('v-1')]), SUR_PLACE, new Set(), NEUF_HEURES), false);
    assert.equal(tourneeEnCours(paquet(null, [visite('v-1')]), SUR_PLACE, new Set(), NEUF_HEURES), false);
    assert.equal(tourneeEnCours(null, SUR_PLACE, new Set(), NEUF_HEURES), false);
  });

  it('CE-02 : allumé, la tournée court de l’arrivée à la première visite à la confirmation de la dernière', () => {
    const duJour = paquet(true, [visite('v-1'), visite('v-2'), visite('v-3', 0, true)]);
    assert.equal(tourneeEnCours(duJour, {}, new Set(), NEUF_HEURES), false, 'pas encore sur place');
    assert.equal(tourneeEnCours(duJour, SUR_PLACE, new Set(), NEUF_HEURES), true);
    assert.equal(tourneeEnCours(duJour, SUR_PLACE, new Set(['v-1']), NEUF_HEURES), true, 'v-2 reste');
    assert.equal(tourneeEnCours(duJour, SUR_PLACE, new Set(['v-1', 'v-2']), NEUF_HEURES), false, 'tout est confirmé');
    const confirmeeAuServeur = paquet(true, [visite('v-1'), visite('v-2', 1)]);
    assert.equal(tourneeEnCours(confirmeeAuServeur, SUR_PLACE, new Set(['v-1']), NEUF_HEURES), false);
    assert.equal(tourneeEnCours(duJour, SUR_PLACE, new Set(), new Date('2026-11-25T14:00:00Z')), false, 'un autre jour');
  });

  it('CE-03 : chaque position est ramenée sur la grille, comme au serveur', () => {
    assert.deepEqual(surLaGrille(48.4489, -68.523, 50), surLaGrille(48.44895, -68.52305, 50));
    assert.notDeepEqual(surLaGrille(48.4489, -68.523, 50), surLaGrille(48.45, -68.523, 50));
    const [lat, lon] = surLaGrille(90, 180, 1000);
    assert.ok(lat <= 90 && lon <= 180);
  });

  it('CE-04 : une position trop incertaine ou sans incertitude n’est pas gardée; une case répétée non plus', async () => {
    const c = coffre();
    const recueil = new RecueilDeLaTrace(c, async () => undefined);
    assert.equal(await recueil.noter({ latitude: 48.4489, longitude: -68.523, precision: INCERTITUDE_MAXIMALE_METRES + 1 },
      50, NEUF_HEURES, EXPIRE_A), false);
    assert.equal(await recueil.noter({ latitude: 48.4489, longitude: -68.523, precision: null }, 50, NEUF_HEURES, EXPIRE_A),
      false);
    assert.equal(await recueil.noter({ latitude: 48.4489, longitude: -68.523, precision: -1 }, 50, NEUF_HEURES, EXPIRE_A),
      false);
    assert.equal(await recueil.noter({ latitude: 48.4489, longitude: -68.523, precision: 12 }, 50, NEUF_HEURES, EXPIRE_A),
      true);
    assert.equal(await recueil.noter({ latitude: 48.44891, longitude: -68.52301, precision: 12 }, 50,
      new Date(NEUF_HEURES.getTime() + 60_000), EXPIRE_A), false, 'même case');
    assert.equal(await recueil.noter({ latitude: 48.43, longitude: -68.54, precision: 30 }, 50,
      new Date(NEUF_HEURES.getTime() + 120_000), EXPIRE_A), true);
    const gardees = await recueil.enAttente();
    assert.equal(gardees.length, 2);
    assert.deepEqual([gardees[0]!.latitude, gardees[0]!.longitude], [...surLaGrille(48.4489, -68.523, 50)]);
    assert.equal(gardees[0]!.releveeA, NEUF_HEURES.toISOString());
    assert.deepEqual(c.echeances, [EXPIRE_A, EXPIRE_A], 'effacées avec le paquet');
  });

  it('CE-05 : reçues ou refusées parce que le recueil est éteint, elles quittent l’appareil; sans réseau, elles attendent', async () => {
    const c = coffre();
    const envois: (readonly PositionDeTournee[])[] = [];
    let issue: 'reseau' | 422 | 'ok' = 'reseau';
    const recueil = new RecueilDeLaTrace(c, async (lot) => {
      envois.push(lot);
      if (issue === 'reseau') throw new TypeError('fetch');
      if (issue === 422) throw Object.assign(new Error('Envoi refusé (422)'), { statut: 422 });
    });
    assert.equal(await recueil.envoyer(EXPIRE_A), 0, 'rien à envoyer');
    await recueil.noter({ latitude: 48.4489, longitude: -68.523, precision: 12 }, 50, NEUF_HEURES, EXPIRE_A);

    assert.equal(await recueil.envoyer(EXPIRE_A), 0);
    assert.equal((await recueil.enAttente()).length, 1, 'gardée pour la prochaine fois');
    issue = 422;
    assert.equal(await recueil.envoyer(EXPIRE_A), 1);
    assert.equal((await recueil.enAttente()).length, 0, 'éteint au serveur : rien ne reste');
    await recueil.noter({ latitude: 48.43, longitude: -68.54, precision: 12 }, 50, NEUF_HEURES, EXPIRE_A);
    issue = 'ok';
    assert.equal(await recueil.envoyer(EXPIRE_A), 1);
    assert.equal((await recueil.enAttente()).length, 0);
    assert.equal(envois.length, 3);
  });

  it('CE-06 : un lot se borne à ce que le serveur accepte; le reste part la fois suivante', async () => {
    const c = coffre();
    c.garde = Array.from({ length: POSITIONS_PAR_ENVOI + 3 }, (_, rang) => ({
      releveeA: new Date(NEUF_HEURES.getTime() + rang * 1000).toISOString(), latitude: 48, longitude: -68, precisionMetres: 5,
    }));
    const tailles: number[] = [];
    const recueil = new RecueilDeLaTrace(c, async (lot) => { tailles.push(lot.length); });
    assert.equal(await recueil.envoyer(EXPIRE_A), POSITIONS_PAR_ENVOI);
    assert.equal(await recueil.envoyer(EXPIRE_A), 3);
    assert.deepEqual(tailles, [POSITIONS_PAR_ENVOI, 3]);
  });

  it('CE-07 : le relevé n’a lieu que pendant la tournée, et seulement si l’appareil donne une position', async () => {
    const c = coffre();
    const recueil = new RecueilDeLaTrace(c, async () => undefined);
    let releves = 0;
    const relever = async () => {
      releves += 1;
      return { latitude: 48.4489, longitude: -68.523, precision: 10 };
    };
    const enCours = { paquet: paquet(true, [visite('v-1')]), visites: SUR_PLACE, confirmees: new Set<string>() };
    assert.equal(await releverPendantLaTournee(recueil, { ...enCours, paquet: paquet(false, [visite('v-1')]) }, relever,
      NEUF_HEURES), false);
    assert.equal(await releverPendantLaTournee(recueil, { ...enCours, confirmees: new Set(['v-1']) }, relever, NEUF_HEURES),
      false);
    assert.equal(releves, 0, 'hors tournée, l’appareil ne demande même pas la position');
    assert.equal(await releverPendantLaTournee(recueil, enCours, async () => null, NEUF_HEURES), false);
    assert.equal(await releverPendantLaTournee(recueil, enCours, relever, NEUF_HEURES), true);
    assert.equal(releves, 1);
  });

  it('CE-08 : les visites confirmées sont celles des confirmations saisies, envoyées ou non', () => {
    assert.deepEqual(confirmeesDe([
      { nature: 'CONFIRMATION_DE_SERVICE', occurrence: 'v-1' },
      { nature: 'NOTE_D_INTERVENTION', occurrence: 'v-2' },
    ]), new Set(['v-1']));
  });
});
