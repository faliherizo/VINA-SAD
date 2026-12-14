import * as Location from 'expo-location';

import { annulerLaSignatureSurPlace, confirmerLOccurrence, consulterLOccurrence, inviterAuPortail, lireLePortailDeLUsager,
  ouvrirLaSignatureSurPlace, reemettreLInvitation } from '../services/api';
import { ConfirmationsEnLigne, Localisateur, localisateurSur } from './preuves';
import { PortailEnLigne } from './remise-en-personne';
import { SignaturesSurPlaceEnLigne } from './signature-sur-place';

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

/** La session sur place chez le fournisseur, ouverte et annulée par le serveur de la plateforme (ADR-0209, ADR-0262). */
export const SIGNATURES_SUR_PLACE_EN_LIGNE: SignaturesSurPlaceEnLigne = {
  ouvrir: (occurrence, commande) => ouvrirLaSignatureSurPlace(occurrence, commande),
  annuler: (occurrence, enveloppe, commande) => annulerLaSignatureSurPlace(occurrence, enveloppe, commande),
};

/** Le portail de l'usager, pour la remise de l'invitation en personne (US-644, ADR-0265). */
export const PORTAIL_EN_LIGNE: PortailEnLigne = {
  lire: (usager) => lireLePortailDeLUsager(usager),
  inviter: (usager, demande) => inviterAuPortail(usager, demande),
  reemettre: (usager, demande) => reemettreLInvitation(usager, demande),
};
