import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import {
  ProchaineVisite,
  heureEnClair,
  jourEnClair,
  libellesDeLAccueil,
  lignesAFaire,
  phraseDeLAnnulation,
  phraseDesMessages,
  quandDeLaVisite,
  quiDeLaVisite,
  quoiDeLaVisite,
  visitesALAccueil,
} from '../accueil';

const visite = (jour: string, vers: string, autres: Partial<ProchaineVisite> = {}): ProchaineVisite => ({
  identifiant: `${jour}-${vers}`, jour, vers, dureeMinutes: 45, service: 'Soins infirmiers',
  mode: 'Visite à domicile', deplacee: false, annulee: false, ...autres,
});

const AUJOURDHUI = '2026-11-23';

describe('Accueil de la personne suivie (US-594, M11)', () => {
  it('CE-01 : la prochaine visite est la première maintenue; les annulées avant elle sont dites, les suivantes gardées', () => {
    const annulee = visite('2026-11-24', '09:00', { annulee: true });
    const maintenue = visite('2026-11-25', '13:30');
    const plusTard = visite('2026-11-26', '09:00');
    const annuleeApres = visite('2026-11-27', '09:00', { annulee: true });

    assert.deepEqual(visitesALAccueil([annulee, maintenue, annuleeApres, plusTard]),
      { prochaine: maintenue, annuleesAvant: [annulee], suivantes: [plusTard] });
    assert.deepEqual(visitesALAccueil([]), { prochaine: null, annuleesAvant: [], suivantes: [] });
    assert.deepEqual(visitesALAccueil([annulee]), { prochaine: null, annuleesAvant: [annulee], suivantes: [] });
  });

  it('CE-02 : le jour et l’heure se disent en clair', () => {
    assert.equal(jourEnClair('2026-11-23', AUJOURDHUI), 'aujourd’hui');
    assert.equal(jourEnClair('2026-11-24', AUJOURDHUI), 'demain');
    assert.equal(jourEnClair('2026-11-25', AUJOURDHUI), 'mercredi 25 novembre');
    assert.equal(jourEnClair('2027-01-01', '2026-12-31'), 'demain');
    assert.equal(jourEnClair('2027-03-01', AUJOURDHUI), 'lundi 1 mars');
    assert.equal(heureEnClair('09:00'), '9 h');
    assert.equal(heureEnClair('13:30'), '13 h 30');
  });

  it('CE-03 : quand, quoi, qui — le métier, ou « à confirmer » tant que personne n’est assigné', () => {
    const lue = visite('2026-11-24', '09:00', { profession: 'Infirmière ou infirmier' });
    assert.equal(quandDeLaVisite(lue, AUJOURDHUI), 'Demain, vers 9 h');
    assert.equal(quandDeLaVisite(visite('2026-11-23', '13:30'), AUJOURDHUI), 'Aujourd’hui, vers 13 h 30');
    assert.equal(quoiDeLaVisite(lue), 'Soins infirmiers · Visite à domicile · 45 min');
    assert.equal(quiDeLaVisite(lue), 'Infirmière ou infirmier');
    assert.equal(quiDeLaVisite(visite('2026-11-24', '09:00')), libellesDeLAccueil.aConfirmer);
  });

  it('CE-04 : une visite annulée est écrite, jamais signalée par la seule couleur', () => {
    assert.equal(phraseDeLAnnulation(visite('2026-11-24', '09:00', { annulee: true }), AUJOURDHUI),
      'La visite de demain, vers 9 h, est annulée.');
  });

  it('CE-05 : ce qui est attendu aujourd’hui, le retard écrit', () => {
    assert.deepEqual(lignesAFaire([
      { identifiant: 't1', parametre: 'TENSION', libelle: 'Tension', unite: 'mmHg', echeance: '', enRetard: true },
      { identifiant: 't2', parametre: 'POIDS', libelle: 'Poids', unite: 'kg', echeance: '', enRetard: false },
    ] as never), ['Tension — en retard', 'Poids']);
    assert.deepEqual(lignesAFaire([]), []);
  });

  it('CE-06 : les messages non lus, au singulier comme au pluriel', () => {
    assert.equal(phraseDesMessages(0), libellesDeLAccueil.aucunMessage);
    assert.equal(phraseDesMessages(1), '1 nouveau message');
    assert.equal(phraseDesMessages(3), '3 nouveaux messages');
    assert.equal(libellesDeLAccueil.toutesMesVisites(4), 'Toutes mes visites (4)');
  });
});
