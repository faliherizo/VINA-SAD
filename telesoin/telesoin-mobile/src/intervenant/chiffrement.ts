import { gcm } from '@noble/ciphers/aes.js';

import { Chiffrement, Condenseur, GenerateurDIdentifiant, Trousseau } from './ports';

/**
 * Chiffrement du coffre de tournée (ADR-0050) : AES-GCM 256 par WebCrypto, vecteur d'initialisation
 * aléatoire de douze octets à chaque écriture, placé devant le texte chiffré. GCM authentifie : un texte
 * altéré sur l'appareil ne se déchiffre pas, il est refusé.
 *
 * <p>WebCrypto existe sur le web et dans Node; le moteur Hermes de React Native ne l'offre pas. Sans
 * lui, {@link chiffrementWebCrypto} rend `null` et le coffre reste en mémoire : on ne remplace pas un
 * chiffrement absent par un chiffrement maison.
 */

const LONGUEUR_IV = 12;
const ALGORITHME = 'AES-GCM';

/** Le sous-ensemble de WebCrypto dont le coffre se sert. */
export interface CryptoMinimal {
  readonly subtle: SubtleCrypto;
  getRandomValues<T extends ArrayBufferView | null>(tableau: T): T;
}

export function cryptoDuSysteme(): CryptoMinimal | null {
  const candidat = (globalThis as { crypto?: Partial<CryptoMinimal> }).crypto;
  return candidat?.subtle && typeof candidat.getRandomValues === 'function'
    ? (candidat as CryptoMinimal)
    : null;
}

/** L'empreinte SHA-256 par WebCrypto (ADR-0171); `null` sans WebCrypto, comme sur Hermes. */
export function condenseurWebCrypto(crypto: CryptoMinimal | null = cryptoDuSysteme()): Condenseur | null {
  if (!crypto) {
    return null;
  }
  return async (texte) => {
    const empreinte = new Uint8Array(await crypto.subtle.digest('SHA-256', new TextEncoder().encode(texte)));
    return Array.from(empreinte, (octet) => octet.toString(16).padStart(2, '0')).join('');
  };
}

export function chiffrementWebCrypto(crypto: CryptoMinimal | null = cryptoDuSysteme()): Chiffrement | null {
  if (!crypto) {
    return null;
  }
  const importer = (cle: string) =>
    crypto.subtle.importKey('raw', depuisBase64(cle), { name: ALGORITHME }, false, ['encrypt', 'decrypt']);
  return {
    async genererCle() {
      return versBase64(crypto.getRandomValues(new Uint8Array(32)));
    },
    async chiffrer(cle, clair) {
      const iv = crypto.getRandomValues(new Uint8Array(LONGUEUR_IV));
      const chiffre = new Uint8Array(
        await crypto.subtle.encrypt({ name: ALGORITHME, iv }, await importer(cle), new TextEncoder().encode(clair)),
      );
      const tout = new Uint8Array(LONGUEUR_IV + chiffre.length);
      tout.set(iv);
      tout.set(chiffre, LONGUEUR_IV);
      return versBase64(tout);
    },
    async dechiffrer(cle, texte) {
      const tout = depuisBase64(texte);
      const clair = await crypto.subtle.decrypt(
        { name: ALGORITHME, iv: tout.slice(0, LONGUEUR_IV) },
        await importer(cle),
        tout.slice(LONGUEUR_IV),
      );
      return new TextDecoder().decode(clair);
    },
  };
}

/**
 * Chiffrement du coffre là où WebCrypto manque — le moteur Hermes de l'appareil (critères 4.5, 6.8, 16.11) : le même
 * AES-GCM 256, par `@noble/ciphers` (bibliothèque auditée, en JavaScript pur, sans module natif), et le même format —
 * vecteur d'initialisation de douze octets devant le texte chiffré et son étiquette. Un texte écrit par l'un se lit
 * par l'autre. L'aléa vient du système (`expo-crypto` sur l'appareil); il est injecté, jamais tiré par `Math.random`.
 */
