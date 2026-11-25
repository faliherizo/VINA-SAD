import NetInfo from '@react-native-community/netinfo';

import { chargerLaTournee, synchroniserLesSaisies } from '../services/api';
import { FOND_DE_CARTE, RACINE_PAR_DEFAUT } from '../services/serveur';
import { BrouillonsDeTerrain } from './brouillons-de-note';
import { adresseDuFondDeCarte } from './carte-de-tournee';
import { generateurDIdentifiant } from './chiffrement';
import { CoffreDeTournee } from './coffre';
import { creerLeCoffre } from './coffre-de-l-appareil';
import { PaquetDeTournee } from './contrats';
import { FileDeSaisies } from './file-de-saisies';
import { synchroniserAuRetourDuReseau } from './reseau';
import { Synchroniseur } from './synchroniseur';

/**
 * Assemblage de la tournée sur l'appareil (ADR-0050, ADR-0078) : son coffre chiffré, et NetInfo pour synchroniser au
 * retour du réseau. Dépend de React Native : les essais Node l'écartent.
 */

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
  const coffre = creerLeCoffre('tournee');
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
