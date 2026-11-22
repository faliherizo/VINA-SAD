import AsyncStorage from '@react-native-async-storage/async-storage';

import { chargerLaTournee, synchroniserLesSaisies } from '../services/api';
import { BrouillonsDeTerrain } from './brouillons-de-note';
import { chiffrementWebCrypto, generateurDIdentifiant, TROUSSEAU_INDISPONIBLE } from './chiffrement';
import { CoffreDeTournee } from './coffre';
import { PaquetDeTournee } from './contrats';
import { FileDeSaisies } from './file-de-saisies';
import { Trousseau } from './ports';
import { Synchroniseur } from './synchroniseur';

/**
 * Assemblage de la tournée sur l'appareil (ADR-0050) : AsyncStorage pour le texte chiffré, le trousseau
 * du système pour la clé, l'API pour le paquet et la synchronisation. Seul fichier du répertoire qui
 * dépende de React Native : les essais Node l'écartent.
 *
 * <p><strong>Trousseau.</strong> `expo-secure-store` n'est pas encore une dépendance du projet; tant qu'il
 * ne l'est pas, le trousseau est « indisponible » et le coffre ne laisse rien sur l'appareil. Une fois
 * `npx expo install expo-secure-store` fait, l'adaptateur tient en une déclaration :
 *
 * <pre>
 * import * as SecureStore from 'expo-secure-store';
 * const TROUSSEAU: Trousseau = { estSecurise: true, lire: SecureStore.getItemAsync,
 *   ecrire: SecureStore.setItemAsync, effacer: SecureStore.deleteItemAsync };
 * </pre>
 *
 * <p><strong>Chiffrement.</strong> Hermes n'offre pas WebCrypto : sur l'appareil, le chiffrement est donc
 * indisponible lui aussi tant qu'un module natif (`expo-crypto` ne suffit pas — il hache, il ne chiffre
 * pas; `react-native-quick-crypto` expose `subtle`) n'est pas installé. Le coffre exige les deux.
 */

const TROUSSEAU: Trousseau = TROUSSEAU_INDISPONIBLE;

export interface TourneeDeLAppareil {
  readonly coffre: CoffreDeTournee;
  readonly file: FileDeSaisies;
  readonly synchroniseur: Synchroniseur;
  readonly charger: () => Promise<PaquetDeTournee>;
  /** Brouillons des notes en cours (critère 4.5, ADR-0057), gardés au même coffre. */
  readonly brouillons: BrouillonsDeTerrain;
}

export function creerLaTourneeDeLAppareil(): TourneeDeLAppareil {
  const horloge = () => new Date();
  const coffre = new CoffreDeTournee({
    trousseau: TROUSSEAU,
    chiffrement: chiffrementWebCrypto(),
    stockage: AsyncStorage,
    horloge,
  });
  const file = new FileDeSaisies(coffre, generateurDIdentifiant(), horloge);
  return {
    coffre,
    file,
    synchroniseur: new Synchroniseur(file, (saisies) => synchroniserLesSaisies(saisies)),
    charger: () => chargerLaTournee(),
    brouillons: new BrouillonsDeTerrain(coffre, horloge),
  };
}
