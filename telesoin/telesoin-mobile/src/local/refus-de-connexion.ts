/**
 * Ce que l'écran de connexion dit d'un refus d'ouvrir la session.
 *
 * <p>Un refus d'identité garde un seul message, et c'est délibéré : distinguer « compte inconnu » de « mot de passe
 * faux » dirait à qui essaie quels identifiants existent. Mais tous les refus ne disent pas « vous vous êtes
 * trompé » : après trop d'essais (429), le serveur demande d'attendre, et le redire « mot de passe faux » pousserait
 * la personne à réessayer — ce qui prolonge l'attente — ou à croire son mot de passe changé. Un serveur indisponible
 * (5xx) n'a rien jugé du tout. Ni l'un ni l'autre ne renseigne sur l'existence d'un compte.
 */
export const REFUS_D_IDENTITE = "L'identifiant ou le mot de passe ne convient pas.";
export const TROP_DE_TENTATIVES = 'Trop de tentatives. Patientez quelques minutes avant de réessayer.';
export const SERVEUR_INDISPONIBLE = 'Le serveur ne répond pas pour l’instant. Réessayez dans quelques minutes.';

/** Le message à montrer, selon le statut de la réponse et l'explication que le serveur en donne, s'il en donne une. */
export function messageDuRefusDeConnexion(statut: number, detail: string | null | undefined): string {
  if (statut === 429) return detail?.trim() || TROP_DE_TENTATIVES;
  if (statut >= 500) return SERVEUR_INDISPONIBLE;
  return REFUS_D_IDENTITE;
}
