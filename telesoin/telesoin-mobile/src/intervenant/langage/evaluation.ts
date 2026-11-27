import { Environnement, Expression } from './expression';
import {
  FAUX, NUL, VRAI, Valeur, egalesSansCasse, estBlanc, liste, lireJour, lireNombre, pourLaFiche, rogner, texte,
} from './valeurs';

/**
 * Évaluation d'une saisie contre un formulaire enrichi, sur l'appareil (critère 6.8, ADR-0140) — traduction pas à pas de
 * `EvaluateurDeFormulaire` du serveur : un seul passage dans l'ordre de présentation; une question masquée ne retient
 * rien; dans un groupe répétable, une expression lit sa ligne, hors du groupe la liste des lignes; les validations
 * croisées lisent l'ensemble. L'écran s'en sert pour poser, calculer et valider au fil de la frappe; le serveur refait
 * tout au rejeu, et une divergence y devient un conflit conservé.
 */

export interface QuestionEvaluee {
  readonly code: string;
  readonly libelle: string;
  readonly type: string;
  readonly choix: readonly { readonly code: string }[];
  readonly obligatoire: boolean;
  readonly condition?: { readonly codeQuestion: string; readonly valeursAttendues: readonly string[] } | null;
  readonly section?: string | null;
  readonly afficherSi?: string | null;
  readonly calcul?: string | null;
}

export interface SectionEvaluee {
  readonly code: string;
  readonly libelle: string;
  readonly repetable: boolean;
  readonly maximum: number;
}

export interface ValidationEvaluee {
  readonly code: string;
  readonly expression: string;
  readonly message: string;
  readonly codeQuestion: string;
}

export interface DefinitionEvaluee {
  readonly questions: readonly QuestionEvaluee[];
  readonly sections?: readonly SectionEvaluee[] | null;
  readonly validations?: readonly ValidationEvaluee[] | null;
}

export type NatureDAnomalie = 'MANQUANTE' | 'IRRECEVABLE' | 'HORS_PARCOURS' | 'INCONNUE' | 'VALIDATION';

/** Ce qui empêche d'enregistrer, rattaché à une clé de réponse (`CODE` ou `CODE[n]`). */
export interface Anomalie {
  readonly cle: string;
  readonly nature: NatureDAnomalie;
  readonly code: string;
  readonly message: string;
}

export interface Evaluation {
  /** Réponses conservées : les réponses posées, rognées, et les valeurs calculées non vides. */
  readonly retenues: Readonly<Record<string, string>>;
  /** Clés posées dans l'ordre de présentation. */
  readonly posees: readonly string[];
  readonly occurrences: Readonly<Record<string, number>>;
  readonly anomalies: readonly Anomalie[];
  /** Valeur écrite de chaque calcul posé, vide quand il est inconnu — ce que l'écran affiche en direct. */
  readonly calculs: Readonly<Record<string, string>>;
}

export const libellesDeLEvaluation = {
  inconnue: (cle: string) => `Question inconnue dans ce formulaire : ${cle}.`,
  neSeRepetePas: (question: string) => `« ${question} » ne se répète pas.`,
  seRepete: (question: string) => `« ${question} » se répète : sa réponse porte le rang de sa ligne.`,
  rangSansZero: (cle: string) => `Le rang d’une ligne s’écrit sans zéro de tête : ${cle}.`,
  lignesAuPlus: (groupe: string, maximum: number) => `« ${groupe} » compte au plus ${maximum} ligne(s).`,
  horsParcours: (question: string) => `« ${question} » n’était pas posée dans ce parcours.`,
  obligatoire: (question: string) => `« ${question} » est obligatoire.`,
  nonRecevable: (question: string) => `Réponse non recevable pour « ${question} ».`,
} as const;

const CLE_REPETEE = /^(.+)\[([0-9]{1,3})\]$/;
const NOMBRE_RECEVABLE = /^-?[0-9]+([.,][0-9]+)?$/;

