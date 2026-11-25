import { QuestionADEmander, choixDe, questionsPosees } from './modeles-espace';

/** Questions conditionnelles : une réponse à une question qui n'est plus posée n'en ouvre aucune autre. */
describe('Questions de l’espace usager', () => {
  const question = (code: string, condition: QuestionADEmander['condition'] = null): QuestionADEmander =>
    ({ code, libelle: code, aide: null, type: 'CHOIX_UNIQUE', choix: [{ code: 'A', libelle: 'a' }], obligatoire: true,
      condition });
  const SUITE = [
    question('q1'),
    question('q2', { codeQuestion: 'q1', valeursAttendues: ['OUI'] }),
    question('q3', { codeQuestion: 'q2', valeursAttendues: ['FORT'] }),
  ];
  const codes = (reponses: Record<string, string>) => questionsPosees(SUITE, reponses).map((q) => q.code);

  it('ne pose une question conditionnelle que si la réponse attendue est donnée', () => {
    expect(codes({})).toEqual(['q1']);
    expect(codes({ q1: '' })).toEqual(['q1']);
    expect(codes({ q1: 'NON' })).toEqual(['q1']);
    expect(codes({ q1: 'OUI' })).toEqual(['q1', 'q2']);
    expect(codes({ q1: 'OUI', q2: 'FORT' })).toEqual(['q1', 'q2', 'q3']);
  });

  it('ignore la réponse restée d’une question retirée', () => {
    expect(codes({ q1: 'NON', q2: 'FORT' })).toEqual(['q1']);
  });

  it('une question « oui ou non » a ses deux choix; une autre, les siens', () => {
    expect(choixDe({ ...question('q'), type: 'OUI_NON' }).map((choix) => choix.code)).toEqual(['OUI', 'NON']);
    expect(choixDe(question('q'))).toEqual([{ code: 'A', libelle: 'a' }]);
  });
});
