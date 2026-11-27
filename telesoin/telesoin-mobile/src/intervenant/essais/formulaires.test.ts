import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { questionsPosees } from '../../local/parcours';
import { FormulaireDeTournee } from '../contrats';
import { FileDeSaisies } from '../file-de-saisies';
import {
  ajouterUneLigne, basculerUnChoix, codesChoisis, construireFormulaire, etatSurCetAppareil, evaluerLaVisite,
  formulairesDe, jourDeLEtablissement, mentionDuDossier, preremplissagesDe, questionsDeLaSection,
  reponsesPreremplies, retirerLaDerniereLigne,
} from '../formulaires';
import { joursDepuisEpoque } from '../langage/valeurs';
import { libelleDeLaNature, lignesDeLElement } from '../libelles';
import { coffreChiffre, HorlogeReglable, identifiantsSuivis, PAQUET, VISITE } from './doublures';

const FORMULAIRE: FormulaireDeTournee = {
  code: 'CHUTES', numeroVersion: 3, titre: 'Risque de chute', remplissable: true,
  questions: [
    { code: 'Q1', libelle: 'Chute récente?', type: 'OUI_NON', choix: [], obligatoire: true },
    { code: 'Q2', libelle: 'Combien?', type: 'NUMERIQUE', choix: [], obligatoire: true,
      condition: { codeQuestion: 'Q1', valeursAttendues: ['OUI'] } },
    { code: 'Q3', libelle: 'Remarque', type: 'TEXTE', choix: [], obligatoire: false },
  ],
};

const AIDES = [{ code: 'CANNE', libelle: 'Canne' }, { code: 'MARCHETTE', libelle: 'Marchette' },
  { code: 'FAUTEUIL', libelle: 'Fauteuil' }];

/** ADR-0129 : une date et un choix multiple, remplis hors ligne. */
const VISITE_A_DOMICILE: FormulaireDeTournee = {
  code: 'VISITE', numeroVersion: 1, titre: 'Visite à domicile', remplissable: true,
  questions: [
    { code: 'CHUTE_LE', libelle: 'Dernière chute', type: 'DATE', choix: [], obligatoire: true },
    { code: 'AIDES', libelle: 'Aides', type: 'CHOIX_MULTIPLE', choix: AIDES, obligatoire: false },
  ],
};

