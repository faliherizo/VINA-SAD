import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  correctionDuChamp,
  echeanceLisible,
  libelleDuGroupe,
  libellesDesTaches,
} from '../libelles-des-taches';
import {
  CorpsDeTransition,
  CorpsDOuverture,
  ETATS_OUVERTS,
  HEURE_DE_L_ECHEANCE,
  PortDesTaches,
  TacheDeLIntervenante,
  TransitionOfferte,
  compterLesTaches,
  grouperLesTaches,
  lireMesTachesOuvertes,
  ouvrirLaTache,
  personnesDeLaTournee,
  preparerLaTransition,
  preparerLOuverture,
} from '../taches';

const FUSEAU = 'America/Toronto';
const MAINTENANT = new Date('2026-12-07T14:00:00Z');

function tache(identifiant: string, echeance: string, enRetard = false): TacheDeLIntervenante {
  return {
    identifiant,
    usager: 'u-1',
    nomUsager: 'Tremblay, Louise',
    libelle: `Tâche ${identifiant}`,
    echeance,
    etat: 'A_FAIRE',
    libelleEtat: 'À faire',
    enRetard,
    transitions: [],
  };
}

const REALISER: TransitionOfferte = { code: 'realiser', libelle: 'Réalisée', motifExige: false, realisationExigee: true };
const REPORTER: TransitionOfferte = { code: 'reporter', libelle: 'Reportée', motifExige: true, realisationExigee: false };
const COMMENCER: TransitionOfferte = { code: 'commencer', libelle: 'Commencée', motifExige: false, realisationExigee: false };
const VIDE = { motif: '', constat: '', duree: '' };

describe('CE-01 — Groupement des tâches (5.6)', () => {
  it('range en retard, puis aujourd’hui, puis plus tard, chacun par échéance', () => {
    const groupes = grouperLesTaches([
      tache('demain', '2026-12-08T22:00:00Z'),
      tache('soir', '2026-12-07T22:00:00Z'),
      tache('retard-recent', '2026-12-06T22:00:00Z', true),
      tache('matin', '2026-12-07T15:00:00Z'),
      tache('retard-ancien', '2026-12-04T22:00:00Z', true),
    ], MAINTENANT, FUSEAU);
    assert.deepEqual(groupes.map((g) => [g.groupe, g.taches.map((t) => t.identifiant)]), [
      ['enRetard', ['retard-ancien', 'retard-recent']],
      ['aujourdhui', ['matin', 'soir']],
      ['plusTard', ['demain']],
    ]);
  });

  it('tient le jugement « en retard » du serveur, non l’horloge de l’appareil', () => {
    const [seul] = grouperLesTaches([tache('passee-a-jour', '2026-12-01T22:00:00Z', false)], MAINTENANT, FUSEAU);
    assert.equal(seul?.groupe, 'aujourdhui');
  });

  it('lit « aujourd’hui » au calendrier de l’établissement : 23 h à Toronto est encore le 7', () => {
    const [seul] = grouperLesTaches([tache('tard', '2026-12-08T04:00:00Z')], MAINTENANT, FUSEAU);
    assert.equal(seul?.groupe, 'aujourdhui');
  });

  it('ne rend aucun groupe vide, et rien pour une file vide', () => {
    assert.deepEqual(grouperLesTaches([], MAINTENANT, FUSEAU), []);
    assert.deepEqual(grouperLesTaches([tache('x', '2026-12-09T15:00:00Z')], MAINTENANT, undefined).map((g) => g.groupe),
      ['plusTard']);
  });
});

