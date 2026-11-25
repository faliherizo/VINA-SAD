import { Parametre } from './modeles';
import { Traduction, livre } from '../noyau/libelles';
import { LIBELLES_MODELES_ESPACE } from './libelles-modeles-espace';

/** Contrats de l'espace usager, en miroir de `ConsulterEspaceUsager` côté serveur. */

export interface Tache {
  readonly identifiant: string;
  readonly parametre: Parametre;
  readonly libelle: string;
  readonly unite: string;
  readonly echeance: string;
  readonly enRetard: boolean;
}

export interface MesureFaite {
  readonly parametre: Parametre;
  readonly libelle: string;
  readonly valeur: number;
  readonly unite: string;
  readonly priseA: string;
}

export type TypeQuestion = 'OUI_NON' | 'ECHELLE' | 'CHOIX_UNIQUE' | 'NUMERIQUE' | 'TEXTE';

/**
 * Option de réponse : le code est enregistré, le libellé est lu.
 *
 * <p>C'est ce qui permet de reformuler « Un peu plus » sans rompre la continuité des réponses déjà
 * recueillies — une exigence de comparabilité sur quatorze mois d'évaluation.
 */
export interface OptionDeReponse {
  readonly code: string;
  readonly libelle: string;
}

/** Condition d'affichage : la question n'est posée que si une réponse antérieure l'appelle. */
export interface ConditionADemander {
  readonly codeQuestion: string;
  readonly valeursAttendues: readonly string[];
}

export interface QuestionADEmander {
  readonly code: string;
  readonly libelle: string;
  /** Précision facultative, affichée sous la question par qui en a besoin. */
  readonly aide: string | null;
  readonly type: TypeQuestion;
  readonly choix: readonly OptionDeReponse[];
  readonly obligatoire: boolean;
  /** Absente pour la très grande majorité des questions, qui sont toujours posées. */
  readonly condition: ConditionADemander | null;
}

export interface QuestionnaireAremplir {
  readonly code: string;
  readonly numeroVersion: number;
  readonly titre: string;
  readonly questions: readonly QuestionADEmander[];
}

export interface Espace {
  readonly usager: string;
  readonly codeProtocole: string;
  readonly taches: readonly Tache[];
  readonly dernieresMesures: readonly MesureFaite[];
  readonly questionnaires: readonly QuestionnaireAremplir[];
  readonly toutEstFait: boolean;
}

/**
 * Choix proposés pour une question fermée.
 *
 * <p>« Oui / Non » n'est pas transmis par le serveur : le type le dit, et transmettre deux options
 * identiques pour chaque question binaire alourdirait chaque réponse sans rien apprendre. Les codes
 * retenus sont ceux qu'attend le domaine.
 */
/**
 * Questions effectivement posées, au vu des réponses déjà saisies.
 *
 * <p>Le calcul est fait ici, dans le navigateur, pour que la question de relance apparaisse à
 * l'instant où l'usager coche sa réponse : sur une connexion de domicile, un aller-retour entre
 * deux questions se voit, et l'usager croit l'application bloquée.
 *
 * <p>Ce n'est pas pour autant le navigateur qui décide. Le serveur recalcule le même parcours à la
 * soumission, exige les questions obligatoires qu'il a posées et refuse toute réponse à une
 * question qu'il n'a pas posée. Ce qui est fait ici n'est qu'un confort d'affichage.
 *
 * <p>Un seul passage suffit : les conditions ne portent que vers l'amont, garantie tenue à
 * l'enregistrement du questionnaire.
 */
export function questionsPosees(
  questions: readonly QuestionADEmander[],
  reponses: Readonly<Record<string, string>>,
): readonly QuestionADEmander[] {
  const retenues: Record<string, string> = {};
  const posees: QuestionADEmander[] = [];

  for (const question of questions) {
    const condition = question.condition;
    if (condition && !condition.valeursAttendues.includes(retenues[condition.codeQuestion])) {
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

export function choixDe(question: QuestionADEmander, traduire: Traduction<keyof typeof LIBELLES_MODELES_ESPACE> = livre(LIBELLES_MODELES_ESPACE)): readonly OptionDeReponse[] {
  return question.type === 'OUI_NON'
    ? [
        { code: 'OUI', libelle: traduire('ecran.modeles-espace.oui') },
        { code: 'NON', libelle: traduire('ecran.modeles-espace.non') },
      ]
    : question.choix;
}
