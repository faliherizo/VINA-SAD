import assert from 'node:assert/strict';
import { readFileSync } from 'node:fs';
import { resolve } from 'node:path';
import { describe, it } from 'node:test';

import { ExpressionInvalide } from '../langage/analyseur';
import { DefinitionEvaluee, evaluerFormulaire, valeurDeLaReponse } from '../langage/evaluation';
import { Expression, VERSION_DU_LANGAGE } from '../langage/expression';
import { NUL, Valeur, civil, decrire, ecrireJour, joursDepuisEpoque, lireJour, liste, pourLaFiche } from '../langage/valeurs';

/**
 * Vecteurs de conformité du langage d'expressions (critère 6.8, ADR-0140) : le fichier commun
 * `telesoin/langage-d-expressions/vecteurs-de-conformite.json`, rejoué tel quel par l'évaluateur du serveur
 * (`ExpressionsCasPartagesTest`), celui du navigateur (`expressions.spec.ts`) et celui-ci. Un écart de l'appareil fait
 * échouer cette suite; un écart du serveur, la sienne.
 */

interface Repetition {
  readonly avant?: string;
  readonly motif?: string;
  readonly fois: number;
  readonly milieu?: string;
  readonly motifFin?: string;
  readonly apres?: string;
}

interface Variable {
  readonly type: string;
  readonly valeur?: string;
  readonly valeurs?: readonly string[];
}

interface CasDExpression {
  readonly nom: string;
  readonly expression?: string;
  readonly repeter?: Repetition;
  readonly variables?: Readonly<Record<string, Variable>>;
  readonly attendu?: string;
  readonly fiche?: string;
  readonly erreur?: number;
}

interface QuestionDeCas {
  readonly code: string;
  readonly type: string;
  readonly obligatoire?: boolean;
  readonly choix?: readonly string[];
  readonly section?: string;
  readonly afficherSi?: string;
  readonly calcul?: string;
  readonly condition?: { readonly codeQuestion: string; readonly valeursAttendues: readonly string[] };
}

interface CasDeFormulaire {
  readonly nom: string;
  readonly definition: Omit<DefinitionEvaluee, 'questions'> & { readonly questions: readonly QuestionDeCas[] };
  readonly reponses: Readonly<Record<string, string>>;
  readonly attendu: {
    readonly posees: readonly string[];
    readonly retenues: Readonly<Record<string, string>>;
    readonly anomalies: readonly (readonly string[])[];
  };
}

interface Vecteurs {
  readonly versionDuLangage: number;
  readonly aujourdhui: string;
  readonly expressions: readonly CasDExpression[];
  readonly formulaires: readonly CasDeFormulaire[];
}

const VECTEURS: Vecteurs = JSON.parse(readFileSync(resolve(__dirname, '..', '..', '..', '..', 'langage-d-expressions',
  'vecteurs-de-conformite.json'), 'utf8'));
const AUJOURDHUI = (lireJour(VECTEURS.aujourdhui) as { readonly valeur: number }).valeur;

function repeter(repetition: Repetition): string {
  return (repetition.avant ?? '') + (repetition.motif ?? '').repeat(repetition.fois) + (repetition.milieu ?? '')
    + (repetition.motifFin ?? '').repeat(repetition.fois) + (repetition.apres ?? '');
}

function variable(decrite: Variable): Valeur {
  if (decrite.valeurs) {
    return liste(decrite.valeurs.map((valeur) => valeurDeLaReponse(decrite.type, valeur)));
  }
  return valeurDeLaReponse(decrite.type, decrite.valeur);
}

function positionDeLErreur(source: string): number {
  try {
    Expression.analyser(source);
  } catch (erreur) {
    assert.ok(erreur instanceof ExpressionInvalide);
    assert.match(erreur.message, /^Expression invalide \(position \d+\) : \S/);
    return erreur.position;
  }
  return -1;
}

function verifierLExpression(unCas: CasDExpression): void {
  const source = unCas.repeter ? repeter(unCas.repeter) : unCas.expression ?? '';
  if (unCas.erreur !== undefined) {
    assert.equal(positionDeLErreur(source), unCas.erreur);
    return;
  }
  const variables = new Map(Object.entries(unCas.variables ?? {}).map(([code, decrite]) => [code, variable(decrite)]));
  const resultat = Expression.analyser(source).evaluer({ aujourdhui: AUJOURDHUI, valeurDe: (code) => variables.get(code) ?? NUL });
  assert.equal(decrire(resultat), unCas.attendu);
  if (unCas.fiche !== undefined) {
    assert.equal(pourLaFiche(resultat), unCas.fiche);
  }
}

