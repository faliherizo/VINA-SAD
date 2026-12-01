/**
 * Libellés de `evaluations-rsipa.ts`, par clé du fichier de référence `i18n/interface_fr.properties` (critère 1.2,
 * ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_EVALUATIONS_RSIPA = {
  'ecran.evaluations-rsipa.titre': 'Évaluations du RSIPA',
  'ecran.evaluations-rsipa.precision-du-titre':
    'Versées depuis un export du RSIPA, telles que le RSIPA les a calculées : l’OEMC et le profil ISO-SMAF s’y saisissent, rien ne se recalcule ici.',
  'ecran.evaluations-rsipa.aucune': 'Aucune évaluation du RSIPA n’est versée au dossier.',
  'ecran.evaluations-rsipa.indisponible': 'Les évaluations du RSIPA ne peuvent pas être lues pour le moment.',
  'ecran.evaluations-rsipa.profil': 'Profil ISO-SMAF {{profil}}',
  'ecran.evaluations-rsipa.plus-recente': 'Plus récente',
  'ecran.evaluations-rsipa.evaluee-le': 'Évaluation OEMC du {{le}}',
  'ecran.evaluations-rsipa.score': 'Score SMAF : {{score}}',
  'ecran.evaluations-rsipa.numero': 'Évaluation no {{numero}}',
  'ecran.evaluations-rsipa.provenance':
    'Provenance : {{source}} — fichier « {{fichier}} », ligne {{ligne}}, {{format}}; importée par {{par}} le {{le}}.',
  'ecran.evaluations-rsipa.format-gabarit': 'gabarit d’hypothèse du format',
  'ecran.evaluations-rsipa.format-version': 'format version {{version}}',
} as const;