/** Codes d'un choix multiple, conservé sous la forme « A,B,C ». */
export function codesChoisis(reponse: string): readonly string[] {
  return reponse.split(',').map(rogner).filter((code) => code.length > 0);
}

/** Valeur d'une réponse brute dans le langage, selon le type de la question (`Question.valeurDe`). */
export function valeurDeLaReponse(type: string, brute: string | undefined): Valeur {
  if (brute === undefined || estBlanc(brute)) {
    return NUL;
  }
  const reponse = rogner(brute);
  switch (type) {
    case 'NUMERIQUE':
      return lireNombre(reponse);
    case 'DATE':
      return lireJour(reponse);
    case 'OUI_NON':
      return egalesSansCasse(reponse, 'OUI') ? VRAI : egalesSansCasse(reponse, 'NON') ? FAUX : NUL;
    case 'CHOIX_MULTIPLE':
      return liste(codesChoisis(reponse).map(texte));
    default:
      return texte(reponse);
  }
}

/** Une réponse non blanche est-elle recevable ? Les règles de `Question.accepte`, sur la valeur telle que saisie. */
export function estRecevable(question: QuestionEvaluee, valeur: string): boolean {
  switch (question.type) {
    case 'OUI_NON':
      return egalesSansCasse(valeur, 'OUI') || egalesSansCasse(valeur, 'NON');
    case 'ECHELLE':
    case 'CHOIX_UNIQUE':
      return question.choix.some((option) => egalesSansCasse(option.code, valeur));
    case 'NUMERIQUE':
      return NOMBRE_RECEVABLE.test(valeur);
    case 'DATE':
      return lireJour(rogner(valeur)).nature !== 'nul';
    case 'CHOIX_MULTIPLE':
      return accepteLesCodes(question, codesChoisis(valeur));
    default:
      return true;
  }
}

function accepteLesCodes(question: QuestionEvaluee, codes: readonly string[]): boolean {
  return codes.length > 0 && new Set(codes).size === codes.length
    && codes.every((code) => question.choix.some((option) => option.code === code));
}

/** Évalue une saisie; `aujourdhui` est la date du jour de l'établissement, en jours depuis le 1970-01-01. */
export function evaluerFormulaire(
  definition: DefinitionEvaluee,
  reponses: Readonly<Record<string, string>>,
  aujourdhui: number,
): Evaluation {
  return new Evaluateur(definition, reponses, aujourdhui).evaluer();
}

class Evaluateur {
  private readonly parCode = new Map<string, QuestionEvaluee>();
  private readonly sections = new Map<string, SectionEvaluee>();
  private readonly reponses = new Map<string, string>();
  private readonly expressions = new Map<string, Expression | null>();
  private readonly occurrences = new Map<string, number>();
  private readonly valeurs = new Map<string, Valeur>();
  private readonly brutes = new Map<string, string>();
  private readonly retenues = new Map<string, string>();
  private readonly calculs = new Map<string, string>();
  private readonly posees: string[] = [];
  private readonly anomalies: Anomalie[] = [];

  constructor(
    private readonly definition: DefinitionEvaluee,
    reponses: Readonly<Record<string, string>>,
    private readonly aujourdhui: number,
  ) {
    definition.questions.forEach((question) => this.parCode.set(question.code, question));
    (definition.sections ?? []).forEach((section) => this.sections.set(section.code, section));
    // Une table, jamais les propriétés d'un objet : « constructor » ou « __proto__ » ne désignent rien.
    Object.entries(reponses).forEach(([cle, valeur]) => this.reponses.set(cle, valeur));
  }

  evaluer(): Evaluation {
    this.compterLesOccurrences();
    this.parcourir();
    this.valider();
    return {
      retenues: Object.fromEntries(this.retenues),
      posees: [...this.posees],
      occurrences: Object.fromEntries(this.occurrences),
      anomalies: [...this.anomalies],
      calculs: Object.fromEntries(this.calculs),
    };
  }

