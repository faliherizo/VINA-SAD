import { BilanDesReponses, DiscussionDEquipe, IssueDeLEnvoi, MessageDuFil, NatureDuFil } from './echanges';

/** Libellés de l'écran « Messages de l'équipe » de l'intervenante (M09) : l'écran n'écrit aucune phrase lui-même. */
export const libellesDesEchanges = {
  titre: "Messages de l'équipe",
  onglet: 'Messages',
  ongletComplet: "Messages de l'équipe",
  rappel: 'Échanges réservés aux membres de chaque fil : rien de ce qui s’écrit ici ne sort de l’équipe.',
  chargement: 'Chargement des messages…',
  aucun: "Vous ne faites partie d'aucun fil d'échanges.",
  echec: "Les messages n'ont pas pu être lus. Ils exigent le réseau.",
  reessayer: 'Réessayer',
  aucunMessage: 'Aucun message dans ce fil.',
  ouvrir: (nom: string, nonLus: number) => (nonLus > 0 ? `${nom}, ${nonLus} non lu${nonLus > 1 ? 's' : ''}` : nom),
  retour: 'Retour aux fils',
  reponse: 'Votre réponse',
  envoyer: 'Envoyer',
  lectureSeule: 'Ce fil se lit seulement : vous ne pouvez pas y écrire.',
  supprime: 'Message supprimé.',
  prive: (nom: string) => `En privé à ${nom}`,
  moi: 'Vous',
  enAttente: (nombre: number) =>
    `${nombre} réponse${nombre > 1 ? 's' : ''} en attente du réseau : envoi${nombre > 1 ? 's' : ''} au retour.`,
} as const;

const NATURES: Readonly<Record<NatureDuFil, string>> = {
  EQUIPE: "Groupe de l'équipe",
  TRANSVERSE: 'Groupe',
  A_DEUX: 'À deux',
};

const deux = (n: number) => String(n).padStart(2, '0');

/** « 08 h 12 » le jour même, « 6 déc. » avant : l'heure au fuseau de l'appareil, qui est celui où l'on lit. */
export function momentDuMessage(iso: string, maintenant: Date): string {
  const quand = new Date(iso);
  if (quand.toDateString() === maintenant.toDateString()) {
    return `${deux(quand.getHours())} h ${deux(quand.getMinutes())}`;
  }
  return quand.toLocaleDateString('fr-CA', { day: 'numeric', month: 'short' });
}

/** La ligne sous le nom du fil : sa nature, et le dernier message avec son auteur. « Non lu » est écrit, pas coloré. */
export function resumeDeLaDiscussion(discussion: DiscussionDEquipe, maintenant: Date): string {
  const parties: string[] = [NATURES[discussion.nature]];
  if (discussion.nonLus > 0) {
    parties.push(discussion.nonLus > 1 ? `${discussion.nonLus} non lus` : 'Non lu');
  }
  if (discussion.dernierMessageLe) {
    parties.push(momentDuMessage(discussion.dernierMessageLe, maintenant));
  }
  const dernier = discussion.apercu
    ? `${discussion.dernierAuteur ? `${discussion.dernierAuteur} : ` : ''}${discussion.apercu}`
    : null;
  return dernier ? `${parties.join(' · ')}\n${dernier}` : parties.join(' · ');
}

/** L'en-tête d'un message : son auteur (« Vous » pour soi) et son heure. */
export function enTeteDuMessage(message: MessageDuFil, moi: string, maintenant: Date): string {
  const auteur = message.auteur === moi ? libellesDesEchanges.moi : message.nomAuteur;
  return `${auteur} · ${momentDuMessage(message.envoyeLe, maintenant)}`;
}

const ISSUES: Readonly<Record<IssueDeLEnvoi, string>> = {
  envoye: 'Réponse envoyée.',
  'en-attente': 'Pas de réseau : la réponse attend sur l’appareil, chiffrée, et partira au retour du réseau.',
  refuse: 'Le serveur a refusé la réponse : le fil est peut-être fermé ou votre accès retiré.',
};

export function phraseDeLEnvoi(issue: IssueDeLEnvoi): string {
  return ISSUES[issue];
}

/** Ce que l'envoi des réponses en attente a donné, s'il y a quelque chose à dire. */
export function phraseDuBilan(bilan: BilanDesReponses): string | null {
  const phrases: string[] = [];
  if (bilan.envoyees > 0) {
    phrases.push(`${bilan.envoyees} réponse${bilan.envoyees > 1 ? 's' : ''} en attente envoyée${bilan.envoyees > 1 ? 's' : ''}.`);
  }
  if (bilan.refusees > 0) {
    phrases.push(`${bilan.refusees} réponse${bilan.refusees > 1 ? 's' : ''} refusée${bilan.refusees > 1 ? 's' : ''} par le serveur.`);
  }
  return phrases.length > 0 ? phrases.join(' ') : null;
}

export const correctionDuMessage = {
  vide: 'Écrivez votre réponse avant de l’envoyer.',
  'trop-long': 'Une réponse compte au plus 4000 caractères.',
} as const;
