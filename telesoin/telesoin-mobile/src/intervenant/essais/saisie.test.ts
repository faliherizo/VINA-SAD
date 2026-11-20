import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { ListesDeSaisie } from '../contrats';
import {
  construireConfirmation,
  construireNote,
  EntreeDeConfirmation,
  listesUtilisables,
  motifExige,
  periodeExigee,
  refus,
} from '../saisie';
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
        motif: null, precision: null },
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
      contenu: { statut: 'non', debut: null, fin: null, dureeMinutes: null, motif: 'absent', precision: null },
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
        motif: 'autre', precision: 'Douleur, visite écourtée' },
    });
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
