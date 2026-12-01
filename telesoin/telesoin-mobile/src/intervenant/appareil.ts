import NetInfo from '@react-native-community/netinfo';
import * as Crypto from 'expo-crypto';

import { chargerLaTournee, synchroniserLesSaisies } from '../services/api';
import { FOND_DE_CARTE, RACINE_PAR_DEFAUT } from '../services/serveur';
import { BrouillonsDeTerrain } from './brouillons-de-note';
import { adresseDuFondDeCarte } from './carte-de-tournee';
import { condenseurWebCrypto, generateurDIdentifiant } from './chiffrement';
import { CoffreDeTournee } from './coffre';
import { creerLeCoffre } from './coffre-de-l-appareil';
import { PaquetDeTournee } from './contrats';
import { FileDeSaisies } from './file-de-saisies';
import { synchroniserAuRetourDuReseau } from './reseau';
import { SignataireHorsLigne } from './signature-hors-ligne';
import { Synchroniseur } from './synchroniseur';

/**
 * Assemblage de la tournée sur l'appareil (ADR-0050, ADR-0078) : son coffre chiffré, et NetInfo pour synchroniser au
 * retour du réseau. Dépend de React Native : les essais Node l'écartent.
 */

export interface TourneeDeLAppareil {
  readonly coffre: CoffreDeTournee;
  readonly file: FileDeSaisies;
  readonly synchroniseur: Synchroniseur;
  /** Signe une note sur l'appareil, hors ligne (addenda 1 Q24, ADR-0171). */
  readonly signataire: SignataireHorsLigne;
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

/** Hermes n'a pas WebCrypto : l'empreinte vient du module natif `expo-crypto`, en hexadécimal. */
const condenseurExpo = async (texte: string) =>
  (await Crypto.digestStringAsync(Crypto.CryptoDigestAlgorithm.SHA256, texte, {
    encoding: Crypto.CryptoEncoding.HEX,
  })).toLowerCase();

export function creerLaTourneeDeLAppareil(): TourneeDeLAppareil {
  const horloge = () => new Date();
  const coffre = creerLeCoffre('tournee');
  const file = new FileDeSaisies(coffre, generateurDIdentifiant(), horloge);
  return {
    coffre,
    file,
    synchroniseur: new Synchroniseur(file, (saisies) => synchroniserLesSaisies(saisies)),
    signataire: new SignataireHorsLigne(condenseurWebCrypto() ?? condenseurExpo, horloge),
    charger: () => chargerLaTournee(),
    brouillons: new BrouillonsDeTerrain(coffre, horloge),
    ecouterLeReseau: (synchroniser) => synchroniserAuRetourDuReseau(
      (surChangement) => NetInfo.addEventListener((etat) => surChangement(etat.isConnected === true)), synchroniser),
    suivreLeReseau: (surChangement) => NetInfo.addEventListener((etat) => surChangement(etat.isConnected === true)),
    fondDeCarte: adresseDuFondDeCarte(FOND_DE_CARTE, RACINE_PAR_DEFAUT),
  };
}
