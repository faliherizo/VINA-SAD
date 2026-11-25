import AsyncStorage from '@react-native-async-storage/async-storage';

import { creerLeCoffre } from '../intervenant/coffre-de-l-appareil';
import { FileDesMesures } from '../local/file-des-mesures';

/** File des mesures de l'usager sur l'appareil : son coffre chiffré, et l'ancien stockage en clair à vider. */
export const COFFRE_DES_MESURES = creerLeCoffre('mesures');

export const FILE_DES_MESURES = new FileDesMesures(COFFRE_DES_MESURES, AsyncStorage, () => new Date());