  /** Clés lues dans l'ordre lexicographique, comme au serveur : l'ordre des anomalies ne dépend pas de la saisie. */
  private compterLesOccurrences(): void {
    for (const section of this.sections.values()) {
      if (section.repetable) this.occurrences.set(section.code, 0);
    }
    for (const cle of [...this.reponses.keys()].sort(comparerCommeJava)) {
      this.compter(cle);
    }
  }

  private compter(cle: string): void {
    const repetee = CLE_REPETEE.exec(cle);
    const base = repetee ? repetee[1] as string : cle;
    const question = this.parCode.get(base);
    if (!question) {
      this.signaler(cle, 'INCONNUE', base, libellesDeLEvaluation.inconnue(cle));
      return;
    }
    const groupe = this.groupeDe(question);
    if (Boolean(repetee) !== Boolean(groupe)) {
      this.signaler(cle, 'INCONNUE', base, repetee ? libellesDeLEvaluation.neSeRepetePas(question.libelle)
        : libellesDeLEvaluation.seRepete(question.libelle));
      return;
    }
    if (groupe && repetee) {
      this.retenirLeRang(cle, question, groupe, repetee[2] as string);
    }
  }

  private retenirLeRang(cle: string, question: QuestionEvaluee, groupe: SectionEvaluee, rangEcrit: string): void {
    const rang = Number(rangEcrit);
    if (rang > 0 && String(rang) !== rangEcrit) {
      this.signaler(cle, 'INCONNUE', question.code, libellesDeLEvaluation.rangSansZero(cle));
      return;
    }
    if (rang < 1 || rang > groupe.maximum) {
      this.signaler(cle, 'INCONNUE', question.code, libellesDeLEvaluation.lignesAuPlus(groupe.libelle, groupe.maximum));
      return;
    }
    this.occurrences.set(groupe.code, Math.max(this.occurrences.get(groupe.code) as number, rang));
  }

  private parcourir(): void {
    for (const question of this.definition.questions) {
      const groupe = this.groupeDe(question);
      if (!groupe) {
        this.traiter(question, question.code, 0);
        continue;
      }
      for (let rang = 1; rang <= (this.occurrences.get(groupe.code) as number); rang++) {
        this.traiter(question, `${question.code}[${rang}]`, rang);
      }
    }
  }

  private traiter(question: QuestionEvaluee, cle: string, rang: number): void {
    const brute = this.reponses.get(cle);
    const saisie = brute !== undefined && !estBlanc(brute);
    if (!this.estPosee(question, rang)) {
      if (saisie) this.signaler(cle, 'HORS_PARCOURS', question.code, libellesDeLEvaluation.horsParcours(question.libelle));
      return;
    }
    this.posees.push(cle);
    if (question.type === 'CALCUL') {
      this.calculer(question, cle, rang);
      return;
    }
    if (!saisie) {
      if (question.obligatoire) this.signaler(cle, 'MANQUANTE', question.code, libellesDeLEvaluation.obligatoire(question.libelle));
      return;
    }
    if (!estRecevable(question, brute)) {
      this.signaler(cle, 'IRRECEVABLE', question.code, libellesDeLEvaluation.nonRecevable(question.libelle));
      return;
    }
    this.retenues.set(cle, rogner(brute));
    this.brutes.set(cle, rogner(brute));
    this.valeurs.set(cle, valeurDeLaReponse(question.type, brute));
  }

  private calculer(question: QuestionEvaluee, cle: string, rang: number): void {
    const calculee = this.expression(question.calcul)?.evaluer(this.environnement(question, rang)) ?? NUL;
    this.valeurs.set(cle, calculee);
    const ecrite = pourLaFiche(calculee);
    this.calculs.set(cle, ecrite);
    if (ecrite.length > 0) this.retenues.set(cle, ecrite);
  }

