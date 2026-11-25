/**
 * Un format d'import des factures tel que le serveur le décrit (critère 9.1, ADR-0110), et ses conversions de saisie.
 * Le serveur n'écrit pas un champ sans valeur : il est absent, non `null`.
 */

export const ENCODAGES = ['UTF_8', 'WINDOWS_1252', 'ISO_8859_1'] as const;
export const SEPARATEURS = ['POINT_VIRGULE', 'VIRGULE', 'TABULATION', 'BARRE_VERTICALE'] as const;
export const DECIMALES = ['POINT', 'VIRGULE', 'POINT_OU_VIRGULE'] as const;
export const MILLIERS = ['AUCUN', 'ESPACE', 'VIRGULE', 'POINT', 'APOSTROPHE'] as const;
export const MONTANTS = ['DOLLARS', 'CENTS'] as const;
export const UNITES = ['CELLE_DU_TARIF', 'HEURE', 'QUART_D_HEURE', 'MINUTE', 'VISITE'] as const;
export const CHAMPS = ['NAM', 'DATE', 'SERVICE', 'QUANTITE', 'MONTANT', 'UNITE', 'PRESTATAIRE'] as const;

export type Champ = (typeof CHAMPS)[number];

export interface Colonne {
  readonly champ: Champ;
  readonly nom?: string | null;
  readonly position?: number | null;
}

export interface DescriptionDeFormat {
  readonly encodage: string;
  readonly separateur: string;
  readonly guillemets: boolean;
  readonly entete: boolean;
  readonly ignoreesDebut: number;
  readonly ignoreesFin: number;
  readonly ignoreesPrefixe: string;
  readonly colonnes: readonly Colonne[];
  readonly date: string;
  readonly decimale: string;
  readonly milliers: string;
  readonly dollarTolere: boolean;
  readonly montant: string;
  readonly quantite: string;
  readonly unites: Readonly<Record<string, string>>;
  readonly services: Readonly<Record<string, string>>;
  readonly prestataires: Readonly<Record<string, string>>;
}

export interface VueVersion {
  readonly identifiant: string;
  readonly prestataire?: string | null;
  readonly numero: number;
  readonly nom: string;
  readonly description: DescriptionDeFormat;
  readonly creePar: string;
  readonly creeLe: string;
  readonly essayee: boolean;
  readonly enVigueur: boolean;
}

export interface VueChangement {
  readonly prestataire?: string | null;
  readonly nom?: string | null;
  readonly numero?: number | null;
  readonly motif: string;
  readonly par: string;
  readonly le: string;
}

export interface VueFormats {
  readonly livre: DescriptionDeFormat;
  readonly versions: readonly VueVersion[];
  readonly historique: readonly VueChangement[];
}

export interface VueLigneEssayee {
  readonly numero: number;
  readonly nam: string;
  readonly jour: string;
  readonly service: string;
  readonly quantite: string;
  readonly montantEnCents: number;
}

export interface VueEssai {
  readonly reussi: boolean;
  readonly lignesLues: number;
  readonly montantEnCents: number;
  readonly apercu: readonly VueLigneEssayee[];
  readonly servicesInconnus: readonly string[];
  readonly erreurs: readonly string[];
}

/** 2 Mio, comme le serveur : au-delà, le fichier n'est pas même lu. */
export const TAILLE_MAXIMALE = 2 * 1024 * 1024;

/** Les octets du fichier, tels quels, en base64 : c'est le serveur qui les décode, selon le format en vigueur. */
export async function fichierEnBase64(fichier: File): Promise<string> {
  const octets = new Uint8Array(await fichier.arrayBuffer());
  let binaire = '';
  for (let debut = 0; debut < octets.length; debut += 0x8000) {
    binaire += String.fromCharCode(...octets.subarray(debut, debut + 0x8000));
  }
  return btoa(binaire);
}

/** Une colonne saisie : un nombre est une position, le reste un nom d'en-tête; vide, le champ n'est pas lu. */
export function lireLaColonne(champ: Champ, saisie: string): Colonne | null {
  const texte = saisie.trim();
  if (!texte) {
    return null;
  }
  return /^\d{1,3}$/.test(texte) ? { champ, nom: null, position: Number(texte) } : { champ, nom: texte, position: null };
}

export function ecrireLaColonne(colonnes: readonly Colonne[], champ: Champ): string {
  const colonne = colonnes.find((une) => une.champ === champ);
  return colonne?.nom ?? colonne?.position?.toString() ?? '';
}

/** Une correspondance saisie, ligne par ligne, « code = valeur »; les lignes fautives sont rendues, jamais devinées. */
export function lireLaCorrespondance(
  saisie: string,
  traduire: (valeur: string) => string | null,
): { readonly codes: Record<string, string>; readonly fautives: readonly string[] } {
  const codes: Record<string, string> = {};
  const fautives: string[] = [];
  for (const ligne of saisie.split('\n').map((une) => une.trim()).filter((une) => une)) {
    const egal = ligne.indexOf('=');
    const code = ligne.slice(0, Math.max(egal, 0)).trim();
    const valeur = egal > 0 ? traduire(ligne.slice(egal + 1).trim()) : null;
    if (!code || !valeur || Object.hasOwn(codes, code)) {
      fautives.push(ligne);
    } else {
      codes[code] = valeur;
    }
  }
  return { codes, fautives };
}

export function ecrireLaCorrespondance(codes: Readonly<Record<string, string>>, nommer: (valeur: string) => string): string {
  return Object.entries(codes).map(([code, valeur]) => `${code} = ${nommer(valeur)}`).join('\n');
}
