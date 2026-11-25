/**
 * Libellés de `analyse-antivirus.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_ANALYSE_ANTIVIRUS = {
  'ecran.analyse-antivirus.non-analyse': 'non analysé',
  'ecran.analyse-antivirus.aucune-menace-detectee': 'aucune menace détectée',
  'ecran.analyse-antivirus.menace-detectee': 'menace détectée',
  'ecran.analyse-antivirus.antivirus': 'Antivirus : {{NON_ANALYSE}}',
} as const;
