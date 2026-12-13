import { NativeModules } from 'react-native';

/**
 * Installe WebRTC natif comme globaux du moteur JavaScript, pour que `livekit-client` s'y appuie (US-634, ADR-0251).
 * Sans le module natif (Expo Go), rien n'est installé : la sonnerie renvoie alors au poste.
 */
export function preparerLeMediaNatif(): void {
  if (NativeModules.LKRNWebRTCModule == null) {
    return;
  }
  // Chargé seulement ici : importer le paquet sans son module natif lève une erreur au démarrage.
  // eslint-disable-next-line @typescript-eslint/no-require-imports
  const { registerGlobals } = require('@livekit/react-native') as typeof import('@livekit/react-native');
  registerGlobals();
}
