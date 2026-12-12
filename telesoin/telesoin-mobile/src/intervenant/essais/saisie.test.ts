import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { ListesDeSaisie } from '../contrats';
import {
  basculerLaTache,
  construireConfirmation,
  construireNote,
  EntreeDeConfirmation,
  listesUtilisables,
  motifExige,
  periodeExigee,
  refus,
} from '../saisie';
import { libelles } from '../libelles';
import { PAQUET } from './doublures';

const LISTES: ListesDeSaisie = {
  statuts: [
    { id: 'realise', libelle: 'Réalisé', nature: 'REALISE', precisionExigee: false },
    { id: 'partiel', libelle: 'Partiellement réalisé', nature: 'PARTIELLEMENT_REALISE', precisionExigee: false },
    { id: 'non', libelle: 'Non réalisé', nature: 'NON_REALISE', precisionExigee: false },
  ],
  motifs: [
    { id: 'absent', libelle: 'Usager absent', nature: null, precisionExigee: false },
    { id: 'autre', libelle: 'Autre', nature: null, precisionExigee: true },
  ],
  typesDeNote: [{ id: 'visite', libelle: 'Visite à domicile', nature: null, precisionExigee: false }],
};

const ENTREE: EntreeDeConfirmation = {
  statut: 'realise',
  debut: '2026-11-20T09:00',
  fin: '2026-11-20T10:15',
  motif: null,
  precision: '',
};

describe('Listes de la saisie', () => {
  it('bloque la saisie d’un paquet sans listes, ou aux listes vides', () => {
    assert.equal(listesUtilisables(PAQUET), null);
    assert.equal(listesUtilisables({ ...PAQUET, listes: null }), null);
    assert.equal(listesUtilisables({ ...PAQUET, listes: { ...LISTES, statuts: [] } }), null);
    assert.equal(listesUtilisables({ ...PAQUET, listes: { ...LISTES, typesDeNote: [] } }), null);
    assert.equal(listesUtilisables({ ...PAQUET, listes: LISTES }), LISTES);
    assert.match(refus.sansListes, /impossible/);
  });

  it('ne demande la période que pour un service rendu, et le motif hors « réalisé »', () => {
    assert.equal(periodeExigee(LISTES.statuts[0]), true);
    assert.equal(periodeExigee(LISTES.statuts[1]), true);
    assert.equal(periodeExigee(LISTES.statuts[2]), false);
    assert.equal(periodeExigee({ ...LISTES.statuts[0]!, nature: null }), false);
    assert.equal(periodeExigee(undefined), false);
    assert.equal(motifExige(LISTES.statuts[0]), false);
    assert.equal(motifExige(LISTES.statuts[1]), true);
    assert.equal(motifExige(undefined), false);
  });
});

describe('Confirmation hors ligne', () => {
  it('confirme un service réalisé avec sa période et sa durée, sans motif', () => {
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, motif: 'absent', precision: 'x' }), {
      contenu: { statut: 'realise', debut: '2026-11-20T09:00', fin: '2026-11-20T10:15', dureeMinutes: 75,
        motif: null, precision: null, service: null, lieu: null, taches: [], modeDeRealisation: null },
    });
  });

  it('exige un statut connu', () => {
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, statut: null }), { erreur: refus.statut });
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, statut: 'inconnu' }), { erreur: refus.statut });
  });

  it('exige une période bien formée, la fin après le début', () => {
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, fin: '2026-11-20T08:00' }), { erreur: refus.periode });
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, debut: '9 h' }), { erreur: refus.periode });
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, fin: '' }), { erreur: refus.periode });
  });

  it('envoie le motif d’un service non réalisé, sans période', () => {
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, statut: 'non', debut: '', fin: '', motif: 'absent',
      precision: '  ' }), {
      contenu: { statut: 'non', debut: null, fin: null, dureeMinutes: null, motif: 'absent', precision: null,
        service: null, lieu: null, taches: [], modeDeRealisation: null },
    });
  });

  it('exige le motif d’un service qui n’est pas entièrement réalisé', () => {
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, statut: 'non' }), { erreur: refus.motif });
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, statut: 'partiel', motif: 'inconnu' }),
      { erreur: refus.motif });
  });

  it('exige la précision d’un motif qui la demande, et l’envoie', () => {
    const partiel = { ...ENTREE, statut: 'partiel', motif: 'autre' };
    assert.deepEqual(construireConfirmation(LISTES, partiel), { erreur: refus.precision });
    assert.deepEqual(construireConfirmation(LISTES, { ...partiel, precision: ' Douleur, visite écourtée ' }), {
      contenu: { statut: 'partiel', debut: '2026-11-20T09:00', fin: '2026-11-20T10:15', dureeMinutes: 75,
        motif: 'autre', precision: 'Douleur, visite écourtée', service: null, lieu: null, taches: [], modeDeRealisation: null },
    });
  });
});

