import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { CorpsDeTransition, PortDesTaches, TacheDeLIntervenante } from '../taches';
import {
  LectureGardee,
  RangementDesTaches,
  TransitionEnAttente,
  envoyerLesChangementsEnAttente,
  garderLaLecture,
  lectureGardee,
  tachesAMontrer,
  transiterOuGarder,
  transitionsEnAttente,
} from '../taches-hors-ligne';

class RefusDuServeur extends Error {
  constructor(readonly statut: number) {
    super(`refus ${statut}`);
  }
}

const SANS_RESEAU = new TypeError('Network request failed');

function coffre(): RangementDesTaches & { entrees: Map<string, unknown> } {
  const entrees = new Map<string, unknown>();
  return {
    entrees,
    async lire<T>(entree: string) {
      return (entrees.get(entree) as T | undefined) ?? null;
    },
    async ecrire(entree: string, donnees: unknown) {
      entrees.set(entree, donnees);
    },
  };
}

/** Le port des tâches : chaque appel à `transiter` rend l'issue suivante de la liste. */
function port(issues: readonly (Error | null)[]): PortDesTaches & { appels: string[] } {
  const appels: string[] = [];
  let rang = 0;
  return {
    appels,
    mesTaches: async () => ({ elements: [] }),
    compteurs: async () => ({ ouvertes: 0, enRetard: 0, faitesTrenteJours: 0 }),
    ouvrir: async () => undefined,
    async transiter(identifiant: string, code: string, _corps: CorpsDeTransition) {
      appels.push(`${identifiant}:${code}`);
      const issue = issues[rang] ?? null;
      rang += 1;
      if (issue) throw issue;
    },
  };
}

const changement = (tache: string, code = 'TERMINER', libelleTransition = 'Terminer'): TransitionEnAttente => ({
  tache, libelleTache: `Tâche ${tache}`, code, libelleTransition, corps: { realisation: { constat: 'Fait' } },
  demandeeLe: '2026-12-07T15:00:00.000Z',
});

const tache = (identifiant: string): TacheDeLIntervenante => ({
  identifiant, usager: 'u-1', nomUsager: 'Tremblay, Louise', libelle: `Tâche ${identifiant}`,
  echeance: '2026-12-07T22:00:00.000Z', etat: 'A_FAIRE', libelleEtat: 'À faire', enRetard: false,
  transitions: [{ code: 'TERMINER', libelle: 'Terminer', motifExige: false, realisationExigee: true }],
});

describe('Tâches de l’intervenante hors ligne (US-597; Devis 5.6, 6.8; addenda 2, Q10)', () => {
  it('HL-01 : avec réseau, le changement part et rien ne reste au coffre', async () => {
    const rangement = coffre();
    const issue = await transiterOuGarder(port([null]), rangement, changement('t1'));
    assert.deepEqual(issue, { issue: 'envoye' });
    assert.deepEqual(await transitionsEnAttente(rangement), []);
  });

  it('HL-02 : sans réseau, le changement se garde au coffre, dans l’ordre des demandes', async () => {
    const rangement = coffre();
    assert.deepEqual(await transiterOuGarder(port([SANS_RESEAU]), rangement, changement('t1')), { issue: 'en-attente' });
    assert.deepEqual(await transiterOuGarder(port([SANS_RESEAU]), rangement, changement('t2')), { issue: 'en-attente' });
    assert.deepEqual((await transitionsEnAttente(rangement)).map((c) => c.tache), ['t1', 't2']);
  });

  it('HL-03 : un refus du serveur n’est pas gardé — le renvoyer n’y changerait rien', async () => {
    const rangement = coffre();
    const refus = new RefusDuServeur(409);
    const issue = await transiterOuGarder(port([refus]), rangement, changement('t1'));
    assert.deepEqual(issue, { issue: 'refuse', erreur: refus });
    assert.deepEqual(await transitionsEnAttente(rangement), []);
  });

  it('HL-04 : au retour du réseau, les changements partent dans l’ordre; un refusé est dit, non renvoyé', async () => {
    const rangement = coffre();
    await rangement.ecrire('transitionsEnAttente', [changement('t1'), changement('t2'), changement('t3')]);
    const serveur = port([null, new RefusDuServeur(409), null]);
    const bilan = await envoyerLesChangementsEnAttente(serveur, rangement);
    assert.deepEqual(serveur.appels, ['t1:TERMINER', 't2:TERMINER', 't3:TERMINER']);
    assert.equal(bilan.envoyes, 2);
    assert.deepEqual(bilan.refuses.map((c) => c.libelleTache), ['Tâche t2']);
    assert.equal(bilan.enAttente, 0);
    assert.deepEqual(await transitionsEnAttente(rangement), []);
  });

  it('HL-05 : le réseau manque encore — la suite attend, rien ne se perd ni ne part dans le désordre', async () => {
    const rangement = coffre();
    await rangement.ecrire('transitionsEnAttente', [changement('t1'), changement('t2'), changement('t3')]);
    const bilan = await envoyerLesChangementsEnAttente(port([null, SANS_RESEAU]), rangement);
    assert.deepEqual(bilan, { envoyes: 1, refuses: [], enAttente: 2 });
    assert.deepEqual((await transitionsEnAttente(rangement)).map((c) => c.tache), ['t2', 't3']);

    const vide = coffre();
    assert.deepEqual(await envoyerLesChangementsEnAttente(port([]), vide), { envoyes: 0, refuses: [], enAttente: 0 });
    assert.equal(vide.entrees.has('transitionsEnAttente'), false);
  });

  it('HL-06 : la dernière lecture se garde avec son heure; une tâche dont un changement attend n’offre plus de transition', async () => {
    const rangement = coffre();
    assert.equal(await lectureGardee(rangement), null);
    const lecture: LectureGardee = { taches: [tache('t1'), tache('t2')], lueLe: '2026-12-07T14:30:00.000Z' };
    await garderLaLecture(rangement, lecture);
    assert.deepEqual(await lectureGardee(rangement), lecture);

    const montrees = tachesAMontrer(lecture.taches, [changement('t1', 'COMMENCER', 'Commencer'), changement('t1')]);
    assert.equal(montrees[0]?.changementEnAttente, 'Terminer');
    assert.deepEqual(montrees[0]?.transitions, []);
    assert.equal(montrees[1]?.changementEnAttente, null);
    assert.equal(montrees[1]?.transitions.length, 1);
  });
});