describe('CE-02 — Transition : ce qu’elle exige, rien de plus (5.6, 5.7)', () => {
  it('exige le motif d’une transition qui le demande', () => {
    assert.deepEqual(preparerLaTransition(REPORTER, { ...VIDE, motif: '   ' }), { valide: false, champ: 'motif' });
    assert.deepEqual(preparerLaTransition(REPORTER, { ...VIDE, motif: ' Usager absent ' }),
      { valide: true, corps: { motif: 'Usager absent' } });
  });

  it('exige la note de réalisation quand la transition achève la tâche', () => {
    assert.deepEqual(preparerLaTransition(REALISER, VIDE), { valide: false, champ: 'constat' });
    assert.deepEqual(preparerLaTransition(REALISER, { ...VIDE, constat: 'Commande passée' }),
      { valide: true, corps: { realisation: { constat: 'Commande passée' } } });
  });

  it('joint la durée en minutes si elle est saisie, et la refuse si elle n’est pas un nombre', () => {
    const corps: CorpsDeTransition = { realisation: { constat: 'Fait', dureeEnMinutes: 20 } };
    assert.deepEqual(preparerLaTransition(REALISER, { ...VIDE, constat: 'Fait', duree: ' 20 ' }), { valide: true, corps });
    assert.deepEqual(preparerLaTransition(REALISER, { ...VIDE, constat: 'Fait', duree: 'vingt' }),
      { valide: false, champ: 'duree' });
    assert.deepEqual(preparerLaTransition(REALISER, { ...VIDE, constat: 'Fait', duree: '1000' }),
      { valide: false, champ: 'duree' });
  });

  it('n’envoie ni motif ni réalisation qu’une transition n’exige pas', () => {
    assert.deepEqual(preparerLaTransition(COMMENCER, { motif: 'resté du choix précédent', constat: 'idem', duree: 'x' }),
      { valide: true, corps: {} });
  });
});

describe('CE-03 — Tâche ponctuelle (5.7)', () => {
  const SAISIE = { usager: 'u-1', libelle: ' Rappeler la pharmacie ', jour: '2026-12-09' };

  it('assigne la tâche à soi, échéance à la fin de la journée choisie', () => {
    const verdict = preparerLOuverture(SAISIE, 'isabelle.roy', MAINTENANT);
    const attendu: CorpsDOuverture = {
      usager: 'u-1',
      libelle: 'Rappeler la pharmacie',
      echeance: new Date(`2026-12-09T${HEURE_DE_L_ECHEANCE}:00`).toISOString(),
      assigneA: 'isabelle.roy',
    };
    assert.deepEqual(verdict, { valide: true, corps: attendu });
  });

  it('désigne le champ à corriger : personne, description, date mal formée, invalide ou passée', () => {
    assert.deepEqual(preparerLOuverture({ ...SAISIE, usager: '' }, 'moi', MAINTENANT), { valide: false, champ: 'usager' });
    assert.deepEqual(preparerLOuverture({ ...SAISIE, libelle: '  ' }, 'moi', MAINTENANT), { valide: false, champ: 'libelle' });
    for (const jour of ['9 déc.', '2026-13-45', '2026-12-01']) {
      assert.deepEqual(preparerLOuverture({ ...SAISIE, jour }, 'moi', MAINTENANT), { valide: false, champ: 'echeance' });
    }
  });
});

describe('CE-04 bis — Le compteur de la journée compte ce que « Mes tâches » montre (US-610)', () => {
  it('compte ses tâches ouvertes et celles en retard, au jugement du serveur', () => {
    // Sur la démonstration, le compteur d'équipe disait « 8 ouvertes · 3 en retard » devant un écran vide.
    const taches = [tache('a', '2026-12-01T22:00:00Z', true), tache('b', '2026-12-20T22:00:00Z'),
      tache('c', '2026-12-02T22:00:00Z', true)];
    assert.deepEqual(compterLesTaches(taches), { ouvertes: 3, enRetard: 2, aVoir: 0 });
    assert.deepEqual(compterLesTaches([]), { ouvertes: 0, enRetard: 0, aVoir: 0 });
  });

  it('compte à part celles qu’elle n’a pas encore ouvertes (US-632)', () => {
    const taches = [{ ...tache('a', '2026-12-01T22:00:00Z', true), aVoir: true }, tache('b', '2026-12-20T22:00:00Z'),
      { ...tache('c', '2026-12-02T22:00:00Z'), aVoir: false }];
    assert.deepEqual(compterLesTaches(taches), { ouvertes: 3, enRetard: 1, aVoir: 1 });
  });
});