describe('Formulaires de la tournée hors ligne (6.8)', () => {
  it('offre ceux de l’usager visité; aucun d’un serveur antérieur', () => {
    assert.deepEqual(formulairesDe(PAQUET, VISITE), []);
    const paquet = { ...PAQUET, formulaires: [FORMULAIRE, { ...FORMULAIRE, code: 'AUTRE' }],
      dossiers: PAQUET.dossiers.map((dossier) => ({ ...dossier, formulaires: ['CHUTES'] })) };
    assert.deepEqual(formulairesDe(paquet, VISITE).map((un) => un.code), ['CHUTES']);
    assert.deepEqual(formulairesDe(paquet, { ...VISITE, usager: 'inconnu' }), []);
  });

  it('suit le parcours et ne garde que les réponses aux questions posées', () => {
    assert.deepEqual(questionsPosees(FORMULAIRE.questions, {}).map((question) => question.code), ['Q1', 'Q3']);
    assert.deepEqual(construireFormulaire(FORMULAIRE, { Q1: 'NON', Q2: '4', Q3: '  ' }),
      { contenu: { code: 'CHUTES', numeroVersion: 3, reponses: { Q1: 'NON' } } });
    assert.deepEqual(construireFormulaire(FORMULAIRE, { Q1: 'OUI', Q2: ' 2,5 ' }),
      { contenu: { code: 'CHUTES', numeroVersion: 3, reponses: { Q1: 'OUI', Q2: '2,5' } } });
  });

  it('dit ce qui manque ou ne se lit pas', () => {
    assert.deepEqual(construireFormulaire(FORMULAIRE, { Q1: 'OUI' }),
      { erreur: 'Répondez aux questions obligatoires : Combien?' });
    assert.deepEqual(construireFormulaire(FORMULAIRE, { Q1: 'OUI', Q2: 'deux' }),
      { erreur: 'Écrivez un nombre à : Combien?' });
  });

  it('coche et décoche un choix multiple dans l’ordre des choix offerts (ADR-0129)', () => {
    assert.equal(basculerUnChoix('', 'FAUTEUIL', AIDES), 'FAUTEUIL');
    assert.equal(basculerUnChoix('FAUTEUIL', 'CANNE', AIDES), 'CANNE,FAUTEUIL');
    assert.equal(basculerUnChoix('CANNE,FAUTEUIL', 'CANNE', AIDES), 'FAUTEUIL');
    assert.deepEqual(codesChoisis(' CANNE , ,MARCHETTE'), ['CANNE', 'MARCHETTE']);
  });

  it('accepte une date qui existe et des choix offerts, tels que le serveur les lit (ADR-0129)', () => {
    assert.deepEqual(construireFormulaire(VISITE_A_DOMICILE, { CHUTE_LE: ' 2024-02-29 ', AIDES: 'CANNE,MARCHETTE' }),
      { contenu: { code: 'VISITE', numeroVersion: 1, reponses: { CHUTE_LE: '2024-02-29', AIDES: 'CANNE,MARCHETTE' } } });
    assert.deepEqual(construireFormulaire(VISITE_A_DOMICILE, { CHUTE_LE: '2027-03-01', AIDES: '' }),
      { contenu: { code: 'VISITE', numeroVersion: 1, reponses: { CHUTE_LE: '2027-03-01' } } });
  });

  it('dit quelle date ou quel choix ne se lit pas (ADR-0129)', () => {
    const date = 'Écrivez une date qui existe, au format AAAA-MM-JJ, à : Dernière chute';
    assert.deepEqual(construireFormulaire(VISITE_A_DOMICILE, { CHUTE_LE: '2027-02-30' }), { erreur: date });
    assert.deepEqual(construireFormulaire(VISITE_A_DOMICILE, { CHUTE_LE: '01/03/2027' }), { erreur: date });
    assert.deepEqual(construireFormulaire(VISITE_A_DOMICILE, { CHUTE_LE: '2027-13-01' }), { erreur: date });
    const choix = 'Cochez seulement des choix offerts à : Aides';
    assert.deepEqual(construireFormulaire(VISITE_A_DOMICILE, { CHUTE_LE: '2027-03-01', AIDES: 'CANNE,BEQUILLE' }),
      { erreur: choix });
    assert.deepEqual(construireFormulaire(VISITE_A_DOMICILE, { CHUTE_LE: '2027-03-01', AIDES: 'CANNE,CANNE' }),
      { erreur: choix });
    assert.deepEqual(construireFormulaire(VISITE_A_DOMICILE, { CHUTE_LE: '2027-03-01', AIDES: ',' }),
      { erreur: choix });
    assert.deepEqual(construireFormulaire(VISITE_A_DOMICILE, {}),
      { erreur: 'Répondez aux questions obligatoires : Dernière chute' });
  });

  it('entre dans la file chiffrée et s’y nomme', async () => {
    const temps = new HorlogeReglable(new Date('2026-11-20T15:00:00Z'));
    const { coffre, stockage } = coffreChiffre(temps);
    const file = new FileDeSaisies(coffre, identifiantsSuivis(), temps.horloge);
    const contenu = { code: 'CHUTES', numeroVersion: 3, reponses: { Q1: 'NON' } };
    const trace = await file.remplir(VISITE, contenu);
    assert.equal(libelleDeLaNature(trace.nature), 'Formulaire');
    assert.deepEqual((await file.enAttente())[0]?.formulaire, contenu);
    assert.equal(stockage.toutLeTexte().includes('CHUTES'), false);
  });

  it('lit un plan élément par élément, sans ligne vide', () => {
    assert.deepEqual(lignesDeLElement({ probleme: 'Chutes', objectif: 'Marcher', moyens: 'Aide', echeance: '2026-12-01',
      resultatAttendu: null }), ['Problématique : Chutes', 'Objectif : Marcher', 'Moyens : Aide',
      'Échéance : 2026-12-01']);
  });
});

