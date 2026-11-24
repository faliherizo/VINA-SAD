import Constants from 'expo-constants';
import * as Device from 'expo-device';
import * as Notifications from 'expo-notifications';
import { Platform } from 'react-native';

import { libelles } from './libelles';
import { PasserelleDeNotifications, PlateformeDAppareil } from './notifications-poussees';

/**
 * Passerelle `expo-notifications` de l'appareil (ADR-0095) : le service Expo Push relaie vers APNs (iOS) et FCM
 * (Android). Seul fichier des notifications qui dépende d'Expo : les essais Node l'écartent, comme `appareil.ts`.
 */

/** Canal Android des avis de tournée : importance haute, pour que l'avis se montre en bannière. */
const CANAL_ANDROID = 'tournee';

function plateforme(): PlateformeDAppareil | null {
  if (!Device.isDevice) {
    return null;
  }
  return Platform.OS === 'ios' ? 'IOS' : Platform.OS === 'android' ? 'ANDROID' : null;
}

/**
 * Le projet EAS de l'application, qui situe le jeton chez Expo. Absent ou laissé à sa valeur d'attente, Expo
 * le déduit de la configuration en développement.
 */
function projet(): string | undefined {
  const identifiant = (Constants.expoConfig?.extra as { eas?: { projectId?: string } } | undefined)?.eas?.projectId
    ?? Constants.easConfig?.projectId;
  return identifiant && !identifiant.startsWith('à-renseigner') ? identifiant : undefined;
}

export function passerelleDeLAppareil(): PasserelleDeNotifications {
  return {
    plateforme: plateforme(),
    afficherAuPremierPlan: () => Notifications.setNotificationHandler({
      handleNotification: async () => ({
        shouldShowBanner: true, shouldShowList: true, shouldPlaySound: true, shouldSetBadge: false,
      }),
    }),
    obtenirLaPermission: async () => {
      if (Platform.OS === 'android') {
        await Notifications.setNotificationChannelAsync(CANAL_ANDROID, {
          name: libelles.canalDesNotifications, importance: Notifications.AndroidImportance.HIGH,
        });
      }
      const actuelle = await Notifications.getPermissionsAsync();
      if (actuelle.granted) {
        return true;
      }
      return actuelle.canAskAgain && (await Notifications.requestPermissionsAsync()).granted;
    },
    jeton: async () => (await Notifications.getExpoPushTokenAsync({ projectId: projet() })).data,
    ecouterLesTouchers: (surToucher) => {
      const abonnement = Notifications.addNotificationResponseReceivedListener(
        (reponse) => surToucher(reponse.notification.request.content.data));
      return () => abonnement.remove();
    },
    dernierToucher: async () => (await Notifications.getLastNotificationResponseAsync())
      ?.notification.request.content.data ?? null,
  };
}
