/**
 * Notifications poussées à l'intervenant (critère 6.5 du Devis, ADR-0095, US-446) : l'appareil s'inscrit auprès du
 * serveur par son jeton Expo, et un avis touché ouvre l'écran qu'il désigne. Sans React Native ni Expo : la passerelle
 * du système (`expo-notifications`) est injectée, ce qui rend ce module vérifiable par les essais Node.
 *
 * <p>Le contenu reçu est minimisé par le serveur (« Votre tournée a changé ») : rien ici ne l'interprète au-delà du
 * lien, qui ne désigne qu'un écran, jamais un usager.
 */

/** Plateforme déclarée au serveur avec le jeton. */
export type PlateformeDAppareil = 'IOS' | 'ANDROID';

/** Écran de l'application qu'un avis touché peut ouvrir. */
export type EcranDeNotification = 'tournee';

/** Ce que rend l'activation, pour l'écran et le journal de l'appareil. */
export type EtatDesNotifications = 'non-prises-en-charge' | 'refusees' | 'enregistrees' | 'non-enregistrees';

/** La passerelle de notifications du système (Expo), injectée. */
export interface PasserelleDeNotifications {
  /** `null` hors d'un appareil iOS ou Android (web, simulateur sans service) : rien à inscrire. */
  readonly plateforme: PlateformeDAppareil | null;
  /** Montre l'avis même quand l'application est au premier plan. */
  afficherAuPremierPlan(): void;
  /** Lit la permission, et la demande si elle n'a pas encore été donnée ni refusée. */
  obtenirLaPermission(): Promise<boolean>;
  /** Le jeton Expo de l'appareil (« ExponentPushToken[…] »). */
  jeton(): Promise<string>;
  /** Appelle `surToucher` à chaque avis touché; rend de quoi arrêter l'écoute. */
  ecouterLesTouchers(surToucher: (donnees: unknown) => void): () => void;
  /** Les données de l'avis touché qui a lancé l'application, s'il y en a un. */
  dernierToucher(): Promise<unknown>;
}

/** Inscription du jeton auprès du serveur (`PUT /api/notifications/appareils`). */
export type EnregistrementDAppareil = (jeton: string, plateforme: PlateformeDAppareil) => Promise<void>;

/** Liens connus de l'application mobile; les autres (« /routes », écran du répartiteur) ne s'y ouvrent pas. */
const ECRANS: Readonly<Record<string, EcranDeNotification>> = { '/agenda': 'tournee' };

/** L'écran que désignent les données d'un avis, ou `null` si le lien est absent ou inconnu de l'application. */
export function ecranDuLien(donnees: unknown): EcranDeNotification | null {
  if (typeof donnees !== 'object' || donnees === null) {
    return null;
  }
  const lien = (donnees as { lien?: unknown }).lien;
  return typeof lien === 'string' && Object.hasOwn(ECRANS, lien) ? ECRANS[lien]! : null;
}

/** Une activation en cours : son issue, et de quoi arrêter l'écoute des touchers. */
export interface ActivationDesNotifications {
  readonly etat: Promise<EtatDesNotifications>;
  readonly arreter: () => void;
}

/**
 * Active les notifications poussées après la connexion de l'intervenant : l'avis touché ouvre son écran, la
 * permission est demandée, et le jeton est inscrit au serveur. Un refus ou un réseau absent n'interrompt rien :
 * l'avis reste lu à l'agenda (ADR-0069), et l'inscription sera retentée à la prochaine connexion.
 */
export function activerLesNotificationsPoussees(passerelle: PasserelleDeNotifications,
                                                enregistrer: EnregistrementDAppareil,
                                                ouvrir: (ecran: EcranDeNotification) => void): ActivationDesNotifications {
  const plateforme = passerelle.plateforme;
  if (plateforme === null) {
    return { etat: Promise.resolve('non-prises-en-charge'), arreter: () => undefined };
  }
  passerelle.afficherAuPremierPlan();
  const versLEcran = (donnees: unknown) => {
    const ecran = ecranDuLien(donnees);
    if (ecran !== null) {
      ouvrir(ecran);
    }
  };
  const arreter = passerelle.ecouterLesTouchers(versLEcran);
  void passerelle.dernierToucher().then(versLEcran, () => undefined);
  return { etat: inscrire(passerelle, plateforme, enregistrer), arreter };
}

async function inscrire(passerelle: PasserelleDeNotifications, plateforme: PlateformeDAppareil,
                        enregistrer: EnregistrementDAppareil): Promise<EtatDesNotifications> {
  try {
    if (!(await passerelle.obtenirLaPermission())) {
      return 'refusees';
    }
    await enregistrer(await passerelle.jeton(), plateforme);
    return 'enregistrees';
  } catch {
    return 'non-enregistrees';
  }
}
