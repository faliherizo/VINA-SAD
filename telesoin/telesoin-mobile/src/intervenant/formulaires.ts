import { questionsPosees } from '../local/parcours';
import type { OptionDeReponse } from '../services/contrats';
import {
  ContenuDeFormulaire, FormulaireDeTournee, PaquetDeTournee, PreremplissageDeTournee, QuestionDeTournee,
  SectionDeTournee, ValeurEmportee, VisiteDeTournee,
} from './contrats';
import { Evaluation, evaluerFormulaire } from './langage/evaluation';
import { VERSION_DU_LANGAGE } from './langage/expression';
import { joursDepuisEpoque, rogner } from './langage/valeurs';
import { Construction } from './saisie';

/**
 * Formulaires de l'intervenant remplis hors ligne (critères 4.9 et 6.8 du Devis, ADR-0118, ADR-0129, ADR-0140) : ceux
 * que le paquet a emportés pour l'usager visité, dates et choix multiples compris, et — depuis ADR-0140 — calculs,
 * sections répétées, conditions et validations croisées, évalués sur l'appareil par le même langage que le serveur — et,
 * depuis ADR-0143, préremplis des valeurs du dossier que le paquet a emportées, datées. Le serveur refait toute
 * l'évaluation au retour du réseau et compare les valeurs du dossier reprises à la valeur courante; un écart y devient
 * un conflit conservé.
 */

export const libellesDesFormulaires = {
  titre: 'Formulaires',
  aucun: 'Aucun formulaire ne s’applique à cette personne.',
  enLigneSeulement: 'à remplir en ligne : ses calculs, ses sections ou ses règles ne se font pas sur l’appareil',
  choisir: 'Formulaire à remplir',
  mettreEnFile: 'Mettre le formulaire en file',
  incomplet: 'Répondez aux questions obligatoires : ',
  nombre: 'Écrivez un nombre à : ',
  date: 'Écrivez une date qui existe, au format AAAA-MM-JJ, à : ',
  formatDeDate: 'Date au format AAAA-MM-JJ, par exemple 2027-03-01.',
  choixMultiple: 'Cochez seulement des choix offerts à : ',
  plusieursChoix: 'Plusieurs choix possibles.',
  aMettreAJour: 'à remplir en ligne : il exige une version plus récente de l’application; mettez-la à jour pour le '
    + 'remplir sans réseau',
  aCorriger: 'Corrigez avant de mettre en file : ',
  ajouterUneLigne: 'Ajouter une ligne',
  retirerLaLigne: 'Retirer la dernière ligne',
  ligne: (rang: number) => `Ligne ${rang}`,
  calculInconnu: 'Pas encore calculé : répondez aux questions dont il dépend.',
  calcule: 'Calculé sur l’appareil, recalculé par le serveur à la synchronisation.',
  valeurDuDossier: (jour: string, source: string) => `Valeur du dossier au ${jour} — ${source}`,
} as const;

/** Les valeurs de préremplissage d'un formulaire, par code de question. */
export type Preremplissages = Readonly<Record<string, PreremplissageDeTournee>>;

/** Ce que l'appareil peut faire d'un formulaire emporté. */
export type EtatSurCetAppareil = 'remplissable' | 'enLigne' | 'aMettreAJour';

/** Le formulaire use-t-il du langage d'expressions (ADR-0140) ? */
export function exigeLeLangage(formulaire: FormulaireDeTournee): boolean {
  return (formulaire.langage ?? 0) > 0;
}

/** Un formulaire qui exige une version du langage plus récente que celle de l'appareil ne se remplit pas ici. */
export function etatSurCetAppareil(formulaire: FormulaireDeTournee): EtatSurCetAppareil {
  if ((formulaire.langage ?? 0) > VERSION_DU_LANGAGE) {
    return 'aMettreAJour';
  }
  return formulaire.remplissable ? 'remplissable' : 'enLigne';
}

/**
 * La date du jour au calendrier de l'établissement, en jours depuis le 1970-01-01 : celle que le serveur lira au rejeu
 * pour `aujourdhui()`. Sans fuseau (serveur antérieur) ou sans base horaire, la date locale de l'appareil.
 */
