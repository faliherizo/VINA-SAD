import {
  Environnement,
  Expression,
  NUL,
  VRAI,
  Valeur,
  estBlanc,
  lireJour,
  lireNombre,
  pourLaFiche,
  rogner,
  texte,
} from './expressions';
import { Traduction, livre } from '../noyau/textes-livres';
import { LIBELLES_EVALUATION_FORMULAIRE } from './libelles-evaluation-formulaire';

/** Les messages des anomalies d'une saisie, par clé (critère 1.2, ADR-0122). */
export type TraductionDeLEvaluation = Traduction<Extract<keyof typeof LIBELLES_EVALUATION_FORMULAIRE, string>>;

/**
 * Évaluation d'une saisie contre la définition publiée d'un formulaire (critère 4.3 du Devis,
 * ADR-0032) — traduction de {@code EvaluateurDeFormulaire} côté serveur, vérifiée par les mêmes cas
 * partagés. L'écran s'en sert pour poser, calculer et valider au fil de la frappe; le serveur refait
 * tout à l'enregistrement, et c'est son verdict qui compte.
 */

export interface ChoixEvalue {
  readonly code: string;
  readonly libelle?: string;
}

export interface QuestionEvaluee {
  readonly code: string;
  readonly libelle: string;
  readonly type: string;
  readonly choix: readonly ChoixEvalue[];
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

export interface Anomalie {
  readonly cle: string;
  readonly nature: NatureDAnomalie;
  readonly code: string;
  readonly message: string;
}

export interface Evaluation {
  readonly retenues: Readonly<Record<string, string>>;
  readonly posees: readonly string[];
  readonly occurrences: Readonly<Record<string, number>>;
  readonly anomalies: readonly Anomalie[];
  /** Valeurs calculées, par clé — vides quand le calcul est inconnu. */
  readonly calculs: Readonly<Record<string, string>>;
}

const CLE_REPETEE = /^(.+)\[([0-9]{1,3})\]$/;

/** Valeur d'une réponse brute dans le langage d'expressions, selon le type de la question. */
export function valeurDeLaReponse(question: QuestionEvaluee, brute: string | null | undefined): Valeur {
  if (brute == null || estBlanc(brute)) {
    return NUL;
  }
  const reponse = rogner(brute);
  switch (question.type) {
    case 'NUMERIQUE':
      return lireNombre(reponse);
    case 'DATE':
      return lireJour(reponse);
    case 'OUI_NON': {
      const majuscules = reponse.toUpperCase();
      if (majuscules === 'OUI') return VRAI;
      return majuscules === 'NON' ? { nature: 'booleen', valeur: false } : NUL;
    }
    case 'CHOIX_MULTIPLE':
      return { nature: 'liste', elements: codesChoisis(reponse).map(texte) };
    default:
      return texte(reponse);
  }
}

/** Une réponse non vide est-elle recevable ? Mêmes règles que {@code Question.accepte}. */
export function estRecevable(question: QuestionEvaluee, valeur: string): boolean {
  switch (question.type) {
    case 'OUI_NON':
      return ['OUI', 'NON'].includes(valeur.toUpperCase());
    case 'ECHELLE':
    case 'CHOIX_UNIQUE':
      return question.choix.some((option) => option.code.toUpperCase() === valeur.toUpperCase());
    case 'NUMERIQUE':
      return /^-?\d+([.,]\d+)?$/.test(valeur);
    case 'DATE':
      return lireJour(rogner(valeur)).nature !== 'nul';
    case 'CHOIX_MULTIPLE': {
      const codes = codesChoisis(valeur);
      return (
        codes.length > 0 &&
        new Set(codes).size === codes.length &&
        codes.every((code) => question.choix.some((option) => option.code === code))
      );
    }
    default:
      return true;
  }
}

function codesChoisis(reponse: string): string[] {
  return reponse
    .split(',')
    .map(rogner)
    .filter((code) => code.length > 0);
}

/** Évalue une saisie; {@code aujourdhui} est la date du jour en jours depuis le 1970-01-01. */
/**
 * @param t les messages des anomalies dans la langue de l'écran (ADR-0122); le français livré à défaut. Le message
 *          d'une validation croisée est celui que l'auteur du formulaire a rédigé, rendu tel quel.
 */
export function evaluerFormulaire(
  definition: DefinitionEvaluee,
  reponses: Readonly<Record<string, string>>,
  aujourdhui: number,
  t: TraductionDeLEvaluation = livre(LIBELLES_EVALUATION_FORMULAIRE),
): Evaluation {
  return new Evaluateur(definition, reponses, aujourdhui, t).evaluer();
}

class Evaluateur {
  private readonly parCode = new Map<string, QuestionEvaluee>();
  private readonly sections = new Map<string, SectionEvaluee>();
  private readonly expressions = new Map<string, Expression | null>();
  private readonly occurrences = new Map<string, number>();
  private readonly valeurs = new Map<string, Valeur>();
  private readonly brutes = new Map<string, string>();
  private readonly retenues: Record<string, string> = {};
  private readonly calculs: Record<string, string> = {};
  private readonly posees: string[] = [];
  private readonly anomalies: Anomalie[] = [];