/** ADR-0140 : un formulaire à section répétée, calcul, condition déclarative et validation croisée. */
const PLAIES: FormulaireDeTournee = {
  code: 'PLAIES', numeroVersion: 2, titre: 'Plaies', remplissable: true, langage: 1,
  sections: [{ code: 'LIGNES', libelle: 'Plaies', repetable: true, maximum: 2 }],
  validations: [{ code: 'BORNE', expression: 'TOTAL <= 30', message: 'Au plus 30 cm² en tout.', codeQuestion: 'TOTAL' }],
  questions: [
    { code: 'SURFACE', libelle: 'Surface', type: 'NUMERIQUE', choix: [], obligatoire: true, section: 'LIGNES' },
    { code: 'PROFONDE', libelle: 'Profonde?', type: 'OUI_NON', choix: [], obligatoire: false, section: 'LIGNES' },
    { code: 'DETAIL', libelle: 'Détail', type: 'TEXTE', choix: [], obligatoire: true, section: 'LIGNES',
      afficherSi: 'PROFONDE' },
    { code: 'TOTAL', libelle: 'Surface totale', type: 'CALCUL', choix: [], obligatoire: false,
      calcul: 'somme(SURFACE)' },
    { code: 'AGE', libelle: 'Âge', type: 'CALCUL', choix: [], obligatoire: false,
      calcul: 'annees(date(\'2000-03-01\'), aujourdhui())' },
  ],
};

const LE_28_FEVRIER = joursDepuisEpoque(2027, 2, 28);

describe('Formulaires à calculs, sections répétées et validations croisées hors ligne (6.8, ADR-0140)', () => {
  it('un formulaire qui exige une version plus récente du langage n’est pas remplissable ici, et le dit', () => {
    assert.equal(etatSurCetAppareil(PLAIES), 'remplissable');
    assert.equal(etatSurCetAppareil({ ...PLAIES, langage: 2 }), 'aMettreAJour');
    assert.equal(etatSurCetAppareil({ ...PLAIES, langage: 2, remplissable: false, questions: [] }), 'aMettreAJour');
    assert.equal(etatSurCetAppareil({ ...PLAIES, remplissable: false }), 'enLigne');
    assert.equal(etatSurCetAppareil(FORMULAIRE), 'remplissable');
  });

  it('lit la date du jour au fuseau de l’établissement, celle que le serveur relira', () => {
    const tard = new Date('2027-03-01T04:30:00Z');
    assert.equal(jourDeLEtablissement(tard, 'America/Montreal'), LE_28_FEVRIER);
    assert.equal(jourDeLEtablissement(tard, 'UTC'), LE_28_FEVRIER + 1);
    const local = joursDepuisEpoque(tard.getFullYear(), tard.getMonth() + 1, tard.getDate());
    assert.equal(jourDeLEtablissement(tard, undefined), local, 'serveur antérieur : la date de l’appareil');
    assert.equal(jourDeLEtablissement(tard, 'Pas/Un_Fuseau'), local, 'fuseau inconnu de l’appareil');
  });

  it('calcule en direct, pose selon la ligne, et ajoute ou retire des lignes dans la limite du groupe', () => {
    const groupe = PLAIES.sections?.[0];
    assert.ok(groupe);
    assert.deepEqual(questionsDeLaSection(PLAIES, 'LIGNES').map((question) => question.code),
      ['SURFACE', 'PROFONDE', 'DETAIL']);
    const une = ajouterUneLigne(PLAIES, groupe, {}, 0);
    assert.deepEqual(une, { 'SURFACE[1]': '' });
    const deux = ajouterUneLigne(PLAIES, groupe, { ...une, 'SURFACE[1]': '12', 'PROFONDE[1]': 'OUI' }, 1);
    assert.deepEqual(ajouterUneLigne(PLAIES, groupe, deux, 2), deux, 'pas au-delà du maximum');
    assert.deepEqual(ajouterUneLigne({ ...PLAIES, questions: [] }, groupe, deux, 0), deux, 'groupe sans question');
    const evaluation = evaluerLaVisite(PLAIES, { ...deux, 'SURFACE[2]': '4' }, LE_28_FEVRIER);
    assert.equal(evaluation.occurrences['LIGNES'], 2);
    assert.deepEqual(evaluation.calculs, { TOTAL: '16', AGE: '26' });
    assert.ok(evaluation.posees.includes('DETAIL[1]'));
    assert.ok(!evaluation.posees.includes('DETAIL[2]'));
    assert.deepEqual(retirerLaDerniereLigne(PLAIES, groupe, { ...deux, 'SURFACE[2]': '4', 'PROFONDE[2]': 'NON' }, 2),
      { 'SURFACE[1]': '12', 'PROFONDE[1]': 'OUI' });
  });

  it('met en file les réponses retenues et les calculs, comme le serveur les recalculera', () => {
    assert.deepEqual(construireFormulaire(PLAIES, { 'SURFACE[1]': ' 12 ', 'PROFONDE[1]': 'OUI', 'DETAIL[1]': 'Mèche',
      'SURFACE[2]': '4' }, LE_28_FEVRIER), { contenu: { code: 'PLAIES', numeroVersion: 2, reponses: {
      'SURFACE[1]': '12', 'PROFONDE[1]': 'OUI', 'DETAIL[1]': 'Mèche', 'SURFACE[2]': '4', TOTAL: '16',
      AGE: '26' } } });
  });

  it('dit ce qui manque, ligne comprise, puis ce qui est à corriger', () => {
    assert.deepEqual(construireFormulaire(PLAIES, { 'SURFACE[1]': '12', 'PROFONDE[1]': 'OUI' }, LE_28_FEVRIER),
      { erreur: 'Répondez aux questions obligatoires : Détail (ligne 1)' });
    assert.deepEqual(construireFormulaire(PLAIES, { 'SURFACE[1]': '25', 'SURFACE[2]': '10' }, LE_28_FEVRIER),
      { erreur: 'Corrigez avant de mettre en file : Au plus 30 cm² en tout.' });
    assert.deepEqual(construireFormulaire({ ...PLAIES, questions: [...PLAIES.questions,
      { code: 'NOTE', libelle: 'Note', type: 'TEXTE', choix: [], obligatoire: true }] }, {}, LE_28_FEVRIER),
    { erreur: 'Répondez aux questions obligatoires : Note' });
    assert.deepEqual(construireFormulaire(PLAIES, { 'SURFACE[1]': 'douze' }, LE_28_FEVRIER),
      { erreur: 'Corrigez avant de mettre en file : Réponse non recevable pour « Surface ».' });
  });
});