export function jourDeLEtablissement(instant: Date, fuseau: string | undefined): number {
  const parties = fuseau ? partiesDuJour(instant, fuseau) : null;
  if (parties) {
    return joursDepuisEpoque(parties[0], parties[1], parties[2]);
  }
  return joursDepuisEpoque(instant.getFullYear(), instant.getMonth() + 1, instant.getDate());
}

function partiesDuJour(instant: Date, fuseau: string): readonly [number, number, number] | null {
  try {
    const parties = new Intl.DateTimeFormat('en-CA', { timeZone: fuseau, year: 'numeric', month: '2-digit',
      day: '2-digit' }).formatToParts(instant);
    const lire = (nature: string) => Number(parties.find((partie) => partie.type === nature)?.value);
    return [lire('year'), lire('month'), lire('day')];
  } catch {
    return null;
  }
}

/**
 * L'évaluation en direct d'un formulaire à expressions : questions posées, calculs, anomalies. Les saisies sont rognées
 * d'abord, comme le fait le chemin d'origine : le serveur reçoit exactement ce qui a été évalué ici (il refuserait un
 * nombre entouré d'espaces).
 */
export function evaluerLaVisite(
  formulaire: FormulaireDeTournee,
  reponses: Readonly<Record<string, string>>,
  aujourdhui: number,
): Evaluation {
  const rognees = Object.fromEntries(Object.entries(reponses).map(([cle, valeur]) => [cle, rogner(valeur)]));
  return evaluerFormulaire({ questions: formulaire.questions, sections: formulaire.sections,
    validations: formulaire.validations }, rognees, aujourdhui);
}

/** Les questions d'une section, dans l'ordre. */
export function questionsDeLaSection(formulaire: FormulaireDeTournee, section: string): readonly QuestionDeTournee[] {
  return formulaire.questions.filter((question) => question.section === section);
}

/** Ajoute une ligne vide à un groupe répétable, sans passer son maximum : la ligne compte dès qu'une clé la porte. */
export function ajouterUneLigne(
  formulaire: FormulaireDeTournee,
  section: SectionDeTournee,
  reponses: Readonly<Record<string, string>>,
  lignes: number,
): Readonly<Record<string, string>> {
  const premiere = questionsDeLaSection(formulaire, section.code)[0];
  if (!premiere || lignes >= section.maximum) {
    return reponses;
  }
  return { ...reponses, [`${premiere.code}[${lignes + 1}]`]: reponses[`${premiere.code}[${lignes + 1}]`] ?? '' };
}

/** Retire la dernière ligne d'un groupe répétable et toutes ses réponses. */
export function retirerLaDerniereLigne(
  formulaire: FormulaireDeTournee,
  section: SectionDeTournee,
  reponses: Readonly<Record<string, string>>,
  lignes: number,
): Readonly<Record<string, string>> {
  const cles = new Set(questionsDeLaSection(formulaire, section.code).map((question) => `${question.code}[${lignes}]`));
  return Object.fromEntries(Object.entries(reponses).filter(([cle]) => !cles.has(cle)));
}

const NOMBRE = /^-?\d+([.,]\d+)?$/;
const DATE = /^(\d{4})-(\d{2})-(\d{2})$/;
const SEPARATEUR = ',';

/** Les formulaires de l'usager visité; aucun d'un serveur antérieur. */
export function formulairesDe(paquet: PaquetDeTournee, visite: VisiteDeTournee): readonly FormulaireDeTournee[] {
  const codes = paquet.dossiers.find((dossier) => dossier.usager === visite.usager)?.formulaires ?? [];
  return (paquet.formulaires ?? []).filter((formulaire) => codes.includes(formulaire.code));
}

/** Les valeurs du dossier emportées pour ce formulaire et l'usager visité (ADR-0143); aucune d'un serveur antérieur. */
export function preremplissagesDe(
  paquet: PaquetDeTournee,
  visite: VisiteDeTournee,
  formulaire: FormulaireDeTournee,
): Preremplissages {
  const valeurs = paquet.dossiers.find((dossier) => dossier.usager === visite.usager)?.preremplissages ?? [];
  return Object.fromEntries(valeurs.filter((valeur) => valeur.formulaire === formulaire.code)
    .map((valeur) => [valeur.question, valeur]));
}

