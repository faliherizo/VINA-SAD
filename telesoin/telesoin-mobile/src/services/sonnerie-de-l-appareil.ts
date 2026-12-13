import { requireOptionalNativeModule } from 'expo';
import * as Device from 'expo-device';
import * as Notifications from 'expo-notifications';
import { NativeModules, Platform } from 'react-native';

import type { PasserelleDeSonnerie, VoieDeSonnerie } from '../local/sonnerie-poussee';

/**
 * La sonnerie d'appel de l'appareil (US-634, ADR-0251) : PushKit et CallKit sur iOS (module local `sonnerie-voip`),
 * FCM haute priorité sur Android (`expo-notifications`, jeton natif de l'appareil). Seul fichier de la sonnerie qui
 * dépende d'Expo et du natif : la décision vit dans `local/sonnerie-poussee.ts`, éprouvée sous Node.
 */

/** Canal Android des appels : importance maximale, sonnerie, pour que l'avis s'affiche par-dessus l'écran verrouillé. */
export const CANAL_DES_APPELS = 'appels';

interface Abonnement {
  remove(): void;
}

interface ModuleSonnerieVoip {
  jeton(): string | null;
  clore(appel: string): void;
  addListener(evenement: string, ecouteur: (corps: Record<string, unknown>) => void): Abonnement;
}

const voip = Platform.OS === 'ios' ? requireOptionalNativeModule<ModuleSonnerieVoip>('SonnerieVoip') : null;

/**
 * Le module média natif est-il embarqué ? Absent d'Expo Go et du navigateur : la sonnerie y renvoie au poste plutôt
 * que d'ouvrir une salle muette.
 */
export function mediaNatifPresent(): boolean {
  return Platform.OS !== 'web' && NativeModules.LKRNWebRTCModule != null;
}

function voie(): VoieDeSonnerie | null {
  if (!Device.isDevice) {
    return null;
  }
  if (Platform.OS === 'ios') {
    return voip ? 'APNS_VOIP' : null;
  }
  return Platform.OS === 'android' ? 'FCM' : null;
}

/** Le jeton PushKit arrive après le lancement : on l'attend quelques secondes, sans bloquer la connexion. */
function jetonVoip(module: ModuleSonnerieVoip): Promise<string | null> {
  const present = module.jeton();
  if (present) {
    return Promise.resolve(present);
  }
  return new Promise((resoudre) => {
    const abonnement = module.addListener('jeton', (corps) => {
      abonnement.remove();
      resoudre(typeof corps['jeton'] === 'string' ? corps['jeton'] : null);
    });
    setTimeout(() => {
      abonnement.remove();
      resoudre(module.jeton());
    }, 10_000);
  });
}

async function jetonFcm(): Promise<string | null> {
  await Notifications.setNotificationChannelAsync(CANAL_DES_APPELS, {
    name: 'Appels de votre équipe',
    importance: Notifications.AndroidImportance.MAX,
    lockscreenVisibility: Notifications.AndroidNotificationVisibility.PUBLIC,
    sound: 'default',
    vibrationPattern: [0, 800, 400, 800],
  });
  const permission = await Notifications.getPermissionsAsync();
  if (!permission.granted && !(permission.canAskAgain && (await Notifications.requestPermissionsAsync()).granted)) {
    return null;
  }
  // Sans projet Firebase (google-services.json) dans la construction, le jeton est refusé : la sonnerie reste
  // celle de l'application ouverte.
  const jeton = await Notifications.getDevicePushTokenAsync();
  return typeof jeton.data === 'string' ? jeton.data : null;
}

export function passerelleDeSonnerie(): PasserelleDeSonnerie {
  return {
    voie: voie(),
    jeton: async () => (voip ? jetonVoip(voip) : jetonFcm()),
    ecouter: (surPoussee) => {
      if (voip) {
        const abonnement = voip.addListener('poussee', surPoussee);
        return () => abonnement.remove();
      }
      const recue = Notifications.addNotificationReceivedListener(
        (notification) => surPoussee(notification.request.content.data));
      const touchee = Notifications.addNotificationResponseReceivedListener(
        (reponse) => surPoussee(reponse.notification.request.content.data));
      return () => {
        recue.remove();
        touchee.remove();
      };
    },
  };
}

/**
 * Les gestes faits sur l'écran système d'iOS (CallKit) : répondre, raccrocher. Rien sur Android, où l'avis ouvre
 * l'application et la bannière d'appel y prend le relais.
 */
export function ecouterLesGestesDuSysteme(
  surReponse: (appel: string) => void,
  surFin: (appel: string) => void,
): () => void {
  if (!voip) {
    return () => undefined;
  }
  const reponse = voip.addListener('reponse', (corps) => surReponse(String(corps['appel'])));
  const fin = voip.addListener('fin', (corps) => surFin(String(corps['appel'])));
  return () => {
    reponse.remove();
    fin.remove();
  };
}

/** Ferme l'écran système de l'appel (iOS) : répondu dans l'application, refusé, ou clos de l'autre côté. */
export function cloreLAppelDuSysteme(appel: string): void {
  voip?.clore(appel);
}
