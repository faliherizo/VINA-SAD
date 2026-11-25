import { NiveauAlerte } from './modeles';

/**
 * Libellés des niveaux d'alerte (critère 1.2, ADR-0108) : l'établissement les renomme par les clés
 * `alerte.niveau.*` du fichier de référence `i18n/interface_fr.properties`; les quatre niveaux et leur
 * ordre restent ceux du code. La valeur ici est la valeur livrée.
 */
export const LIBELLES_DES_NIVEAUX_D_ALERTE = {
  'alerte.niveau.information.libelle': 'Information',
  'alerte.niveau.vigilance.libelle': 'Vigilance',
  'alerte.niveau.urgente.libelle': 'Urgente',
  'alerte.niveau.critique.libelle': 'Critique',
} as const;

export type CleDeNiveauDAlerte = keyof typeof LIBELLES_DES_NIVEAUX_D_ALERTE;

export function cleDuNiveau(niveau: NiveauAlerte): CleDeNiveauDAlerte {
  return `alerte.niveau.${niveau.toLowerCase() as Lowercase<NiveauAlerte>}.libelle`;
}