  constructor(
    private readonly definition: DefinitionEvaluee,
    private readonly reponses: Readonly<Record<string, string>>,
    private readonly aujourdhui: number,
    private readonly t: TraductionDeLEvaluation,
  ) {
    definition.questions.forEach((question) => this.parCode.set(question.code, question));
    (definition.sections ?? []).forEach((section) => this.sections.set(section.code, section));
  }

  evaluer(): Evaluation {
    this.compterLesOccurrences();
    for (const question of this.definition.questions) {
      const groupe = this.groupeDe(question);
      if (!groupe) {
        this.traiter(question, question.code, 0);
        continue;
      }
      for (let rang = 1; rang <= (this.occurrences.get(groupe.code) ?? 0); rang++) {
        this.traiter(question, `${question.code}[${rang}]`, rang);
      }
    }
    this.valider();
    return {
      retenues: { ...this.retenues },
      posees: [...this.posees],
      occurrences: Object.fromEntries(this.occurrences),
      anomalies: [...this.anomalies],
      calculs: { ...this.calculs },
    };
  }

  private compterLesOccurrences(): void {
    for (const section of this.sections.values()) {
      if (section.repetable) this.occurrences.set(section.code, 0);
    }
    for (const cle of Object.keys(this.reponses)) {
      const repetee = CLE_REPETEE.exec(cle);
      const base = repetee ? repetee[1] : cle;
      const question = this.parCode.get(base);
      if (!question) {
        this.signaler(cle, 'INCONNUE', base, this.t('ecran.evaluation-formulaire.question-inconnue', { cle }));
        continue;
      }
      const groupe = this.groupeDe(question);
      if (Boolean(repetee) !== Boolean(groupe)) {
        this.signaler(
          cle,
          'INCONNUE',
          base,
          repetee
            ? this.t('ecran.evaluation-formulaire.ne-se-repete-pas', { question: question.libelle })
            : this.t('ecran.evaluation-formulaire.se-repete', { question: question.libelle }),
        );
        continue;
      }
      if (groupe && repetee) {
        const rang = Number(repetee[2]);
        if (rang > 0 && String(rang) !== repetee[2]) {
          this.signaler(cle, 'INCONNUE', question.code, this.t('ecran.evaluation-formulaire.rang-sans-zero', { cle }));
          continue;
        }
        if (rang < 1 || rang > groupe.maximum) {
          this.signaler(cle, 'INCONNUE', question.code, this.t('ecran.evaluation-formulaire.lignes-au-plus', { groupe: groupe.libelle, maximum: groupe.maximum }));
          continue;
        }
        this.occurrences.set(groupe.code, Math.max(this.occurrences.get(groupe.code) ?? 0, rang));
      }
    }
  }

