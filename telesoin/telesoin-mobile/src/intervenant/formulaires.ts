import { questionsPosees } from '../local/parcours';
import type { OptionDeReponse } from '../services/contrats';
import { ContenuDeFormulaire, FormulaireDeTournee, PaquetDeTournee, QuestionDeTournee, VisiteDeTournee } from './contrats';
import { Construction } from './saisie';

/**
 * Formulaires de l'intervenant remplis hors ligne (critères 4.9 et 6.8 du Devis, ADR-0118, ADR-0129) : ceux que le
 * paquet a emportés pour l'usager visité, dates et choix multiples compris. Le serveur refait toute l'évaluation au
 * retour du réseau; ce qui est contrôlé ici évite seulement qu'une saisie manifestement illisible revienne en conflit.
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
} as const;

const NOMBRE = /^-?\d+([.,]\d+)?$/;
const DATE = /^(\d{4})-(\d{2})-(\d{2})$/;
const SEPARATEUR = ',';

/** Les formulaires de l'usager visité; aucun d'un serveur antérieur. */
export function formulairesDe(paquet: PaquetDeTournee, visite: VisiteDeTournee): readonly FormulaireDeTournee[] {
  const codes = paquet.dossiers.find((dossier) => dossier.usager === visite.usager)?.formulaires ?? [];
  return (paquet.formulaires ?? []).filter((formulaire) => codes.includes(formulaire.code));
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

/** Les réponses aux questions posées, ou ce qui manque. */
export function construireFormulaire(
  formulaire: FormulaireDeTournee,
  reponses: Readonly<Record<string, string>>,
): Construction<ContenuDeFormulaire> {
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
