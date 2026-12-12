/**
 * Ce qui reste à lire dans la messagerie de l'usager et du proche (US-610).
 *
 * <p>Le serveur ne tient qu'un drapeau « lu » par message, levé quand un lecteur le marque : le message qu'une personne
 * vient d'écrire reste donc « non lu » tant que l'équipe ne l'a pas ouvert. Rejouée contre l'API de la démonstration,
 * l'application comptait ainsi ses propres messages comme reçus — pastille augmentée et « Votre équipe vous a écrit »
 * annoncé à l'auteure elle-même, avec un « Marquer comme lu » sur son propre message. Ce qu'on a écrit soi-même n'est
 * jamais à lire.
 *
 * <p>Sans réseau ni React : la décision s'éprouve sous Node, l'écran ne fait qu'en tenir compte.
 */
import type { Message } from '../services/contrats';

type MessageLu = Pick<Message, 'auteur' | 'lu' | 'roleAuteur'>;

/** Le titre de qui écrit au nom de l'équipe soignante, tel que le serveur le déduit de sa session. */
const EQUIPE = 'INTERVENANT';

/**
 * Un message est à lire s'il ne l'a pas été, qu'un autre que soi l'a écrit, et que c'est l'équipe (US-632).
 *
 * <p>Le drapeau « lu » est unique par message, non par lecteur : le message du proche, adressé à l'équipe, levé
 * « lu » par l'usager qui ouvre ses messages, quittait la pastille de l'équipe sans qu'aucune infirmière l'ait lu. Sur
 * le téléphone, seul ce que l'équipe écrit attend donc l'usager et son proche; ce qu'ils écrivent l'un et l'autre
 * attend l'équipe.
 */
export function estALire(message: MessageLu, moi: string): boolean {
  return !message.lu && message.auteur !== moi && message.roleAuteur === EQUIPE;
}

/**
 * Ouvrir ses messages, c'est les lire (US-632, comme sur le poste depuis le 2026-12-09) : chaque message à lire est
 * marqué lu, et la pastille tombe sans « Marquer comme lu » à toucher. Rend les identifiants dont la lecture a été
 * consignée; un échec — réseau coupé — laisse le message à lire, et la pastille le compte encore.
 */
export async function lireCeQuiAttend(
  messages: readonly (MessageLu & Pick<Message, 'identifiant'>)[],
  moi: string,
  marquer: (identifiant: string) => Promise<void>,
): Promise<ReadonlySet<string>> {
  const aLire = messages.filter((message) => estALire(message, moi));
  const issues = await Promise.allSettled(aLire.map((message) => marquer(message.identifiant)));
  return new Set(aLire.filter((_, rang) => issues[rang]?.status === 'fulfilled').map((message) => message.identifiant));
}

/** Le nombre de messages à lire : celui de la pastille et des avis d'arrivée. */
export function compterLesMessagesALire(messages: readonly MessageLu[], moi: string): number {
  return messages.filter((message) => estALire(message, moi)).length;
}