  private traiter(question: QuestionEvaluee, cle: string, rang: number): void {
    const brute = Object.prototype.hasOwnProperty.call(this.reponses, cle) ? this.reponses[cle] : undefined;
    const saisie = brute != null && !estBlanc(brute);
    if (!this.estPosee(question, rang)) {
      if (saisie) {
        this.signaler(cle, 'HORS_PARCOURS', question.code, this.t('ecran.evaluation-formulaire.hors-parcours', { question: question.libelle }));
      }
      return;
    }
    this.posees.push(cle);
    if (question.type === 'CALCUL') {
      const calcul = this.expression(question.calcul);
      const calculee = calcul ? calcul.evaluer(this.environnement(question, rang)) : NUL;
      this.valeurs.set(cle, calculee);
      const ecrite = pourLaFiche(calculee);
      this.calculs[cle] = ecrite;
      if (ecrite.length > 0) this.retenues[cle] = ecrite;
      return;
    }
    if (!saisie) {
      if (question.obligatoire) {
        this.signaler(cle, 'MANQUANTE', question.code, this.t('ecran.evaluation-formulaire.obligatoire', { question: question.libelle }));
      }
      return;
    }
    const valeur = brute as string;
    if (!estRecevable(question, valeur)) {
      this.signaler(cle, 'IRRECEVABLE', question.code, this.t('ecran.evaluation-formulaire.non-recevable', { question: question.libelle }));
      return;
    }
    this.retenues[cle] = rogner(valeur);
    this.brutes.set(cle, rogner(valeur));
    this.valeurs.set(cle, valeurDeLaReponse(question, valeur));
  }

  private estPosee(question: QuestionEvaluee, rang: number): boolean {
    if (question.condition) {
      const vue = this.brutesVuesDe(question, rang).get(question.condition.codeQuestion);
      return vue !== undefined && question.condition.valeursAttendues.includes(vue);
    }
    const condition = this.expression(question.afficherSi);
    if (!condition) {
      return true;
    }
    const resultat = condition.evaluer(this.environnement(question, rang));
    return resultat.nature === 'booleen' && resultat.valeur;
  }

  private valider(): void {
    const general = this.environnement(null, 0);
    for (const validation of this.definition.validations ?? []) {
      const expression = this.expression(validation.expression);
      const resultat = expression ? expression.evaluer(general) : NUL;
      if (resultat.nature === 'booleen' && !resultat.valeur) {
        this.signaler(validation.codeQuestion, 'VALIDATION', validation.code, validation.message);
      }
    }
  }

  private environnement(lectrice: QuestionEvaluee | null, rang: number): Environnement {
    const groupeLecteur = lectrice ? (this.groupeDe(lectrice)?.code ?? null) : null;
    return {
      aujourdhui: this.aujourdhui,
      valeurDe: (code: string): Valeur => {
        const lue = this.parCode.get(code);
        if (!lue) return NUL;
        const groupe = this.groupeDe(lue);
        if (!groupe) return this.valeurs.get(code) ?? NUL;
        if (groupe.code === groupeLecteur) return this.valeurs.get(`${code}[${rang}]`) ?? NUL;
        const lignes: Valeur[] = [];
        for (let ligne = 1; ligne <= (this.occurrences.get(groupe.code) ?? 0); ligne++) {
          lignes.push(this.valeurs.get(`${code}[${ligne}]`) ?? NUL);
        }
        return { nature: 'liste', elements: lignes };
      },
    };
  }

  private brutesVuesDe(question: QuestionEvaluee, rang: number): Map<string, string> {
    const vues = new Map<string, string>();
    const suffixe = `[${rang}]`;
    const groupe = this.groupeDe(question)?.code ?? null;
    for (const [cle, brute] of this.brutes) {
      if (!cle.endsWith(']')) {
        vues.set(cle, brute);
      } else if (groupe !== null && cle.endsWith(suffixe)) {
        const base = cle.substring(0, cle.length - suffixe.length);
        const lue = this.parCode.get(base);
        if (lue && this.groupeDe(lue)?.code === groupe) vues.set(base, brute);
      }
    }
    return vues;
  }

  private groupeDe(question: QuestionEvaluee): SectionEvaluee | null {
    const section = question.section ? this.sections.get(question.section) : undefined;
    return section?.repetable ? section : null;
  }

  /** Expression analysée une fois; une expression invalide (définition corrompue) ne lit rien. */
  private expression(source: string | null | undefined): Expression | null {
    if (!source || source.trim().length === 0) {
      return null;
    }
    if (!this.expressions.has(source)) {
      try {
        this.expressions.set(source, Expression.analyser(source));
      } catch {
        this.expressions.set(source, null);
      }
    }
    return this.expressions.get(source) ?? null;
  }

  private signaler(cle: string, nature: NatureDAnomalie, code: string, message: string): void {
    this.anomalies.push({ cle, nature, code, message });
  }
}
