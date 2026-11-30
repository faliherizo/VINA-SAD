/**
 * La messagerie de l'usager et du proche, fonctionnalité que l'exploitation peut retirer à un établissement (US-567,
 * ADR-0167; addenda no 1, réponse 35). Le personnel du milieu de vie la garde : c'est un partenaire, et les
 * communications avec les partenaires restent exigées.
 *
 * <p>Sans réseau ni React : la décision s'éprouve sous Node, l'écran ne fait qu'en tenir compte.
 */

/** Clé que le serveur ajoute à la liste des modules offerts tant que la fonctionnalité l'est. */
export const MESSAGERIE_AVEC_L_USAGER = 'communication.messagerieUsager';

const ROLES_DE_L_USAGER: readonly string[] = ['ROLE_TS_USAGER', 'ROLE_TS_PROCHE'];

/**
 * Faut-il montrer la messagerie à ce compte ? `null` tant que l'offre n'est pas connue; une offre illisible
 * (`null`, panne) ne retire rien : l'API refuse ce qu'elle doit refuser.
 */
export function messagerieAMontrer(
  offerts: ReadonlySet<string> | null | undefined,
  roles: readonly string[] | undefined,
): boolean | null {
  if (offerts === undefined) {
    return null;
  }
  if (offerts === null) {
    return true;
  }
  const coteUsager = (roles ?? []).some((role) => ROLES_DE_L_USAGER.includes(role));
  return offerts.has('communication') && (!coteUsager || offerts.has(MESSAGERIE_AVEC_L_USAGER));
}
