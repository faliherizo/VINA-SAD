/**
 * L'appel de l'équipe sur le téléphone de l'usager (US-633) : ce qui sonne, ce qu'on peut y répondre, et l'accusé de
 * lecture de ses propres messages.
 *
 * <p>Sans réseau ni React : la décision s'éprouve sous Node, l'écran ne fait qu'en tenir compte.
 */

export interface AppelQuiSonne {
  readonly identifiant: string;
  readonly libelleNature: string;
  readonly avecVideo: boolean;
  readonly participants: readonly string[];
}

/**
 * L'appel à faire sonner : le plus récent de ceux que l'on n'a ni rejoints ni refusés.
 *
 * <p>Un appel refusé ne revient pas au relevé suivant : le serveur le clôt, mais le relevé qui a précédé la réponse
 * du serveur le rendait encore ouvert, et la sonnerie reprenait une seconde après le refus.
 */
export function appelQuiSonne<T extends AppelQuiSonne>(
  ouverts: readonly T[],
  moi: string,
  ecartes: ReadonlySet<string>,
): T | null {
  return ouverts.filter((appel) => !appel.participants.includes(moi) && !ecartes.has(appel.identifiant)).at(-1) ?? null;
}

/**
 * Répondre se fait dans l'application quand elle tourne dans un navigateur (le serveur média s'y joint par WebRTC), et
 * sur l'application installée quand le module média natif y est embarqué (US-634) — dans une construction de
 * développement ou de production, non dans Expo Go, où la sonnerie renvoie au poste plutôt que d'ouvrir une salle muette.
 */
export function peutRepondreIci(plateforme: string, mediaNatifPresent = false): boolean {
  return plateforme === 'web' || mediaNatifPresent;
}

const COTE_DE_L_USAGER: readonly string[] = ['USAGER', 'PROCHE_AIDANT'];

/**
 * L'accusé de lecture sous un message de son côté du fil (le sien, ou celui de son proche) : « lu » dit que l'équipe
 * l'a lu (US-633). Rien sous un message de l'équipe : l'accusé n'y dirait que ce que l'on a soi-même fait.
 */
export function accuseDeLecture(message: { readonly roleAuteur: string; readonly lu: boolean }): string | null {
  if (!COTE_DE_L_USAGER.includes(message.roleAuteur)) {
    return null;
  }
  return message.lu ? 'Lu par votre équipe' : 'Envoyé — pas encore lu';
}

/** Une valeur du référentiel « nature-d-appel », telle que le serveur la rend. */
export interface NatureDAppel {
  readonly id: string;
  readonly active: boolean;
  readonly attributs?: Readonly<Record<string, string>>;
}

/**
 * La nature sous laquelle l'usager appelle son équipe : la première active que l'établissement ouvre à l'usager.
 *
 * <p>Lue sur l'attribut, jamais sur le code (ADR-0004) : une nature sans l'attribut reste réservée à l'équipe, et le
 * serveur la refuserait. Aucune : l'établissement n'ouvre pas d'appel à l'initiative de l'usager, le bouton se tait.
 */
export function natureOuverteALUsager(natures: readonly NatureDAppel[]): string | null {
  return natures.find((nature) => nature.active && nature.attributs?.['reserveeALEquipe'] === 'false')?.id ?? null;
}
