/**
 * Libellés de `service-taches.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SERVICE_TACHES = {
  'ecran.service-taches.tache-ouverte': 'Tâche ouverte.',
  'ecran.service-taches.fait': '{{transition}} : fait.',
  'ecran.service-taches.fait-realisation-consignee': '{{transition}} : fait, réalisation consignée.',
  'ecran.service-taches.tache-reassignee': 'Tâche réassignée.',
  'ecran.service-taches.la-realisation-n-a-pas-pu-etre-consignee':
    'La réalisation n’a pas pu être consignée. Vérifiez la saisie, puis réessayez.',
  'ecran.service-taches.a-faire': 'À faire',
  'ecran.service-taches.en-cours': 'En cours',
  'ecran.service-taches.faites': 'Faites',
  'ecran.service-taches.annulees': 'Annulées',
  'ecran.service-taches.toutes': 'Toutes',
} as const;
