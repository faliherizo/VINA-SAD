import type { QuestionADEmander } from '../services/contrats';

/**
 * Questions effectivement posées, au vu des réponses déjà données.
 *
 * <p>Même règle que sur le web : les conditions ne portent que vers l'amont, garantie tenue à l'enregistrement du
 * questionnaire. Le serveur recalcule le même parcours et refuse toute réponse à une question qu'il n'a pas posée.
 */
export function questionsPosees(
  questions: readonly QuestionADEmander[],
  reponses: Readonly<Record<string, string>>,
): readonly QuestionADEmander[] {
  const retenues: Record<string, string> = {};
  const posees: QuestionADEmander[] = [];
  for (const question of questions) {
    const condition = question.condition;
    const dejaRepondu = retenues[condition?.codeQuestion ?? ''];
    if (condition && (dejaRepondu === undefined || !condition.valeursAttendues.includes(dejaRepondu))) {
      continue;
    }
    posees.push(question);
    const reponse = reponses[question.code];
    if (reponse !== undefined && reponse !== '') {
      retenues[question.code] = reponse;
    }
  }
  return posees;
}