/** ADR-0143 : un formulaire prérempli d'une donnée du dossier, rempli hors ligne. */
const IDENTITE: FormulaireDeTournee = {
  code: 'IDENTITE', numeroVersion: 1, titre: 'Identité', remplissable: true,
  questions: [
    { code: 'NOM', libelle: 'Nom', type: 'TEXTE', choix: [], obligatoire: true },
    { code: 'TEL', libelle: 'Téléphone', type: 'TEXTE', choix: [], obligatoire: false },
    { code: 'NOTE', libelle: 'Note', type: 'TEXTE', choix: [], obligatoire: false },
  ],
};

const NOM = { formulaire: 'IDENTITE', question: 'NOM', libelle: 'Nom (fiche de l’usager)', valeur: 'Gagnon, Rita',
  lueA: '2026-11-21T03:00:00Z' };
const TEL = { ...NOM, question: 'TEL', libelle: 'Téléphone (fiche de l’usager)', valeur: '418 555-0101' };

describe('Préremplissage par une donnée du dossier, hors ligne (6.8, ADR-0143)', () => {
  const paquet = { ...PAQUET, formulaires: [IDENTITE, FORMULAIRE], dossiers: PAQUET.dossiers.map((dossier) => ({
    ...dossier, formulaires: ['IDENTITE', 'CHUTES'],
    preremplissages: [NOM, TEL, { ...NOM, formulaire: 'CHUTES', question: 'Q3' }] })) };

  it('offre les seules valeurs emportées pour ce formulaire et l’usager visité; aucune d’un serveur antérieur', () => {
    assert.deepEqual(preremplissagesDe(paquet, VISITE, IDENTITE), { NOM, TEL });
    assert.deepEqual(Object.keys(preremplissagesDe(paquet, VISITE, FORMULAIRE)), ['Q3']);
    assert.deepEqual(preremplissagesDe(PAQUET, VISITE, IDENTITE), {});
    assert.deepEqual(preremplissagesDe(paquet, { ...VISITE, usager: 'inconnu' }, IDENTITE), {});
  });

  it('ouvre le formulaire prérempli des valeurs emportées', () => {
    assert.deepEqual(reponsesPreremplies({ NOM, TEL }), { NOM: 'Gagnon, Rita', TEL: '418 555-0101' });
    assert.deepEqual(reponsesPreremplies({}), {});
  });

  it('dit de quand date la valeur : le jour de la lecture au calendrier de l’établissement', () => {
    assert.equal(mentionDuDossier(NOM, 'America/Toronto'),
      'Valeur du dossier au 2026-11-20 — Nom (fiche de l’usager)');
    assert.equal(mentionDuDossier(NOM, undefined), 'Valeur du dossier au 2026-11-21 — Nom (fiche de l’usager)');
    assert.equal(mentionDuDossier(NOM, 'Pas/UnFuseau'), 'Valeur du dossier au 2026-11-21 — Nom (fiche de l’usager)');
  });

  it('renvoie avec la fiche les seules valeurs reprises telles quelles, pour que le serveur les compare', () => {
    const preremplis = preremplissagesDe(paquet, VISITE, IDENTITE);

    assert.deepEqual(construireFormulaire(IDENTITE, { NOM: ' Gagnon, Rita ', TEL: '418 555-0199' }, 0, preremplis), {
      contenu: { code: 'IDENTITE', numeroVersion: 1, reponses: { NOM: 'Gagnon, Rita', TEL: '418 555-0199' },
        preremplissages: { NOM: { valeur: 'Gagnon, Rita', lueA: '2026-11-21T03:00:00Z' } } },
    });
    assert.deepEqual(construireFormulaire(IDENTITE, { NOM: 'Gagnon-Roy, Rita', TEL: '' }, 0, preremplis), {
      contenu: { code: 'IDENTITE', numeroVersion: 1, reponses: { NOM: 'Gagnon-Roy, Rita' } },
    }, 'réponses changées ou effacées : elles sont celles de la personne');
    assert.deepEqual(construireFormulaire(IDENTITE, { TEL: '418 555-0101' }, 0, preremplis),
      { erreur: 'Répondez aux questions obligatoires : Nom' });
  });

  it('vaut aussi pour un formulaire à expressions, sur les réponses retenues par l’évaluation', () => {
    const evalue: FormulaireDeTournee = { ...IDENTITE, langage: 1, questions: [...IDENTITE.questions,
      { code: 'LONGUEUR', libelle: 'Longueur', type: 'CALCUL', choix: [], obligatoire: false, calcul: '1 + 1' }] };

    assert.deepEqual(construireFormulaire(evalue, { NOM: 'Gagnon, Rita' }, 0, { NOM }), {
      contenu: { code: 'IDENTITE', numeroVersion: 1, reponses: { NOM: 'Gagnon, Rita', LONGUEUR: '2' },
        preremplissages: { NOM: { valeur: 'Gagnon, Rita', lueA: '2026-11-21T03:00:00Z' } } },
    });
  });

  it('la fiche en file garde les valeurs reprises, chiffrées avec elle', async () => {
    const horloge = new HorlogeReglable(new Date('2026-11-21T14:00:00Z'));
    const { coffre, stockage } = coffreChiffre(horloge);
    const file = new FileDeSaisies(coffre, identifiantsSuivis(), horloge.horloge);
    const construit = construireFormulaire(IDENTITE, { NOM: 'Gagnon, Rita' }, 0, { NOM });
    assert.ok('contenu' in construit);

    await file.remplir(VISITE, construit.contenu);

    assert.deepEqual((await file.enAttente())[0]?.formulaire?.preremplissages,
      { NOM: { valeur: 'Gagnon, Rita', lueA: '2026-11-21T03:00:00Z' } });
    assert.equal(stockage.toutLeTexte().includes('Gagnon'), false);
  });
});
