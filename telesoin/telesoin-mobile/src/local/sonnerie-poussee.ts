/**
 * La sonnerie d'appel par notification poussée (US-634, ADR-0251) : ce que l'appareil inscrit, ce qu'il lit d'une
 * poussée, et ce qu'il en fait.
 *
 * <p>Sans Expo ni React : la décision s'éprouve sous Node. L'adaptateur de l'appareil
 * (`services/sonnerie-de-l-appareil.ts`) ne fait que brancher ces fonctions sur PushKit (iOS) et FCM (Android).
 *
 * <p><strong>Rien de clinique ne voyage.</strong> La poussée traverse Apple ou Google : elle ne porte que l'identifiant
 * opaque de l'appel, le geste, la présence de vidéo et l'échéance. La nature de l'appel, le nom de l'appelant et le
 * dossier se relisent au serveur, sous la session, une fois l'application ouverte.
 */

/** Les voies de sonnerie que le serveur connaît : PushKit (VoIP) sur iOS, FCM haute priorité sur Android. */
export type VoieDeSonnerie = 'APNS_VOIP' | 'FCM';

/** Ce qu'une poussée demande : faire sonner un appel ouvert, ou le faire taire (répondu ailleurs, refusé, clos). */
export type GesteDeSonnerie = 'SONNER' | 'TAIRE';

export interface SignalDAppel {
  readonly appel: string;
  readonly geste: GesteDeSonnerie;
  readonly avecVideo: boolean;
  readonly expireA: Date;
}

/** Le branchement de l'appareil : sa voie, son jeton, et l'écoute des poussées. */
export interface PasserelleDeSonnerie {
  /** La voie de l'appareil; `null` hors d'un appareil réel ou d'une plateforme sans voie (navigateur). */
  readonly voie: VoieDeSonnerie | null;
  /** Le jeton de la voie; `null` s'il n'est pas obtenu (permission refusée, service absent). */
  jeton(): Promise<string | null>;
  /** Écoute les poussées reçues; rend de quoi cesser d'écouter. */
  ecouter(surPoussee: (donnees: unknown) => void): () => void;
}

/** L'inscription telle que le serveur l'attend (`PUT /api/appels/appareils-de-sonnerie`). */
export interface InscriptionDeSonnerie {
  readonly usager: string;
  readonly jeton: string;
  readonly voie: VoieDeSonnerie;
}

const UUID = /^[0-9a-f]{8}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{4}-[0-9a-f]{12}$/i;

function texte(donnees: Record<string, unknown>, cle: string): string | null {
  const valeur = donnees[cle];
  return typeof valeur === 'string' ? valeur : null;
}

/**
 * Le signal d'une poussée, ou `null` si elle n'en est pas un.
 *
 * <p>Lu strictement : une poussée d'un autre sujet (avis de tournée) ou mal formée ne fait jamais sonner. Faire sonner
 * à tort réveille une personne âgée pour rien; c'est pire que ne pas sonner, que le relevé rattrape.
 */
export function lireLeSignal(donnees: unknown): SignalDAppel | null {
  if (donnees === null || typeof donnees !== 'object') {
    return null;
  }
  const champs = donnees as Record<string, unknown>;
  const appel = texte(champs, 'appel');
  const geste = texte(champs, 'geste');
  const video = texte(champs, 'video');
  const expireA = new Date(texte(champs, 'expireA') ?? '');
  if (texte(champs, 'type') !== 'appel' || appel === null || !UUID.test(appel)
      || (geste !== 'SONNER' && geste !== 'TAIRE') || (video !== 'oui' && video !== 'non')
      || Number.isNaN(expireA.getTime())) {
    return null;
  }
  return { appel, geste, avecVideo: video === 'oui', expireA };
}

/** Ce que fait l'application d'un signal reçu. */
export type SuiteDuSignal = 'relever' | 'taire' | 'ignorer';

/**
 * Faire sonner, c'est relire les appels ouverts au serveur : la poussée ne suffit pas à elle seule, elle ne dit ni la
 * nature ni qui appelle, et l'appel a pu se clore depuis. Un signal échu, ou d'un appel déjà refusé ou rejoint sur ce
 * téléphone, est ignoré.
 */
export function suiteDuSignal(signal: SignalDAppel, maintenant: Date, ecartes: ReadonlySet<string>): SuiteDuSignal {
  if (signal.geste === 'TAIRE') {
    return 'taire';
  }
  if (ecartes.has(signal.appel) || signal.expireA.getTime() <= maintenant.getTime()) {
    return 'ignorer';
  }
  return 'relever';
}

/**
 * Inscrit l'appareil pour la personne suivie, si la voie et le jeton sont là. Rend l'inscription faite, pour pouvoir
 * la retirer à la déconnexion, ou `null`.
 *
 * <p>Jamais bloquant : sans jeton (Firebase ou PushKit absent, permission refusée, serveur injoignable), le téléphone
 * sonne encore application ouverte, par la voie individuelle et le relevé.
 */
export async function inscrireLAppareil(
  passerelle: PasserelleDeSonnerie,
  usager: string,
  inscrire: (inscription: InscriptionDeSonnerie) => Promise<void>,
): Promise<InscriptionDeSonnerie | null> {
  if (passerelle.voie === null) {
    return null;
  }
  try {
    const jeton = await passerelle.jeton();
    if (!jeton) {
      return null;
    }
    const inscription: InscriptionDeSonnerie = { usager, jeton, voie: passerelle.voie };
    await inscrire(inscription);
    return inscription;
  } catch {
    return null;
  }
}

/**
 * Retire l'inscription à la déconnexion : le téléphone rendu, prêté ou partagé ne sonne plus pour la personne
 * précédente. Un échec (hors réseau) n'empêche pas la déconnexion; le serveur retire de lui-même un jeton périmé.
 */
export async function retirerLAppareil(
  inscription: InscriptionDeSonnerie | null,
  retirer: (jeton: string) => Promise<void>,
): Promise<void> {
  if (inscription === null) {
    return;
  }
  await retirer(inscription.jeton).catch(() => undefined);
}
