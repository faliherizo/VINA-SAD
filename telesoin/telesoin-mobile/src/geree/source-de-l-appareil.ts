import AsyncStorage from '@react-native-async-storage/async-storage';
import { requireOptionalNativeModule } from 'expo';
import { AppState, Platform, Settings } from 'react-native';

import { EffacementSelectif, SourceDeConfigurationGeree } from './configuration-geree';

/**
 * Adaptateur natif de la configuration gérée (critère 23.8, ADR-0129). Dépend de React Native : les essais Node
 * l'écartent, et éprouvent la logique par l'adaptateur d'essai.
 *
 * <p>iOS : AppConfig dépose le dictionnaire dans `NSUserDefaults` sous `com.apple.configuration.managed`; le module
 * `Settings` du cœur de React Native le lit, sans module natif ajouté. Android : le petit module Expo local
 * `modules/configuration-geree` lit `RestrictionsManager.getApplicationRestrictions()`. Web : rien n'est géré.
 *
 * <p>La console pousse une nouvelle configuration pendant que l'application dort, le plus souvent : elle est relue à
 * chaque retour au premier plan, et sur iOS dès que `NSUserDefaults` l'annonce.
 */

const CLE_APPCONFIG = 'com.apple.configuration.managed';

interface ModuleConfigurationGeree {
  lire(): Record<string, unknown>;
}

function lireSurLeSysteme(): Readonly<Record<string, unknown>> {
  if (Platform.OS === 'ios') {
    const gere: unknown = Settings.get(CLE_APPCONFIG);
    return typeof gere === 'object' && gere !== null ? (gere as Record<string, unknown>) : {};
  }
  if (Platform.OS === 'android') {
    return requireOptionalNativeModule<ModuleConfigurationGeree>('ConfigurationGeree')?.lire() ?? {};
  }
  return {};
}

export function sourceDeLAppareil(): SourceDeConfigurationGeree {
  return {
    lire: async () => lireSurLeSysteme(),
    ecouter: (surChangement) => {
      const abonnement = AppState.addEventListener('change', (etat) => {
        if (etat === 'active') {
          surChangement();
        }
      });
      const veilleIos = Platform.OS === 'ios' ? Settings.watchKeys(CLE_APPCONFIG, surChangement) : null;
      return () => {
        abonnement.remove();
        if (veilleIos !== null) {
          Settings.clearWatch(veilleIos);
        }
      };
    },
  };
}

/** L'effacement sélectif sur l'appareil : l'ordre appliqué est retenu dans AsyncStorage, sans rien de sensible. */
export function effacementSelectifDeLAppareil(effacer: () => Promise<boolean>): EffacementSelectif {
  return new EffacementSelectif(AsyncStorage, effacer);
}