export function chiffrementAesGcm(aleatoire: (octets: number) => Uint8Array): Chiffrement {
  return {
    async genererCle() {
      return versBase64(aleatoire(32));
    },
    async chiffrer(cle, clair) {
      const iv = aleatoire(LONGUEUR_IV);
      const chiffre = gcm(depuisBase64(cle), iv).encrypt(new TextEncoder().encode(clair));
      const tout = new Uint8Array(LONGUEUR_IV + chiffre.length);
      tout.set(iv);
      tout.set(chiffre, LONGUEUR_IV);
      return versBase64(tout);
    },
    async dechiffrer(cle, texte) {
      const tout = depuisBase64(texte);
      return new TextDecoder().decode(gcm(depuisBase64(cle), tout.slice(0, LONGUEUR_IV))
        .decrypt(tout.slice(LONGUEUR_IV)));
    },
  };
}

/**
 * Trousseau par défaut tant que `expo-secure-store` n'est pas installé : il ne garde rien et le dit.
 * Le coffre, le voyant, ne laisse rien sur l'appareil — refus par défaut.
 */
export const TROUSSEAU_INDISPONIBLE: Trousseau = {
  estSecurise: false,
  async lire() {
    return null;
  },
  async ecrire() {
    throw new Error('Aucun trousseau sécurisé sur cet appareil.');
  },
  async effacer() {
    // Rien n'a jamais été écrit.
  },
};

/**
 * Identifiant client d'une saisie (UUID v4). Il n'a rien de secret : il doit seulement ne pas se répéter,
 * d'où le repli sur `Math.random` là où le moteur n'offre aucun tirage cryptographique.
 */
export function generateurDIdentifiant(crypto: CryptoMinimal | null = cryptoDuSysteme()): GenerateurDIdentifiant {
  return () => {
    const octets = new Uint8Array(16);
    if (crypto) {
      crypto.getRandomValues(octets);
    } else {
      octets.forEach((_, rang) => {
        octets[rang] = Math.floor(Math.random() * 256);
      });
    }
    octets[6] = (octets[6]! & 0x0f) | 0x40;
    octets[8] = (octets[8]! & 0x3f) | 0x80;
    const hexa = [...octets].map((octet) => octet.toString(16).padStart(2, '0')).join('');
    return `${hexa.slice(0, 8)}-${hexa.slice(8, 12)}-${hexa.slice(12, 16)}-${hexa.slice(16, 20)}-${hexa.slice(20)}`;
  };
}

const ALPHABET = 'ABCDEFGHIJKLMNOPQRSTUVWXYZabcdefghijklmnopqrstuvwxyz0123456789+/';

/** Base64 sans `Buffer` ni `btoa`, qu'aucun moteur mobile ne garantit. */
export function versBase64(octets: Uint8Array): string {
  let sortie = '';
  for (let rang = 0; rang < octets.length; rang += 3) {
    const a = octets[rang]!;
    const b = octets[rang + 1];
    const c = octets[rang + 2];
    const triple = (a << 16) | ((b ?? 0) << 8) | (c ?? 0);
    sortie += ALPHABET[(triple >> 18) & 63]! + ALPHABET[(triple >> 12) & 63]!;
    sortie += b === undefined ? '=' : ALPHABET[(triple >> 6) & 63]!;
    sortie += c === undefined ? '=' : ALPHABET[triple & 63]!;
  }
  return sortie;
}

export function depuisBase64(texte: string): Uint8Array<ArrayBuffer> {
  const propre = texte.replace(/=+$/, '');
  const octets = new Uint8Array(new ArrayBuffer(Math.floor((propre.length * 3) / 4)));
  let tampon = 0;
  let bits = 0;
  let rang = 0;
  for (const caractere of propre) {
    const valeur = ALPHABET.indexOf(caractere);
    if (valeur < 0) {
      throw new Error('Texte base64 invalide.');
    }
    tampon = (tampon << 6) | valeur;
    bits += 6;
    if (bits >= 8) {
      bits -= 8;
      octets[rang++] = (tampon >> bits) & 0xff;
    }
  }
  return octets;
}
