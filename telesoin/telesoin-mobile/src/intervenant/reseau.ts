/**
 * Synchronisation au retour du réseau (critère 6.9, ADR-0050) : quand l'appareil repasse de « hors ligne » à
 * « en ligne », la file des saisies part d'elle-même, sans attendre la prochaine minuterie ni un geste de
 * l'intervenant. Sans React Native : l'écoute de l'état du réseau est injectée (NetInfo sur l'appareil).
 */

/** Une écoute de la connectivité : rend de quoi l'arrêter. */
export type EcouteDuReseau = (surChangement: (enLigne: boolean) => void) => () => void;

/**
 * Déclenche `synchroniser` à chaque retour en ligne; le premier état lu n'en est pas un — l'écran synchronise déjà à
 * son ouverture. Rend de quoi arrêter l'écoute.
 */
export function synchroniserAuRetourDuReseau(ecouter: EcouteDuReseau, synchroniser: () => void): () => void {
  let precedent: boolean | null = null;
  return ecouter((enLigne) => {
    if (enLigne && precedent === false) {
      synchroniser();
    }
    precedent = enLigne;
  });
}
