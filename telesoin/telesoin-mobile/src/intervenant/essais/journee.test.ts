import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { PaquetDeTournee, VisiteDeTournee } from '../contrats';
import {
  PortDeLaJournee,
  RepereDuJour,
  changementsDepuis,
  compterLesVisites,
  lireLesCompteurs,
  momentDeLEtablissement,
  nomDeLaPersonne,
  prochaineVisite,
  repereAJour,
  repereDe,
} from '../journee';
import { heureDite, libellesDeLaJournee, phraseDuChangement } from '../libelles-de-la-journee';
import { HorlogeReglable, PAQUET, VISITE, coffreChiffre } from './doublures';

const JOUR = '2026-11-20';
const A = (heure: string) => ({ jour: JOUR, heure });

/** Le paquet d'essai : occ-1 à 9 h, occ-2 à 13 h, une visite annulée à 11 h, et occ-3 le lendemain. */
const ANNULEE: VisiteDeTournee = { ...VISITE, occurrence: 'occ-annulee', debut: '11:00', fin: '11:30', annulee: true };
const JOURNEE: PaquetDeTournee = { ...PAQUET, visites: [...PAQUET.visites, ANNULEE] };

describe('CE-01 — Le moment au calendrier de l’établissement', () => {
  it('lit le jour et l’heure au fuseau de l’établissement', () => {
    assert.deepEqual(momentDeLEtablissement(new Date('2026-11-21T03:30:00Z'), 'America/Toronto'),
      { jour: '2026-11-20', heure: '22:30' });
    assert.deepEqual(momentDeLEtablissement(new Date('2026-11-20T05:05:00Z'), 'America/Toronto'),
      { jour: '2026-11-20', heure: '00:05' });
  });

  it('se replie sur l’heure de l’appareil sans fuseau ou avec un fuseau inconnu', () => {
    const instant = new Date(2026, 10, 20, 8, 7);
    assert.deepEqual(momentDeLEtablissement(instant, undefined), { jour: '2026-11-20', heure: '08:07' });
    assert.deepEqual(momentDeLEtablissement(instant, 'Pas/Un_Fuseau'), { jour: '2026-11-20', heure: '08:07' });
  });
});

describe('CE-02 — Prochaine visite et compte des visites (6.4)', () => {
  it('rend la visite en cours ou la suivante, jamais une annulée ni une finie', () => {
    assert.equal(prochaineVisite(JOURNEE, A('07:00'))?.occurrence, 'occ-1');
    assert.equal(prochaineVisite(JOURNEE, A('09:30'))?.occurrence, 'occ-1');
    assert.equal(prochaineVisite(JOURNEE, A('10:00'))?.occurrence, 'occ-2');
    assert.equal(prochaineVisite(JOURNEE, A('13:30')), null);
    assert.equal(prochaineVisite(JOURNEE, { jour: '2026-11-22', heure: '07:00' }), null);
  });

  it('compte les visites maintenues du jour et celles à venir', () => {
    assert.deepEqual(compterLesVisites(JOURNEE, A('07:00')), { total: 2, aVenir: 2 });
    assert.deepEqual(compterLesVisites(JOURNEE, A('10:00')), { total: 2, aVenir: 1 });
    assert.deepEqual(compterLesVisites(JOURNEE, { jour: '2026-11-21', heure: '07:00' }), { total: 0, aVenir: 0 });
  });

  it('nomme la personne visitée, et personne pour une visite sans dossier emporté', () => {
    assert.equal(nomDeLaPersonne(JOURNEE, VISITE), 'Gagnon, Rita');
    assert.equal(nomDeLaPersonne(JOURNEE, { ...VISITE, usager: null }), null);
  });
});

describe('CE-03 — Changements depuis le premier paquet du jour (6.5)', () => {
  const repere = repereDe(JOURNEE, JOUR);

  it('le repère garde les visites du jour seulement, dans l’ordre', () => {
    assert.deepEqual(repere.visites.map((visite) => visite.occurrence), ['occ-1', 'occ-annulee', 'occ-2']);
  });

  it('ne signale rien sans repère, ni avec le repère d’un autre jour', () => {
    assert.deepEqual(changementsDepuis(null, JOURNEE, JOUR), []);
    assert.deepEqual(changementsDepuis({ ...repere, jour: '2026-11-19' }, JOURNEE, JOUR), []);
    assert.deepEqual(changementsDepuis(repere, JOURNEE, JOUR), []);
  });

  it('signale ajout, retrait, déplacement et annulation, dans l’ordre de l’horaire', () => {
    const apres: PaquetDeTournee = {
      ...JOURNEE,
      visites: [
        { ...VISITE, debut: '15:30', fin: '16:30' },
        { ...VISITE, occurrence: 'occ-2', debut: '13:00', fin: '13:30', usager: 'usager-2', annulee: true },
        { ...VISITE, occurrence: 'occ-nouvelle', debut: '10:40', fin: '11:00', usager: 'usager-3' },
        { ...VISITE, occurrence: 'occ-3', jour: '2026-11-21' },
      ],
    };
    assert.deepEqual(changementsDepuis(repere, apres, JOUR), [
      { nature: 'ajoutee', occurrence: 'occ-nouvelle', usager: 'usager-3', debut: '10:40' },
      { nature: 'retiree', occurrence: 'occ-annulee', usager: 'usager-1', debut: '11:00' },
      { nature: 'annulee', occurrence: 'occ-2', usager: 'usager-2', debut: '13:00' },
      { nature: 'deplacee', occurrence: 'occ-1', usager: 'usager-1', debut: '15:30', avant: '09:00' },
    ]);
  });
});

