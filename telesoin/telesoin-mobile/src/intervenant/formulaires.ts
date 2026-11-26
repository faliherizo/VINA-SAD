import { questionsPosees } from '../local/parcours';
import { ContenuDeFormulaire, FormulaireDeTournee, PaquetDeTournee, VisiteDeTournee } from './contrats';
import { Construction } from './saisie';

/**
 * Formulaires de l'intervenant remplis hors ligne (critères 4.9 et 6.8 du Devis, ADR-0118) : ceux que le paquet a
 * emportés pour l'usager visité. Le serveur refait toute l'évaluation au retour du réseau.
 */

export const libellesDesFormulaires = {
  titre: 'Formulaires',
  aucun: 'Aucun formulaire ne s’applique à cette personne.',
  enLigneSeulement: 'à remplir en ligne : ses calculs ou ses conditions ne se font pas sur l’appareil',
  choisir: 'Formulaire à remplir',
  mettreEnFile: 'Mettre le formulaire en file',
  incomplet: 'Répondez aux questions obligatoires : ',
  nombre: 'Écrivez un nombre à : ',
} as const;

const NOMBRE = /^-?\d+([.,]\d+)?$/;

/** Les formulaires de l'usager visité; aucun d'un serveur antérieur. */
export function formulairesDe(paquet: PaquetDeTournee, visite: VisiteDeTournee): readonly FormulaireDeTournee[] {
  const codes = paquet.dossiers.find((dossier) => dossier.usager === visite.usager)?.formulaires ?? [];
  return (paquet.formulaires ?? []).filter((formulaire) => codes.includes(formulaire.code));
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
  const illisibles = posees.filter((question) => question.type === 'NUMERIQUE' && donnee(question.code) !== ''
    && !NOMBRE.test(donnee(question.code)));
  if (illisibles.length > 0) {
    return { erreur: libellesDesFormulaires.nombre + illisibles.map((question) => question.libelle).join('; ') };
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
