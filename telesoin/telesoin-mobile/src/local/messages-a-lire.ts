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

type MessageLu = Pick<Message, 'auteur' | 'lu'>;

/** Un message est à lire s'il ne l'a pas été et qu'un autre que soi l'a écrit. */
export function estALire(message: MessageLu, moi: string): boolean {
  return !message.lu && message.auteur !== moi;
}

/** Le nombre de messages à lire : celui de la pastille et des avis d'arrivée. */
export function compterLesMessagesALire(messages: readonly MessageLu[], moi: string): number {
  return messages.filter((message) => estALire(message, moi)).length;
}