describe('Mode de réalisation de la confirmation (addenda 3, Q19, US-623)', () => {
  const AVEC_MODES: ListesDeSaisie = {
    ...LISTES,
    modes: [
      { id: 'domicile', libelle: 'En présence, au domicile de l’usager', nature: null, precisionExigee: false },
      { id: 'visio', libelle: 'En visioconférence', nature: null, precisionExigee: false },
    ],
  };

  it('envoie le mode choisi d’un service rendu', () => {
    const construite = construireConfirmation(AVEC_MODES, { ...ENTREE, modeDeRealisation: 'visio' });
    assert.ok('contenu' in construite);
    assert.equal(construite.contenu.modeDeRealisation, 'visio');
  });

  it('sans mode choisi, il part non précisé', () => {
    const construite = construireConfirmation(AVEC_MODES, { ...ENTREE, modeDeRealisation: null });
    assert.ok('contenu' in construite);
    assert.equal(construite.contenu.modeDeRealisation, null);
  });

  it('refuse un mode hors de la liste emportée, ou tout mode sans liste (serveur antérieur)', () => {
    assert.deepEqual(construireConfirmation(AVEC_MODES, { ...ENTREE, modeDeRealisation: 'inconnu' }),
      { erreur: refus.mode });
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, modeDeRealisation: 'visio' }), { erreur: refus.mode });
  });

  it('un service non rendu ne porte pas de mode, même choisi', () => {
    const construite = construireConfirmation(AVEC_MODES, { ...ENTREE, statut: 'non', motif: 'absent',
      modeDeRealisation: 'visio' });
    assert.ok('contenu' in construite);
    assert.equal(construite.contenu.modeDeRealisation, null);
  });

  it('les libellés de l’écran nomment le mode et l’option non précisée', () => {
    assert.equal(libelles.modeDeRealisation, 'Mode de réalisation');
    assert.equal(libelles.modeNonPrecise, 'Non précisé');
  });
});

