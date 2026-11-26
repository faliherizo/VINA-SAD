import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { questionsPosees } from '../../local/parcours';
import { FormulaireDeTournee } from '../contrats';
import { FileDeSaisies } from '../file-de-saisies';
import { basculerUnChoix, codesChoisis, construireFormulaire, formulairesDe } from '../formulaires';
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
