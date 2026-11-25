import AsyncStorage from '@react-native-async-storage/async-storage';
import NetInfo from '@react-native-community/netinfo';
import * as Crypto from 'expo-crypto';
import * as SecureStore from 'expo-secure-store';
import { Platform } from 'react-native';

import { chargerLaTournee, synchroniserLesSaisies } from '../services/api';
import { FOND_DE_CARTE, RACINE_PAR_DEFAUT } from '../services/serveur';
import { BrouillonsDeTerrain } from './brouillons-de-note';
import { adresseDuFondDeCarte } from './carte-de-tournee';
import { TROUSSEAU_INDISPONIBLE, chiffrementAesGcm, chiffrementWebCrypto, generateurDIdentifiant } from './chiffrement';
import { CoffreDeTournee } from './coffre';
import { PaquetDeTournee } from './contrats';
import { FileDeSaisies } from './file-de-saisies';
import { Trousseau } from './ports';
import { synchroniserAuRetourDuReseau } from './reseau';
import { Synchroniseur } from './synchroniseur';

/**
 * Assemblage de la tournée sur l'appareil (ADR-0050, ADR-0078) : AsyncStorage pour le texte chiffré, le trousseau
 * du système (`expo-secure-store` : Keychain, Keystore) pour la clé, AES-GCM pour le chiffrement — WebCrypto là où il
 * existe (web), sinon `@noble/ciphers` avec l'aléa du système (`expo-crypto`) sur le moteur Hermes —, et NetInfo pour
 * synchroniser au retour du réseau. Seul fichier du répertoire qui dépende de React Native : les essais Node l'écartent.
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

export interface TourneeDeLAppareil {
  readonly coffre: CoffreDeTournee;
  readonly file: FileDeSaisies;
  readonly synchroniseur: Synchroniseur;
  readonly charger: () => Promise<PaquetDeTournee>;
  /** Brouillons des notes en cours (critère 4.5, ADR-0057), gardés au même coffre. */
  readonly brouillons: BrouillonsDeTerrain;
  /** Appelle `synchroniser` à chaque retour du réseau (critère 6.9); rend de quoi arrêter l'écoute. */
  readonly ecouterLeReseau: (synchroniser: () => void) => () => void;
  /** Dit l'état du réseau, puis chacun de ses changements (carte de la tournée, ADR-0104); rend de quoi arrêter. */
  readonly suivreLeReseau: (surChangement: (enLigne: boolean) => void) => () => void;
  /** Adresse de l'archive du fond de carte; `null` si aucun fond n'est configuré. */
  readonly fondDeCarte: string | null;
}

export function creerLaTourneeDeLAppareil(): TourneeDeLAppareil {
  const horloge = () => new Date();
  const coffre = new CoffreDeTournee({
    trousseau: TROUSSEAU,
    chiffrement: chiffrementWebCrypto() ?? chiffrementAesGcm((octets) => Crypto.getRandomBytes(octets)),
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
    ecouterLeReseau: (synchroniser) => synchroniserAuRetourDuReseau(
      (surChangement) => NetInfo.addEventListener((etat) => surChangement(etat.isConnected === true)), synchroniser),
    suivreLeReseau: (surChangement) => NetInfo.addEventListener((etat) => surChangement(etat.isConnected === true)),
    fondDeCarte: adresseDuFondDeCarte(FOND_DE_CARTE, RACINE_PAR_DEFAUT),
  };
}
