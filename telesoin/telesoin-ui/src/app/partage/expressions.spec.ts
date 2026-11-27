import cas from '../../../../langage-d-expressions/vecteurs-de-conformite.json';
import {
  SectionEvaluee,
  ValidationEvaluee,
  estRecevable,
  evaluerFormulaire,
  valeurDeLaReponse,
} from './evaluation-formulaire';
import {
  Expression,
  ExpressionInvalide,
  NUL,
  Valeur,
  civil,
  decrire,
  ecrireJour,
  joursDepuisEpoque,
  lireJour,
  pourLaFiche,
} from './expressions';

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
  readonly definition: {
    readonly questions: readonly QuestionDeCas[];
    readonly sections?: readonly SectionEvaluee[];
    readonly validations?: readonly ValidationEvaluee[];
  };
  readonly reponses: Readonly<Record<string, string>>;
  readonly attendu: {
    readonly posees: readonly string[];
    readonly retenues: Readonly<Record<string, string>>;
    readonly anomalies: readonly (readonly string[])[];
  };
}

const AUJOURDHUI = (lireJour(cas.aujourdhui) as { valeur: number }).valeur;

function repeter(repetition: Repetition): string {
  return (
    (repetition.avant ?? '') +
    (repetition.motif ?? '').repeat(repetition.fois) +
    (repetition.milieu ?? '') +
    (repetition.motifFin ?? '').repeat(repetition.fois) +
    (repetition.apres ?? '')
  );
}

function variable(decrite: Variable): Valeur {
  const question = { code: 'V', libelle: 'V', type: decrite.type, choix: [], obligatoire: false };
  if (decrite.valeurs) {
    return { nature: 'liste', elements: decrite.valeurs.map((valeur) => valeurDeLaReponse(question, valeur)) };
  }
  return valeurDeLaReponse(question, decrite.valeur);
}

/**
 * Vecteurs de conformité communs (ADR-0032, ADR-0140) : le même fichier JSON, rangé hors des modules, est rejoué par
 * {@code ExpressionsCasPartagesTest} (serveur) et par l'évaluateur de l'application mobile. Si l'évaluateur du
 * navigateur s'écarte de celui du serveur, l'une des suites échoue.
 */
describe('Langage d’expressions — cas partagés avec le serveur', () => {
  it('lit tous les cas du fichier commun', () => {
    expect(cas.versionDuLangage).toBe(1);
    expect(cas.expressions.length).toBeGreaterThanOrEqual(150);
    expect(cas.formulaires.length).toBeGreaterThanOrEqual(10);
  });

  for (const unCas of cas.expressions as unknown as readonly CasDExpression[]) {
    it(`expression — ${unCas.nom}`, () => {
      const source = unCas.repeter ? repeter(unCas.repeter) : (unCas.expression ?? '');
      if (unCas.erreur !== undefined) {
        let position = -1;
        try {
          Expression.analyser(source);
        } catch (erreur) {
          expect(erreur).toBeInstanceOf(ExpressionInvalide);
          position = (erreur as ExpressionInvalide).position;
        }
        expect(position).toBe(unCas.erreur);
        return;
      }
      const variables = new Map<string, Valeur>();
      for (const [code, decrite] of Object.entries(unCas.variables ?? {})) {
        variables.set(code, variable(decrite));
      }
      const resultat = Expression.analyser(source).evaluer({
        aujourdhui: AUJOURDHUI,
        valeurDe: (code) => variables.get(code) ?? NUL,
      });
      expect(decrire(resultat)).toBe(unCas.attendu as string);
      if (unCas.fiche !== undefined) {
        expect(pourLaFiche(resultat)).toBe(unCas.fiche);
      }
    });
  }

  for (const unCas of cas.formulaires as unknown as readonly CasDeFormulaire[]) {
    it(`formulaire — ${unCas.nom}`, () => {
      const evaluation = evaluerFormulaire(
        {
          sections: unCas.definition.sections,
          validations: unCas.definition.validations,
          questions: unCas.definition.questions.map((question) => ({
            ...question,
            libelle: question.code,
            obligatoire: Boolean(question.obligatoire),
            choix: (question.choix ?? []).map((code) => ({ code })),
          })),
        },
        unCas.reponses,
        AUJOURDHUI,
      );
      expect(evaluation.posees).toEqual(unCas.attendu.posees as string[]);
      expect(evaluation.retenues).toEqual(unCas.attendu.retenues);
      const anomalies = evaluation.anomalies
        .map((anomalie) => [anomalie.cle, anomalie.nature, anomalie.code])
        .sort((a, b) => (a.join('|') < b.join('|') ? -1 : a.join('|') > b.join('|') ? 1 : 0));
      expect(anomalies).toEqual(unCas.attendu.anomalies as string[][]);
    });
  }
});

