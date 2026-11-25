import * as Location from 'expo-location';

import { confirmerLOccurrence, consulterLOccurrence } from '../services/api';
import { ConfirmationsEnLigne, Localisateur, localisateurSur } from './preuves';

/**
 * Adaptateurs de l'appareil pour la confirmation en ligne avec preuve (ADR-0103) : `expo-location` pour la position,
 * demandée « pendant l'utilisation » seulement et relevée une fois, et l'API de la plateforme. Comme `appareil.ts`,
 * seul fichier de ce module à dépendre d'Expo : les essais Node l'écartent, et les règles vivent dans `preuves.ts`.
 */
export const LOCALISATEUR_DE_L_APPAREIL: Localisateur = localisateurSur({
  demanderLaPermission: async () => (await Location.requestForegroundPermissionsAsync()).status === 'granted',
  position: async () => {
    const { coords } = await Location.getCurrentPositionAsync({ accuracy: Location.Accuracy.High });
    return { latitude: coords.latitude, longitude: coords.longitude, precision: coords.accuracy };
  },
});

export const CONFIRMATIONS_EN_LIGNE: ConfirmationsEnLigne = {
  occurrence: (occurrence) => consulterLOccurrence(occurrence),
  confirmer: (occurrence, commande) => confirmerLOccurrence(occurrence, commande),
};
