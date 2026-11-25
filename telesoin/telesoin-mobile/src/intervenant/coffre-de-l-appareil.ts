import AsyncStorage from '@react-native-async-storage/async-storage';
import * as Crypto from 'expo-crypto';
import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';

import { TROUSSEAU_INDISPONIBLE, chiffrementAesGcm, chiffrementWebCrypto } from './chiffrement';
import { CoffreDeTournee, EspaceDuCoffre } from './coffre';
import { Trousseau } from './ports';

/**
 * Coffre chiffré sur l'appareil (ADR-0050, ADR-0078) : AsyncStorage pour le texte chiffré, le trousseau du système
 * (`expo-secure-store` : Keychain, Keystore) pour la clé, AES-GCM pour le chiffrement — WebCrypto là où il existe
 * (web), sinon `@noble/ciphers` avec l'aléa du système (`expo-crypto`) sur le moteur Hermes. Un coffre par espace :
 * la tournée de l'intervenant, les mesures de l'usager. Les essais Node écartent ce fichier.
 */

const TROUSSEAU_DU_SYSTEME: Trousseau = {
  estSecurise: true,
  lire: (cle) => SecureStore.getItemAsync(cle),
  ecrire: (cle, valeur) => SecureStore.setItemAsync(cle, valeur, {
    keychainAccessible: SecureStore.WHEN_UNLOCKED_THIS_DEVICE_ONLY,
  }),
  effacer: (cle) => SecureStore.deleteItemAsync(cle),
};

// Le web n'a pas de trousseau : y prétendre ferait échouer chaque lecture du coffre, et l'écran ne s'ouvrirait jamais.
const TROUSSEAU = Platform.OS === 'web' ? TROUSSEAU_INDISPONIBLE : TROUSSEAU_DU_SYSTEME;

export function creerLeCoffre(espace: EspaceDuCoffre): CoffreDeTournee {
  return new CoffreDeTournee({
    trousseau: TROUSSEAU,
    chiffrement: chiffrementWebCrypto() ?? chiffrementAesGcm((octets) => Crypto.getRandomBytes(octets)),
    stockage: AsyncStorage,
    horloge: () => new Date(),
  }, espace);
}
