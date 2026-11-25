/**
 * Libellés de `anomalies-de-planification.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_ANOMALIES_DE_PLANIFICATION = {
  'ecran.anomalies-de-planification.anomalies-de-planification': 'Anomalies de planification',
  'ecran.anomalies-de-planification.interventions-prevues-sans-intervenant':
    'Interventions prévues sans intervenant, impossibles à placer sur une route, ou qui se chevauchent pour un même intervenant, sur les sept prochains jours.',
  'ecran.anomalies-de-planification.relever-les-anomalies': 'Relever les anomalies',
  'ecran.anomalies-de-planification.du-au-anomalie': 'Du {{du}} au {{au}} : {{anomalies}} anomalie(s).',
  'ecran.anomalies-de-planification.lieu-inconnu': 'Lieu inconnu',
  'ecran.anomalies-de-planification.avec-l-intervention': "(avec l'intervention de {{jourEtHeure}})",
  'ecran.anomalies-de-planification.a': '{{slice}} à {{slice2}}',
} as const;