/** Les réponses d'un formulaire qu'on ouvre : les valeurs du dossier emportées, que la personne garde ou remplace. */
export function reponsesPreremplies(preremplis: Preremplissages): Readonly<Record<string, string>> {
  return Object.fromEntries(Object.entries(preremplis).map(([question, valeur]) => [question, valeur.valeur]));
}

/** « Valeur du dossier au 2027-03-01 — Nom (fiche de l'usager) » : le jour de la lecture au calendrier de l'établissement. */
export function mentionDuDossier(valeur: PreremplissageDeTournee, fuseau: string | undefined): string {
  const lue = new Date(valeur.lueA);
  const parties = fuseau ? partiesDuJour(lue, fuseau) : null;
  const jour = parties ? parties.map((partie, rang) => String(partie).padStart(rang === 0 ? 4 : 2, '0')).join('-')
    : valeur.lueA.slice(0, 10);
  return libellesDesFormulaires.valeurDuDossier(jour, valeur.libelle);
}

/**
 * Les valeurs du dossier que les réponses retenues ont reprises telles quelles : le serveur les comparera à la valeur
 * courante. Une réponse que la personne a changée est la sienne, et ne part pas avec sa valeur du dossier.
 */
function reprises(
  reponses: Readonly<Record<string, string>>,
  preremplis: Preremplissages,
): Readonly<Record<string, ValeurEmportee>> {
  return Object.fromEntries(Object.entries(preremplis)
    .filter(([question, valeur]) => (reponses[question] ?? '').trim() !== ''
      && (reponses[question] ?? '').trim() === valeur.valeur.trim())
    .map(([question, valeur]) => [question, { valeur: valeur.valeur, lueA: valeur.lueA }]));
}

function avecLesReprises(contenu: ContenuDeFormulaire, preremplis: Preremplissages): ContenuDeFormulaire {
  const valeurs = reprises(contenu.reponses, preremplis);
  return Object.keys(valeurs).length === 0 ? contenu : { ...contenu, preremplissages: valeurs };
}

/** Les codes cochés d'un choix multiple, conservé comme le serveur le lit : « A,B ». */
export function codesChoisis(valeur: string): readonly string[] {
  return valeur.split(SEPARATEUR).map((code) => code.trim()).filter((code) => code !== '');
}

/** Coche ou décoche un code; la réponse garde l'ordre des choix offerts, quel que soit l'ordre des gestes. */
export function basculerUnChoix(valeur: string, code: string, choix: readonly OptionDeReponse[]): string {
  const coches = new Set(codesChoisis(valeur));
  if (coches.has(code)) {
    coches.delete(code);
  } else {
    coches.add(code);
  }
  return choix.filter((option) => coches.has(option.code)).map((option) => option.code).join(SEPARATEUR);
}

/** Un jour du calendrier, comme `LocalDate.parse` le lit au serveur : le 30 février n'existe pas. */
function estUneDate(valeur: string): boolean {
  const parties = DATE.exec(valeur);
  if (!parties) {
    return false;
  }
  const [annee, mois, jour] = [Number(parties[1]), Number(parties[2]), Number(parties[3])];
  const lue = new Date(Date.UTC(annee, mois - 1, jour));
  return lue.getUTCFullYear() === annee && lue.getUTCMonth() === mois - 1 && lue.getUTCDate() === jour;
}

/** Au moins un code, chacun offert, aucun répété : la règle du serveur (`Question.accepte`). */
function estUnChoixMultiple(valeur: string, question: QuestionDeTournee): boolean {
  const codes = codesChoisis(valeur);
  return codes.length > 0 && new Set(codes).size === codes.length
    && codes.every((code) => question.choix.some((option) => option.code === code));
}

const LISIBLE: Readonly<Record<string, (valeur: string, question: QuestionDeTournee) => boolean>> = {
  NUMERIQUE: (valeur) => NOMBRE.test(valeur),
  DATE: estUneDate,
  CHOIX_MULTIPLE: estUnChoixMultiple,
};