describe('CE-04 — Repère rangé au coffre, chiffré, échu avec le paquet', () => {
  it('range le repère du premier paquet du jour, puis le relit tel quel', async () => {
    const horloge = new HorlogeReglable(new Date('2026-11-20T12:00:00Z'));
    const { coffre } = coffreChiffre(horloge);
    const premier = await repereAJour(coffre, JOURNEE, JOUR);
    const modifie: PaquetDeTournee = { ...JOURNEE, visites: [VISITE] };
    assert.deepEqual(await repereAJour(coffre, modifie, JOUR), premier);
  });

  it('remplace le repère d’un autre jour, et l’oublie à l’échéance du paquet', async () => {
    const horloge = new HorlogeReglable(new Date('2026-11-20T12:00:00Z'));
    const { coffre } = coffreChiffre(horloge);
    const ancien: RepereDuJour = { jour: '2026-11-19', visites: [] };
    await coffre.ecrire('repereDuJour', ancien, null);
    assert.equal((await repereAJour(coffre, JOURNEE, JOUR)).jour, JOUR);
    horloge.avancer(2 * 24 * 3600 * 1000);
    assert.equal(await coffre.lire('repereDuJour'), null);
  });

  it('l’effacement complet emporte le repère', async () => {
    const { coffre } = coffreChiffre(new HorlogeReglable(new Date('2026-11-20T12:00:00Z')));
    await repereAJour(coffre, JOURNEE, JOUR);
    await coffre.effacerTout();
    assert.equal(await coffre.lire('repereDuJour'), null);
  });
});

describe('CE-05 — Compteurs du serveur, chacun pour soi (5.6, 4.8, 10.1)', () => {
  const tout: PortDeLaJournee = {
    compteursDesTaches: async (moi) => (moi === 'inf.roy' ? { ouvertes: 3, enRetard: 1, aVoir: 1 } : { ouvertes: 0, enRetard: 0, aVoir: 0 }),
    documentsATraiter: async () => [{}, {}],
    echanges: async () => ({ nonLus: 4 }),
  };

  it('lit les trois compteurs', async () => {
    assert.deepEqual(await lireLesCompteurs(tout, 'inf.roy'), {
      taches: { ouvertes: 3, enRetard: 1, aVoir: 1 }, aSigner: 2, nonLus: 4,
    });
  });

  it('un compteur en panne vaut null, les autres restent', async () => {
    const panne = () => Promise.reject(new TypeError('Network request failed'));
    assert.deepEqual(await lireLesCompteurs({ ...tout, documentsATraiter: panne }, 'inf.roy'),
      { taches: { ouvertes: 3, enRetard: 1, aVoir: 1 }, aSigner: null, nonLus: 4 });
    assert.deepEqual(await lireLesCompteurs({ compteursDesTaches: panne, documentsATraiter: panne, echanges: panne }, 'inf.roy'),
      { taches: null, aSigner: null, nonLus: null });
  });
});

describe('CE-06 — Libellés de la journée', () => {
  it('dit l’heure comme on la dit, et chaque changement en une ligne', () => {
    assert.equal(heureDite('09:00'), '9 h');
    assert.equal(heureDite('10:40'), '10 h 40');
    assert.equal(phraseDuChangement({ nature: 'deplacee', occurrence: 'o', usager: 'u', debut: '15:30', avant: '09:00' },
      'Gagnon, Rita'), '15 h 30 · visite déplacée (était à 9 h) — Gagnon, Rita');
    assert.equal(phraseDuChangement({ nature: 'ajoutee', occurrence: 'o', usager: null, debut: '10:40' }, null),
      '10 h 40 · visite ajoutée');
    assert.equal(phraseDuChangement({ nature: 'retiree', occurrence: 'o', usager: null, debut: '11:00' }, null),
      '11 h · visite retirée');
    assert.equal(phraseDuChangement({ nature: 'annulee', occurrence: 'o', usager: null, debut: '13:00' }, null),
      '13 h · visite annulée');
  });

  it('accorde les compteurs et dit l’absence', () => {
    const l = libellesDeLaJournee;
    assert.equal(l.visitesDetail(6, 4), "6 aujourd'hui · 4 à venir");
    assert.equal(l.tachesDetail(3, 1), '3 ouvertes · 1 en retard');
    assert.equal(l.tachesDetail(3, 0), '3 ouvertes');
    assert.equal(l.tachesDetail(1, 0), '1 ouverte');
    assert.equal(l.tachesDetail(3, 1, 2), '2 à voir · 3 ouvertes · 1 en retard', 'US-632 : celles jamais ouvertes');
    assert.equal(l.tachesDetail(3, 0, 0), '3 ouvertes');
    assert.deepEqual([0, 1, 2].map(l.aSignerDetail), ['Rien à signer', '1 document en attente', '2 documents en attente']);
    assert.deepEqual([0, 1, 2].map(l.messagesDetail), ['Aucun non lu', '1 non lu', '2 non lus']);
    assert.equal(l.prochaine('9 h'), 'Prochaine visite · 9 h');
    assert.equal(l.consigne('chien'), '⚠ Consigne : chien');
  });
});
