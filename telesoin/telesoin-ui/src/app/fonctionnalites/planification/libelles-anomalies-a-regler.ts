/**
 * Libellés de `anomalies-a-regler.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_ANOMALIES_A_REGLER = {
  'ecran.anomalies-a-regler.titre': 'Anomalies de planification',
  'ecran.anomalies-a-regler.chargement': 'Lecture des anomalies…',
  'ecran.anomalies-a-regler.illisibles': 'Les anomalies de planification ne peuvent pas être lues pour le moment.',
  'ecran.anomalies-a-regler.reessayer': 'Réessayer',
  'ecran.anomalies-a-regler.du-au': 'Du {{du}} au {{au}} : {{nombre}} anomalie(s).',
  'ecran.anomalies-a-regler.sans-intervenant': 'Sans intervenant',
  'ecran.anomalies-a-regler.impossible-a-placer': 'Impossible à placer',
  'ecran.anomalies-a-regler.chevauchement': 'Chevauchement',
  'ecran.anomalies-a-regler.moment': '{{jour}} à {{heure}}',
  'ecran.anomalies-a-regler.regler': 'Régler',
  'ecran.anomalies-a-regler.regler-l-anomalie': 'l’anomalie du {{moment}} : ouvrir l’occurrence',
} as const;