const MESSAGE_ILLISIBLE: Readonly<Record<string, string>> = {
  NUMERIQUE: libellesDesFormulaires.nombre,
  DATE: libellesDesFormulaires.date,
  CHOIX_MULTIPLE: libellesDesFormulaires.choixMultiple,
};

/** Le premier type dont une réponse ne se lit pas, avec les questions concernées; `null` si tout se lit. */
function illisibles(posees: readonly QuestionDeTournee[], donnee: (code: string) => string): string | null {
  for (const type of Object.keys(LISIBLE)) {
    const fautives = posees.filter((question) => question.type === type && donnee(question.code) !== ''
      && !LISIBLE[type]!(donnee(question.code), question));
    if (fautives.length > 0) {
      return MESSAGE_ILLISIBLE[type] + fautives.map((question) => question.libelle).join('; ');
    }
  }
  return null;
}

/**
 * Les réponses aux questions posées, ou ce qui manque. Un formulaire à expressions est évalué comme au serveur : la
 * fiche emporte les réponses retenues et les valeurs calculées, que le serveur recalcule et compare.
 *
 * @param aujourdhui date du jour de l'établissement, en jours depuis le 1970-01-01 (`jourDeLEtablissement`)
 * @param preremplis les valeurs du dossier emportées pour ce formulaire (`preremplissagesDe`) : celles que les réponses
 *                   reprennent partent avec la fiche, pour que le serveur les compare (ADR-0143)
 */
export function construireFormulaire(
  formulaire: FormulaireDeTournee,
  reponses: Readonly<Record<string, string>>,
  aujourdhui = 0,
  preremplis: Preremplissages = {},
): Construction<ContenuDeFormulaire> {
  const construit = construireSansLeDossier(formulaire, reponses, aujourdhui);
  return 'erreur' in construit ? construit : { contenu: avecLesReprises(construit.contenu, preremplis) };
}

function construireSansLeDossier(
  formulaire: FormulaireDeTournee,
  reponses: Readonly<Record<string, string>>,
  aujourdhui: number,
): Construction<ContenuDeFormulaire> {
  if (exigeLeLangage(formulaire)) {
    return construireAvecLeLangage(formulaire, evaluerLaVisite(formulaire, reponses, aujourdhui));
  }
  const posees = questionsPosees(formulaire.questions, reponses);
  const donnee = (code: string) => (reponses[code] ?? '').trim();
  const manquantes = posees.filter((question) => question.obligatoire && donnee(question.code) === '');
  if (manquantes.length > 0) {
    return { erreur: libellesDesFormulaires.incomplet + manquantes.map((question) => question.libelle).join('; ') };
  }
  const erreur = illisibles(posees, donnee);
  if (erreur !== null) {
    return { erreur };
  }
  return {
    contenu: {
      code: formulaire.code,
      numeroVersion: formulaire.numeroVersion,
      reponses: Object.fromEntries(posees.filter((question) => donnee(question.code) !== '')
        .map((question) => [question.code, donnee(question.code)])),
    },
  };
}

function construireAvecLeLangage(formulaire: FormulaireDeTournee, evaluation: Evaluation): Construction<ContenuDeFormulaire> {
  const manquantes = evaluation.anomalies.filter((anomalie) => anomalie.nature === 'MANQUANTE');
  if (manquantes.length > 0) {
    return { erreur: libellesDesFormulaires.incomplet + manquantes.map((anomalie) => libelleDe(formulaire, anomalie.code)
      + rangDe(anomalie.cle)).join('; ') };
  }
  if (evaluation.anomalies.length > 0) {
    return { erreur: libellesDesFormulaires.aCorriger + evaluation.anomalies.map((anomalie) => anomalie.message).join(' ') };
  }
  return { contenu: { code: formulaire.code, numeroVersion: formulaire.numeroVersion, reponses: evaluation.retenues } };
}

function libelleDe(formulaire: FormulaireDeTournee, code: string): string {
  return formulaire.questions.find((question) => question.code === code)?.libelle ?? code;
}

function rangDe(cle: string): string {
  const rang = /\[([0-9]+)\]$/.exec(cle)?.[1];
  return rang ? ` (${libellesDesFormulaires.ligne(Number(rang)).toLowerCase()})` : '';
}
