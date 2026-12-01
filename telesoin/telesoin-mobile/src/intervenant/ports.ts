/**
 * Ports de la tournée hors ligne (ADR-0050). Les implantations propres à l'appareil — trousseau du
 * système, stockage — vivent hors de ce répertoire, qui reste sans React Native ni Expo : c'est ce qui
 * le rend vérifiable par les essais Node.
 */

/**
 * Trousseau sécurisé du système (Keychain sur iOS, Keystore sur Android). Il ne garde qu'une chose : la
 * clé de chiffrement du coffre.
 *
 * <p>`estSecurise` à faux désigne un trousseau qui n'en est pas un — module absent, web : le coffre
 * refuse alors d'écrire quoi que ce soit sur l'appareil.
 */
export interface Trousseau {
  readonly estSecurise: boolean;
  lire(cle: string): Promise<string | null>;
  ecrire(cle: string, valeur: string): Promise<void>;
  effacer(cle: string): Promise<void>;
}

/** Chiffrement authentifié; la clé circule encodée en base64. */
export interface Chiffrement {
  genererCle(): Promise<string>;
  chiffrer(cle: string, clair: string): Promise<string>;
  dechiffrer(cle: string, chiffre: string): Promise<string>;
}

/** Stockage ordinaire de l'appareil (AsyncStorage) : il ne reçoit que du texte chiffré. */
export interface StockageBrut {
  getItem(cle: string): Promise<string | null>;
  setItem(cle: string, valeur: string): Promise<void>;
  removeItem(cle: string): Promise<void>;
}

/** Horloge injectée : l'expiration s'éprouve sans attendre. */
export type Horloge = () => Date;

/** Tirage d'un identifiant client unique. */
export type GenerateurDIdentifiant = () => string;

/**
 * Empreinte SHA-256 d'un texte encodé en UTF-8, en hexadécimal minuscule (ADR-0171) : WebCrypto là où il existe,
 * `expo-crypto` sur le moteur Hermes.
 */
export type Condenseur = (texte: string) => Promise<string>;