  private estPosee(question: QuestionEvaluee, rang: number): boolean {
    if (question.condition) {
      const vue = this.brutesVuesDe(question, rang).get(question.condition.codeQuestion);
      return vue !== undefined && question.condition.valeursAttendues.includes(vue);
    }
    const condition = this.expression(question.afficherSi);
    return !condition || estLeBooleen(condition.evaluer(this.environnement(question, rang)), true);
  }

  /** Validations croisées, sur l'ensemble de la saisie : seul un « faux » signale, l'inconnu ne décide rien. */
  private valider(): void {
    const general = this.environnement(null, 0);
    for (const validation of this.definition.validations ?? []) {
      if (estLeBooleen(this.expression(validation.expression)?.evaluer(general) ?? NUL, false)) {
        this.signaler(validation.codeQuestion, 'VALIDATION', validation.code, validation.message);
      }
    }
  }

  private environnement(lectrice: QuestionEvaluee | null, rang: number): Environnement {
    const groupeLecteur = lectrice ? this.groupeDe(lectrice)?.code ?? null : null;
    return { aujourdhui: this.aujourdhui, valeurDe: (code) => this.valeurLue(code, groupeLecteur, rang) };
  }

  private valeurLue(code: string, groupeLecteur: string | null, rang: number): Valeur {
    const lue = this.parCode.get(code);
    const groupe = lue ? this.groupeDe(lue) : null;
    if (!groupe) return this.valeurs.get(code) ?? NUL;
    if (groupe.code === groupeLecteur) return this.valeurs.get(`${code}[${rang}]`) ?? NUL;
    const lignes: Valeur[] = [];
    for (let ligne = 1; ligne <= (this.occurrences.get(groupe.code) as number); ligne++) {
      lignes.push(this.valeurs.get(`${code}[${ligne}]`) ?? NUL);
    }
    return liste(lignes);
  }

  /** Réponses brutes visibles par une condition simple : celles hors groupe, et celles de sa ligne. */
  private brutesVuesDe(question: QuestionEvaluee, rang: number): Map<string, string> {
    const vues = new Map<string, string>();
    const suffixe = `[${rang}]`;
    const groupe = this.groupeDe(question)?.code ?? null;
    for (const [cle, brute] of this.brutes) {
      if (!cle.endsWith(']')) {
        vues.set(cle, brute);
      } else if (groupe !== null && cle.endsWith(suffixe)) {
        const base = cle.substring(0, cle.length - suffixe.length);
        if (this.groupeDe(this.parCode.get(base) as QuestionEvaluee)?.code === groupe) vues.set(base, brute);
      }
    }
    return vues;
  }

  private groupeDe(question: QuestionEvaluee): SectionEvaluee | null {
    const section = question.section ? this.sections.get(question.section) : undefined;
    return section?.repetable ? section : null;
  }

  /** Expression analysée une fois; une définition corrompue ne lit rien (le serveur l'aurait refusée). */
  private expression(source: string | null | undefined): Expression | null {
    if (!source || estBlanc(source)) {
      return null;
    }
    if (!this.expressions.has(source)) {
      this.expressions.set(source, analyserSansErreur(source));
    }
    return this.expressions.get(source) as Expression | null;
  }

  private signaler(cle: string, nature: NatureDAnomalie, code: string, message: string): void {
    this.anomalies.push({ cle, nature, code, message });
  }
}

function estLeBooleen(valeur: Valeur, attendu: boolean): boolean {
  return valeur.nature === 'booleen' && valeur.valeur === attendu;
}

function analyserSansErreur(source: string): Expression | null {
  try {
    return Expression.analyser(source);
  } catch {
    return null;
  }
}

/** `String.compareTo` de Java : par unités UTF-16, ce que fait aussi la comparaison native de JavaScript. */
function comparerCommeJava(a: string, b: string): number {
  return a < b ? -1 : a > b ? 1 : 0;
}
