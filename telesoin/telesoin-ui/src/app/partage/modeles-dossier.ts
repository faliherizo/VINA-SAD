import { EtatAlerte, NiveauAlerte, Parametre } from './modeles';

/** Contrats du dossier de télésuivi, en miroir de `ConsulterDossierUsager` côté serveur. */

export interface PointMesure {
  readonly priseA: string;
  readonly recueA: string;
  readonly valeur: number;
  readonly modeCollecte: string;
  readonly transmiseEnDiffere: boolean;
}

export interface SerieParametre {
  readonly parametre: Parametre;
  readonly libelle: string;
  readonly unite: string;
  /** Description du seuil applicable, par exemple « ≥ 92 » ou « 60 – 82 ». */
  readonly seuilApplicable: string | null;
  readonly points: readonly PointMesure[];
}

/**
 * Décomposition des occurrences attendues par devenir.
 *
 * Les trois causes sont distinctes à dessein : une mesure non prise appelle un rappel à l'usager,
 * une mesure prise mais non transmise appelle une vérification de la passerelle. Un taux global les
 * confondrait.
 */
export interface Adherence {
  readonly attendues: number;
  readonly satisfaites: number;
  readonly prisesNonTransmises: number;
  readonly nonPrises: number;
  readonly annulees: number;
  readonly tauxTransmissionPourcent: number;
}

export interface AlerteResumee {
  readonly identifiant: string;
  readonly niveau: NiveauAlerte;
  readonly etat: EtatAlerte;
  readonly motif: string;
  readonly genereeA: string;
}

export interface Dossier {
  readonly usager: string;
  readonly etablissement: string;
  readonly codeProtocole: string;
  readonly etatSuivi: string;
  readonly activeA: string;
  readonly joursDeSuivi: number;
  readonly versionSeuils: number;
  readonly adherence: Adherence;
  readonly series: readonly SerieParametre[];
  readonly alertes: readonly AlerteResumee[];
}

/**
 * Extrait les bornes numériques d'une description de seuil pour les tracer.
 * Formats produits par le serveur : « ≥ 92 », « ≤ 150 », « 60 – 82 ».
 */
export function bornesDe(description: string | null): {
  inferieure: number | null;
  superieure: number | null;
} {
  if (!description) {
    return { inferieure: null, superieure: null };
  }
  const nombres = description.match(/-?\d+(?:[.,]\d+)?/g)?.map((valeur) => Number(valeur.replace(',', '.')));

  if (!nombres || nombres.length === 0) {
    return { inferieure: null, superieure: null };
  }
  if (description.startsWith('≥')) {
    return { inferieure: nombres[0], superieure: null };
  }
  if (description.startsWith('≤')) {
    return { inferieure: null, superieure: nombres[0] };
  }
  return { inferieure: nombres[0], superieure: nombres[1] ?? null };
}
