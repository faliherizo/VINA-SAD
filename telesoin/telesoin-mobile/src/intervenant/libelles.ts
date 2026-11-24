import { EtatDeSaisie } from './file-de-saisies';
import { BilanDeSynchronisation } from './synchroniseur';
import { ProvenanceDuPaquet } from './tournee';

/**
 * Libellés de l'écran « Ma tournée », en un seul endroit : l'écran n'écrit aucune phrase lui-même, ce qui
 * prépare une traduction et garde les tournures cohérentes d'un état à l'autre.
 */
export const libelles = {
  titre: 'Ma tournée',
  onglet: 'Tournée',
  /** Canal Android des avis poussés (ADR-0095) : son nom se lit dans les réglages du téléphone. */
  canalDesNotifications: 'Changements de tournée',
  chargement: 'Chargement de la tournée…',
  aucuneVisite: 'Aucune visite à votre horaire pour cette période.',
  aucunPaquet:
    "Aucune tournée sur l'appareil, et le serveur ne répond pas. Réessayez quand le réseau sera revenu.",
  memoireSeule:
    "Cet appareil n'offre pas de trousseau sécurisé : la tournée et vos saisies restent en mémoire seulement et "
    + "disparaissent si l'application est fermée. Synchronisez avant de la fermer.",
  chiffre: "Tournée gardée chiffrée sur l'appareil; la clé est dans le trousseau du système.",
  consignes: 'Consignes de sécurité',
  aucuneConsigne: 'Aucune consigne de sécurité en vigueur.',
  plan: "Plan d'intervention en vigueur",
  aucunPlan: 'Aucun plan en vigueur.',
  adresse: 'Adresse',
  adresseInconnue: 'Adresse non consignée à la fiche.',
  annulee: 'Visite annulée',
  ouvrir: 'Ouvrir la fiche',
  fermer: 'Fermer la fiche',
  confirmation: 'Confirmer le service rendu',
  statut: 'Statut de réalisation',
  motif: 'Motif de non-réalisation',
  precision: 'Précision du motif',
  precisionExigee: 'Précision du motif (exigée)',
  choisi: 'choisi',
  debut: 'Début (AAAA-MM-JJTHH:MM)',
  fin: 'Fin (AAAA-MM-JJTHH:MM)',
  confirmer: 'Mettre la confirmation en file',
  note: "Note d'intervention",
  typeDeNote: 'Type de note',
  texteDeNote: 'Texte de la note',
  duree: 'Durée en minutes',
  noter: 'Mettre la note en file',
  brouillonChiffre: 'Note en cours gardée chiffrée sur l’appareil : elle se reprend après fermeture.',
  brouillonMemoire:
    'Note en cours gardée en mémoire seulement : sans trousseau sécurisé, elle disparaît si l’application est '
    + 'fermée.',
  synchroniser: 'Synchroniser maintenant',
  saisies: 'Mes saisies',
  aucuneSaisie: 'Aucune saisie depuis le téléchargement.',
  enFile: 'Saisie gardée sur l’appareil; elle partira au retour du réseau.',
  confirmationNature: 'Confirmation',
  noteNature: 'Note',
} as const;

const ETATS: Readonly<Record<EtatDeSaisie, string>> = {
  'en-attente': 'En attente d’envoi',
  envoyee: 'Envoyée',
  'en-conflit': 'En conflit : une tâche de réconciliation est ouverte',
  refusee: 'Refusée',
};

export function libelleDeLEtat(etat: EtatDeSaisie): string {
  return ETATS[etat];
}

export function provenance(provenanceDuPaquet: ProvenanceDuPaquet, telechargeA: string | null): string {
  if (provenanceDuPaquet === 'serveur') {
    return 'Tournée à jour, téléchargée à l’instant.';
  }
  return provenanceDuPaquet === 'appareil'
    ? `Hors ligne : tournée téléchargée le ${telechargeA ?? '—'}.`
    : libelles.aucunPaquet;
}

export function expiration(expireA: string): string {
  return `Cette tournée s’effacera de l’appareil le ${expireA}, réseau ou non.`;
}

export function bilan(resultat: BilanDeSynchronisation): string {
  const parties = [`${resultat.envoyees} envoyée(s)`, `${resultat.enConflit} en conflit`,
    `${resultat.refusees} refusée(s)`, `${resultat.restantes} en attente`];
  if (resultat.horsLigne) {
    return `Pas de réseau : ${parties.join(', ')}. Rien n’est perdu, l’envoi reprendra.`;
  }
  if (resultat.refusDuServeur !== null) {
    return `Le serveur a refusé l’envoi (${resultat.refusDuServeur}) : ${parties.join(', ')}.`;
  }
  return `Synchronisation terminée : ${parties.join(', ')}.`;
}