describe('CE-04 bis — Ouvrir une tâche (US-632)', () => {
  function portQuiConsulte(echec?: Error): PortDesTaches & { consultees: string[] } {
    const consultees: string[] = [];
    return {
      consultees,
      mesTaches: async () => ({ elements: [] }),
      transiter: async () => undefined,
      ouvrir: async () => undefined,
      async consulter(identifiant: string) {
        if (echec) throw echec;
        consultees.push(identifiant);
      },
    };
  }

  it('consigne l’ouverture d’une tâche à voir, et elle cesse de l’être', async () => {
    const port = portQuiConsulte();
    assert.equal(await ouvrirLaTache(port, { ...tache('a', '2026-12-07T22:00:00Z'), aVoir: true }), true);
    assert.deepEqual(port.consultees, ['a']);
  });

  it('n’envoie rien pour une tâche déjà vue, ni pour un serveur qui ne dit pas « à voir »', async () => {
    const port = portQuiConsulte();
    assert.equal(await ouvrirLaTache(port, { ...tache('a', '2026-12-07T22:00:00Z'), aVoir: false }), false);
    assert.equal(await ouvrirLaTache(port, tache('b', '2026-12-07T22:00:00Z')), false);
    assert.deepEqual(port.consultees, []);
  });

  it('sans réseau, la tâche reste à voir : le compte ne prétend pas une ouverture non consignée', async () => {
    const port = portQuiConsulte(new Error('réseau'));
    assert.equal(await ouvrirLaTache(port, { ...tache('a', '2026-12-07T22:00:00Z'), aVoir: true }), false);
  });
});

describe('CE-04 — Lecture de ses tâches ouvertes', () => {
  it('lit chaque état ouvert à son nom et réunit les pages', async () => {
    const demandes: string[] = [];
    const port: PortDesTaches = {
      mesTaches: async (moi, etat) => {
        demandes.push(`${moi}:${etat}`);
        return { elements: [tache(etat, '2026-12-07T22:00:00Z')] };
      },
      transiter: async () => undefined,
      ouvrir: async () => undefined,
      consulter: async () => undefined,
    };
    const taches = await lireMesTachesOuvertes(port, 'isabelle.roy');
    assert.deepEqual(demandes, ETATS_OUVERTS.map((etat) => `isabelle.roy:${etat}`));
    assert.deepEqual(taches.map((t) => t.identifiant), ['A_FAIRE', 'EN_COURS']);
    await port.transiter('t', 'c', {});
    await port.ouvrir({ usager: 'u', libelle: 'l', echeance: 'e', assigneA: 'a' });
    await port.consulter('t');
  });
});

describe('CE-05 — Libellés de l’écran', () => {
  it('nomme chaque groupe et dit quoi corriger pour chaque champ', () => {
    assert.deepEqual(['enRetard', 'aujourdhui', 'plusTard'].map((g) => libelleDuGroupe(g as never)),
      ['En retard', "Aujourd'hui", 'Plus tard']);
    for (const champ of ['motif', 'constat', 'duree', 'libelle', 'echeance', 'usager'] as const) {
      assert.ok(correctionDuChamp(champ).length > 10, champ);
    }
    assert.equal(libellesDesTaches.aJour('08 h 12'), 'À jour à 08 h 12');
    assert.equal(libellesDesTaches.echeance('vendredi'), 'échéance vendredi');
    assert.equal(libellesDesTaches.etatActuel('À faire'), 'État : À faire');
  });

  it('écrit l’échéance du jour avec son heure, une autre avec sa date', () => {
    const local = new Date(2026, 11, 7, 9, 0);
    assert.equal(echeanceLisible(new Date(2026, 11, 7, 17, 0).toISOString(), local), "aujourd'hui 17 h");
    assert.equal(echeanceLisible(new Date(2026, 11, 7, 17, 30).toISOString(), local), "aujourd'hui 17 h 30");
    assert.match(echeanceLisible(new Date(2026, 11, 12, 17, 0).toISOString(), local), /12/);
  });
});

describe('CE-06 — Personnes de la tournée, pour une tâche ponctuelle', () => {
  it('rend chaque personne une fois, par nom', () => {
    assert.deepEqual(personnesDeLaTournee([
      { usager: 'u-2', nom: 'Gagnon, Roger' },
      { usager: 'u-1', nom: 'Côté, Gilles' },
      { usager: 'u-2', nom: 'Gagnon, Roger' },
    ]), [{ usager: 'u-1', nom: 'Côté, Gilles' }, { usager: 'u-2', nom: 'Gagnon, Roger' }]);
  });

  it('ne rend personne sans tournée', () => {
    assert.deepEqual(personnesDeLaTournee(undefined), []);
  });
});