describe('Langage d’expressions — propriétés propres au navigateur', () => {
  it('relit les jours civils comme java.time, sur quatre siècles', () => {
    for (let jour = joursDepuisEpoque(1900, 1, 1); jour <= joursDepuisEpoque(2300, 1, 1); jour += 37) {
      const [annee, mois, quantieme] = civil(jour);
      expect(joursDepuisEpoque(annee, mois, quantieme)).toBe(jour);
    }
    expect(ecrireJour(0)).toBe('1970-01-01');
    expect(ecrireJour(joursDepuisEpoque(2000, 2, 29))).toBe('2000-02-29');
    expect(lireJour('1900-02-29')).toEqual(NUL);
  });

  it('énumère les références lues, sans doublon', () => {
    expect(Expression.analyser('somme(A, B) > A ou non vide(C) et -D < 1').references()).toEqual([
      'A',
      'B',
      'C',
      'D',
    ]);
    expect(() => Expression.analyser(null)).toThrowError(ExpressionInvalide);
    expect(Expression.analyser('  A ').source).toBe('A');
  });

  it('juge recevable une réponse selon son type', () => {
    const question = (type: string) => ({
      code: 'Q',
      libelle: 'Q',
      type,
      choix: [{ code: 'A' }, { code: 'B' }],
      obligatoire: false,
    });
    expect(estRecevable(question('OUI_NON'), 'oui')).toBeTrue();
    expect(estRecevable(question('ECHELLE'), 'a')).toBeTrue();
    expect(estRecevable(question('CHOIX_UNIQUE'), 'C')).toBeFalse();
    expect(estRecevable(question('NUMERIQUE'), ' 3')).toBeFalse();
    expect(estRecevable(question('DATE'), '2026-02-29')).toBeFalse();
    expect(estRecevable(question('CHOIX_MULTIPLE'), 'A,A')).toBeFalse();
    expect(estRecevable(question('CHOIX_MULTIPLE'), 'A, B')).toBeTrue();
    expect(estRecevable(question('TEXTE'), 'libre')).toBeTrue();
  });
});

/** Critère 1.2 (ADR-0122) — les messages du langage et des anomalies d'une saisie, par clé et dans la langue de l'écran. */
describe('Langage d’expressions — messages par clé', () => {
  const ANGLAIS: Readonly<Record<string, string>> = {
    'ecran.expressions.expression-invalide': 'Invalid expression (position {{position}}): {{detail}}',
    'ecran.expressions.fonction-inconnue': 'the function “{{fonction}}” does not exist.',
    'ecran.evaluation-formulaire.obligatoire': '“{{question}}” is required.',
    'ecran.evaluation-formulaire.question-inconnue': 'Unknown question in this questionnaire: {{cle}}.',
  };
  const enAnglais = (cle: string, parametres: Readonly<Record<string, unknown>> = {}): string =>
    (ANGLAIS[cle] ?? cle).replace(/\{\{(\w+)\}\}/g, (_, nom: string) => String(parametres[nom]));

  function refus(source: string): ExpressionInvalide {
    try {
      Expression.analyser(source);
    } catch (erreur) {
      return erreur as ExpressionInvalide;
    }
    throw new Error(`« ${source} » aurait dû être refusée`);
  }

  it('rédige le refus en français par défaut, et dans la langue de l’écran sur demande', () => {
    const erreur = refus('inconnue(1)');

    expect(erreur.cle).toBe('ecran.expressions.fonction-inconnue');
    expect(erreur.parametres).toEqual({ fonction: 'inconnue' });
    expect(erreur.message).toBe('Expression invalide (position 0) : la fonction « inconnue » n\'existe pas.');
    expect(erreur.traduire(enAnglais)).toBe('Invalid expression (position 0): the function “inconnue” does not exist.');
  });

  it('chaque refus porte une clé livrée et ses paramètres', () => {
    const sources = ['', "'ouvert", '1.', '1 < 2 < 3', '(1', 'et', '1 +', '@', ')', 'si(1)',
      `${'('.repeat(21)}1${')'.repeat(21)}`, `'${'a'.repeat(201)}'`, `${'A'.repeat(65)}`, '1234567890123456',
      'x'.repeat(501), Array.from({ length: 101 }, () => '1').join('+'),
      `somme(${Array.from({ length: 51 }, () => '1').join(',')})`];
    for (const source of sources) {
      const erreur = refus(source);
      expect(erreur.message).withContext(source).toMatch(/^Expression invalide \(position \d+\) : \S/);
      expect(erreur.message).withContext(source).not.toContain('{{');
    }
  });

  it('les anomalies d’une saisie suivent la langue de l’écran; le message d’une validation reste celui de l’auteur', () => {
    const definition = {
      questions: [{ code: 'Q', libelle: 'Poids', type: 'NUMERIQUE', choix: [], obligatoire: true }],
      validations: [{ code: 'V', expression: 'faux', message: 'Message de l’auteur.', codeQuestion: 'Q' }],
    };

    const francais = evaluerFormulaire(definition, { X: '1' }, 0).anomalies.map((anomalie) => anomalie.message);
    const anglais = evaluerFormulaire(definition, { X: '1' }, 0, enAnglais).anomalies.map((anomalie) => anomalie.message);

    expect(francais).toEqual(['Question inconnue dans ce questionnaire : X.', '« Poids » est obligatoire.',
      'Message de l’auteur.']);
    expect(anglais).toEqual(['Unknown question in this questionnaire: X.', '“Poids” is required.', 'Message de l’auteur.']);
  });
});
