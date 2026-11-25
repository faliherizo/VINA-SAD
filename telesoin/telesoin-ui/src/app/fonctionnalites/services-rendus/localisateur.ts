import { Injectable } from '@angular/core';

/** Le code d'erreur de l'API de géolocalisation en raison consignée : 1 est le refus de la permission. */
export function raisonSansPosition(code: number): 'PERMISSION_REFUSEE' | 'POSITION_INDISPONIBLE' {
  return code === 1 ? 'PERMISSION_REFUSEE' : 'POSITION_INDISPONIBLE';
}

/** Une position relevée, ou pourquoi il n'y en a pas. */
export type Releve =
  | { readonly latitude: number; readonly longitude: number; readonly precisionMetres: number }
  | { readonly indisponible: 'PERMISSION_REFUSEE' | 'POSITION_INDISPONIBLE' };

/**
 * La position de l'appareil, relevée une seule fois à la demande de la personne (ADR-0103) : jamais suivie, jamais
 * gardée par l'écran au-delà de la confirmation.
 */
@Injectable({ providedIn: 'root' })
export class Localisateur {
  relever(): Promise<Releve> {
    const geolocalisation = globalThis.navigator?.geolocation;
    if (!geolocalisation) {
      return Promise.resolve({ indisponible: 'POSITION_INDISPONIBLE' });
    }
    return new Promise((resoudre) => geolocalisation.getCurrentPosition(
      (position) => resoudre({ latitude: position.coords.latitude, longitude: position.coords.longitude,
        precisionMetres: Math.round(position.coords.accuracy) }),
      (erreur) => resoudre({ indisponible: raisonSansPosition(erreur.code) }),
      { enableHighAccuracy: true, timeout: 15_000, maximumAge: 0 },
    ));
  }
}
