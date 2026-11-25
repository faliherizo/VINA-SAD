/**
 * Libellés de `reglage-rappels.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_REGLAGE_RAPPELS = {
  'ecran.reglage-rappels.horaire-des-rappels': 'Horaire des rappels',
  'ecran.reglage-rappels.quand-un-rappel-peut-etre-presente-a-l-usager':
    "Quand un rappel peut être présenté à l'usager, et combien de temps à l'avance. Ce réglage s'applique à tous les protocoles de l’établissement.",
  'ecran.reglage-rappels.aucun-horaire-n-a-encore-ete-fixe-pour-votre':
    'Aucun horaire n’a encore été fixé pour votre établissement. Les valeurs ci-dessous sont celles appliquées par défaut : une journée de service ordinaire, de 8 h à 20 h.',
  'ecran.reglage-rappels.heures-ou-l-on-peut-deranger': "Heures où l'on peut déranger",
  'ecran.reglage-rappels.hors-de-cette-plage-aucun-rappel':
    "Hors de cette plage, aucun rappel n'est présenté, même si l'échéance est proche. Un rappel qui s’affiche la nuit ne fait pas prendre la mesure : il réveille.",
  'ecran.reglage-rappels.debut-de-la-journee': 'Début de la journée',
  'ecran.reglage-rappels.fin-de-la-journee': 'Fin de la journée',
  'ecran.reglage-rappels.fuseau': 'Fuseau',
  'ecran.reglage-rappels.avance-et-delai-de-grace': 'Avance et délai de grâce',
  'ecran.reglage-rappels.trop-tot-le-rappel-est-oublie-avant-l-echeance':
    'Trop tôt, le rappel est oublié avant l’échéance ; trop tard, il cesse d’annoncer pour se mettre à constater une mesure que la personne ne peut plus prendre.',
  'ecran.reglage-rappels.avance-minutes': 'Avance (minutes)',
  'ecran.reglage-rappels.delai-de-grace-minutes': 'Délai de grâce (minutes)',
  'ecran.reglage-rappels.enregistrement': 'Enregistrement…',
  'ecran.reglage-rappels.enregistrer-l-horaire': 'Enregistrer l’horaire',
  'ecran.reglage-rappels.chargement-de-l-horaire': "Chargement de l'horaire…",
  'ecran.reglage-rappels.celui-de-l-etablissement': 'Celui de l’établissement',
  'ecran.reglage-rappels.heure-de-l-est-montreal-quebec': 'Heure de l’Est (Montréal, Québec)',
  'ecran.reglage-rappels.heure-de-l-atlantique-blanc-sablon': 'Heure de l’Atlantique (Blanc-Sablon)',
} as const;