describe('Service, lieu et tâches de la confirmation (critère 7.1, US-620)', () => {
  const COMPLETES: ListesDeSaisie = {
    ...LISTES,
    services: [{ id: 'aide', libelle: 'Aide à domicile', nature: null, precisionExigee: false }],
    taches: [
      { id: 'bain', libelle: 'Bain assisté', nature: null, precisionExigee: false },
      { id: 'repas', libelle: 'Préparation du repas', nature: null, precisionExigee: false },
    ],
  };

  it('envoie le service choisi, le lieu nettoyé et les tâches connues, dans l’ordre de la liste', () => {
    const construite = construireConfirmation(COMPLETES, { ...ENTREE, service: 'aide', lieu: '  Chez sa fille ',
      taches: ['repas', 'retiree', 'bain', 'repas'] });
    assert.deepEqual(construite, {
      contenu: { statut: 'realise', debut: '2026-11-20T09:00', fin: '2026-11-20T10:15', dureeMinutes: 75,
        motif: null, precision: null, service: 'aide', lieu: 'Chez sa fille', taches: ['bain', 'repas'],
        modeDeRealisation: null },
    });
  });

  it('garde le service et le lieu du planifié quand rien n’est saisi', () => {
    const construite = construireConfirmation(COMPLETES, { ...ENTREE, service: null, lieu: '   ' });
    assert.ok('contenu' in construite);
    assert.equal(construite.contenu.service, null);
    assert.equal(construite.contenu.lieu, null);
    assert.deepEqual(construite.contenu.taches, []);
  });

  it('refuse un service hors de la liste emportée, ou tout service sans liste (serveur antérieur)', () => {
    assert.deepEqual(construireConfirmation(COMPLETES, { ...ENTREE, service: 'inconnu' }), { erreur: refus.service });
    assert.deepEqual(construireConfirmation(LISTES, { ...ENTREE, service: 'aide' }), { erreur: refus.service });
  });

  it('refuse un lieu de plus de 300 caractères; l’accepte à 300', () => {
    assert.deepEqual(construireConfirmation(COMPLETES, { ...ENTREE, lieu: 'x'.repeat(301) }), { erreur: refus.lieu });
    const juste = construireConfirmation(COMPLETES, { ...ENTREE, lieu: 'x'.repeat(300) });
    assert.ok('contenu' in juste);
    assert.equal(juste.contenu.lieu?.length, 300);
  });

  it('ne garde ni lieu ni tâches d’un service non rendu, mais garde son service', () => {
    const construite = construireConfirmation(COMPLETES, { ...ENTREE, statut: 'non', motif: 'absent', service: 'aide',
      lieu: 'Ailleurs', taches: ['bain'] });
    assert.ok('contenu' in construite);
    assert.equal(construite.contenu.service, 'aide');
    assert.equal(construite.contenu.lieu, null);
    assert.deepEqual(construite.contenu.taches, []);
  });

  it('sans tâches proposées, aucune tâche ne part', () => {
    const construite = construireConfirmation(LISTES, { ...ENTREE, taches: ['bain'] });
    assert.ok('contenu' in construite);
    assert.deepEqual(construite.contenu.taches, []);
  });

  it('l’option du service planifié le nomme quand le paquet le connaît', () => {
    assert.equal(libelles.servicePlanifie('Soins infirmiers'), 'Service planifié : Soins infirmiers');
    assert.equal(libelles.servicePlanifie(null), 'Service planifié');
  });

  it('coche puis décoche une tâche sans modifier la liste d’origine', () => {
    const origine: readonly string[] = ['bain'];
    assert.deepEqual(basculerLaTache(origine, 'repas'), ['bain', 'repas']);
    assert.deepEqual(basculerLaTache(origine, 'bain'), []);
    assert.deepEqual(origine, ['bain']);
  });
});

describe('Note hors ligne', () => {
  const NOTE = { type: 'visite', resume: ' Pansement refait. ', dureeMinutes: 30, realiseeA: '2026-11-20T14:00:00Z' };

  it('ne propose que les types reçus, et exige texte et durée', () => {
    assert.deepEqual(construireNote(LISTES, NOTE), {
      contenu: { type: 'visite', resume: 'Pansement refait.', dureeMinutes: 30, realiseeA: '2026-11-20T14:00:00Z' },
    });
    assert.deepEqual(construireNote(LISTES, { ...NOTE, type: 'autre-type' }), { erreur: refus.type });
    assert.deepEqual(construireNote(LISTES, { ...NOTE, type: null }), { erreur: refus.type });
    assert.deepEqual(construireNote(LISTES, { ...NOTE, resume: ' ' }), { erreur: refus.note });
    assert.deepEqual(construireNote(LISTES, { ...NOTE, dureeMinutes: 0 }), { erreur: refus.note });
    assert.deepEqual(construireNote(LISTES, { ...NOTE, dureeMinutes: 1.5 }), { erreur: refus.note });
  });
});
