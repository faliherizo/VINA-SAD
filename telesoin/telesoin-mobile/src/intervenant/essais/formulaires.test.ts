import assert from 'node:assert/strict';
import { describe, it } from 'node:test';

import { questionsPosees } from '../../local/parcours';
import { FormulaireDeTournee } from '../contrats';
import { FileDeSaisies } from '../file-de-saisies';
import { construireFormulaire, formulairesDe } from '../formulaires';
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