function verifierLeFormulaire(unCas: CasDeFormulaire): void {
  const evaluation = evaluerFormulaire({
    ...unCas.definition,
    questions: unCas.definition.questions.map((question) => ({ ...question, libelle: question.code,
      obligatoire: Boolean(question.obligatoire), choix: (question.choix ?? []).map((code) => ({ code })) })),
  }, unCas.reponses, AUJOURDHUI);
  assert.deepEqual(evaluation.posees, unCas.attendu.posees);
  assert.deepEqual(evaluation.retenues, unCas.attendu.retenues);
  const anomalies = evaluation.anomalies.map((anomalie) => [anomalie.cle, anomalie.nature, anomalie.code])
    .sort((a, b) => (a.join('|') < b.join('|') ? -1 : 1));
  assert.deepEqual(anomalies, unCas.attendu.anomalies);
}

describe('Langage d’expressions — vecteurs de conformité communs au serveur (6.8, ADR-0140)', () => {
  it('lit la version du langage que l’appareil évalue, et au moins 150 vecteurs', () => {
    assert.equal(VECTEURS.versionDuLangage, VERSION_DU_LANGAGE);
    assert.ok(VECTEURS.expressions.length >= 150, `${VECTEURS.expressions.length} vecteurs`);
    assert.ok(VECTEURS.formulaires.length >= 10, `${VECTEURS.formulaires.length} formulaires`);
  });

  for (const unCas of VECTEURS.expressions) {
    it(`expression — ${unCas.nom}`, () => verifierLExpression(unCas));
  }

  for (const unCas of VECTEURS.formulaires) {
    it(`formulaire — ${unCas.nom}`, () => verifierLeFormulaire(unCas));
  }
});

describe('Langage d’expressions — propriétés propres à l’appareil', () => {
  it('relit les jours civils comme java.time, sur quatre siècles', () => {
    for (let jour = joursDepuisEpoque(1900, 1, 1); jour <= joursDepuisEpoque(2300, 1, 1); jour += 37) {
      const [annee, mois, quantieme] = civil(jour);
      assert.equal(joursDepuisEpoque(annee, mois, quantieme), jour);
    }
    assert.equal(ecrireJour(0), '1970-01-01');
  });

  it('rend les calculs posés, vides quand ils sont inconnus, et l’ordre des anomalies ne dépend pas de la saisie', () => {
    const definition: DefinitionEvaluee = { questions: [
      { code: 'A', libelle: 'A', type: 'NUMERIQUE', choix: [], obligatoire: true },
      { code: 'B', libelle: 'B', type: 'CALCUL', choix: [], obligatoire: false, calcul: 'A * 2' },
      { code: 'C', libelle: 'C', type: 'CALCUL', choix: [], obligatoire: false },
    ] };
    assert.deepEqual(evaluerFormulaire(definition, { A: '4' }, 0).calculs, { B: '8', C: '' });
    const premiere = evaluerFormulaire(definition, { Z: '1', Y: '2' }, 0).anomalies.map((anomalie) => anomalie.cle);
    const seconde = evaluerFormulaire(definition, { Y: '2', Z: '1' }, 0).anomalies.map((anomalie) => anomalie.cle);
    assert.deepEqual(premiere, ['Y', 'Z', 'A']);
    assert.deepEqual(seconde, premiere);
  });

  it('une définition corrompue ne lit rien plutôt que de lever une exception en cours de saisie', () => {
    const definition: DefinitionEvaluee = {
      questions: [{ code: 'A', libelle: 'A', type: 'TEXTE', choix: [], obligatoire: false, afficherSi: '1 +' },
        { code: 'B', libelle: 'B', type: 'CALCUL', choix: [], obligatoire: false, calcul: 'somme(' }],
      validations: [{ code: 'V', expression: ')', message: 'x', codeQuestion: 'A' }],
    };
    const evaluation = evaluerFormulaire(definition, { A: 'x' }, 0);
    assert.deepEqual(evaluation.posees, ['A', 'B']);
    assert.deepEqual(evaluation.anomalies, []);
  });

  it('les messages des anomalies sont rédigés pour la personne', () => {
    const definition: DefinitionEvaluee = {
      sections: [{ code: 'G', libelle: 'Plaies', repetable: true, maximum: 1 }],
      questions: [{ code: 'Q', libelle: 'Siège', type: 'TEXTE', choix: [], obligatoire: true, section: 'G' },
        { code: 'H', libelle: 'Hors', type: 'TEXTE', choix: [], obligatoire: false }],
    };
    const messages = evaluerFormulaire(definition, { 'Q[2]': 'a', 'Q[01]': 'b', Q: 'c', 'H[1]': 'd' }, 0).anomalies
      .map((anomalie) => anomalie.message);
    assert.deepEqual(messages, ['« Hors » ne se répète pas.', '« Siège » se répète : sa réponse porte le rang de sa ligne.',
      'Le rang d’une ligne s’écrit sans zéro de tête : Q[01].', '« Plaies » compte au plus 1 ligne(s).']);
  });
});
