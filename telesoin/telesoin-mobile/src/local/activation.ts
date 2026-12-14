/**
 * Activation du compte du portail depuis le lien reçu (US-643, ADR-0244) — logique sans React ni réseau.
 *
 * <p>Le lien ouvre l'application par son schéma ({@code vinatelesoin://activation#jeton=…}) ou par l'adresse web
 * ({@code https://…/activation#jeton=…}). Le jeton voyage dans le fragment : aucun serveur ni journal d'accès ne le
 * reçoit en chemin. Il n'est jamais écrit sur l'appareil.
 */

/** Le plancher de la plateforme; l'établissement peut exiger davantage, et le serveur le dit à l'envoi. */
export const LONGUEUR_MINIMALE = 12;

export const REFUS_D_ACTIVATION =
  'Activation impossible. Vérifiez que vous avez ouvert le lien le plus récent, puis le code de remise et la date '
  + 'de naissance. Après cinq essais, ou si le lien a expiré, demandez une nouvelle invitation à votre équipe de soins.';
export const TROP_D_ESSAIS = "Trop d'essais depuis cet appareil. Attendez quelques minutes, puis réessayez.";
export const SERVICE_INJOIGNABLE = 'Le service est momentanément injoignable. Réessayez dans quelques minutes.';

/** Ce que l'écran envoie, une fois la saisie complète. */
export interface DemandeDActivation {
  readonly jeton: string;
  readonly code: string;
  readonly dateDeNaissance: string;
  readonly motDePasse: string;
}

/** Le jeton d'un lien d'activation, ou rien si l'adresse n'en est pas un, ou que le jeton n'a pas la forme émise. */
export function jetonDuLien(adresse: string | null | undefined): string | null {
  if (!adresse) return null;
  const [chemin, fragment = ''] = adresse.split('#', 2) as [string, string?];
  if (!/(^vinatelesoin:\/\/activation\/?$)|(^https?:\/\/[^/]+\/activation\/?$)/.test(chemin.split('?')[0] ?? '')) {
    return null;
  }
  const jeton = new URLSearchParams(fragment).get('jeton');
  return jeton !== null && /^[A-Za-z0-9_-]{16,64}$/.test(jeton) ? jeton : null;
}

/** Une date saisie « AAAA-MM-JJ » qui existe au calendrier. */
export function estUneDate(saisie: string): boolean {
  if (!/^\d{4}-\d{2}-\d{2}$/.test(saisie)) return false;
  const date = new Date(`${saisie}T00:00:00Z`);
  return !Number.isNaN(date.getTime()) && date.toISOString().startsWith(saisie);
}

/** Les critères dits à l'écran, chacun en toutes lettres : jamais par la seule couleur. */
export function criteresDuMotDePasse(motDePasse: string, confirmation: string): readonly { texte: string; fait: boolean }[] {
  return [
    { texte: `Au moins ${LONGUEUR_MINIMALE} caractères (${motDePasse.length} saisis)`, fait: motDePasse.length >= LONGUEUR_MINIMALE },
    { texte: 'La confirmation est identique au mot de passe', fait: motDePasse.length > 0 && motDePasse === confirmation },
  ];
}

/** La demande à envoyer, ou rien tant que la saisie est incomplète. */
export function demandeDActivation(
  jeton: string, saisie: { code: string; dateDeNaissance: string; motDePasse: string; confirmation: string },
): DemandeDActivation | null {
  const complete = saisie.code.trim().length > 0 && estUneDate(saisie.dateDeNaissance.trim())
    && criteresDuMotDePasse(saisie.motDePasse, saisie.confirmation).every((critere) => critere.fait);
  return complete
    ? { jeton, code: saisie.code.trim(), dateDeNaissance: saisie.dateDeNaissance.trim(), motDePasse: saisie.motDePasse }
    : null;
}

/**
 * Le message d'un échec. Un seul pour tout refus : dire lequel du code ou de la date ne concorde pas aiderait qui
 * essaie au hasard. La politique des mots de passe se dit telle que le serveur l'énonce.
 */
export function messageDEchec(statut: number, detail: string | null | undefined): string {
  if (statut === 429) return TROP_D_ESSAIS;
  if (statut === 0 || statut >= 500) return SERVICE_INJOIGNABLE;
  if (statut === 422 && detail?.trim()) return detail.trim();
  return REFUS_D_ACTIVATION;
}

/** Un établissement qui offre l'identité numérique gouvernementale (US-649, ADR-0264). */
export interface OffreDIdentiteNumerique {
  readonly etablissement: string;
  readonly libelle: string;
}

/** Les offres lues du serveur; toute entrée mal formée est écartée, et une réponse illisible vaut « aucune ». */
export function offresDIdentiteNumerique(reponse: unknown): readonly OffreDIdentiteNumerique[] {
  if (!Array.isArray(reponse)) return [];
  return reponse.filter((offre): offre is OffreDIdentiteNumerique =>
    typeof offre === 'object' && offre !== null
    && typeof (offre as OffreDIdentiteNumerique).etablissement === 'string'
    && typeof (offre as OffreDIdentiteNumerique).libelle === 'string');
}

/**
 * L'adresse web de l'activation, pour la voie de l'identité numérique.
 *
 * <p>Le retour du fournisseur d'identité est une adresse web exacte, déclarée chez lui : l'aller-retour ne peut donc
 * pas revenir dans l'application. Le même lien s'ouvre dans le navigateur de l'appareil, sur le serveur de l'API
 * seulement, et le jeton y reste dans le fragment. Une racine qui n'est pas une adresse web ne reçoit rien.
 */
export function adresseDActivationWeb(racine: string, jeton: string): string | null {
  const base = racine.trim().replace(/\/+$/, '');
  if (!/^https?:\/\/[^/\s?#]+$/.test(base) || !/^[A-Za-z0-9_-]{16,64}$/.test(jeton)) return null;
  return `${base}/activation#jeton=${jeton}`;
}
