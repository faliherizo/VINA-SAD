/**
 * Libellés de l'écran « Services rendus », par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu
 * les libellés effectifs.
 */
export const LIBELLES_DES_SERVICES_RENDUS = {
  'ecran.services-rendus.titre': 'Services rendus',
  'ecran.services-rendus.precision':
    'Écarts entre services autorisés, planifiés et rendus, et corrections qui attendent votre approbation.',
  'ecran.services-rendus.corrections': 'Corrections à approuver',
  'ecran.services-rendus.sans-usager': 'Sans usager',
  'ecran.services-rendus.en-vigueur': 'En vigueur : {{version}}',
  'ecran.services-rendus.proposee': 'Proposée : {{version}}',
  'ecran.services-rendus.auteur-et-motif': 'Par {{auteur}} — motif : {{motif}}',
  'ecran.services-rendus.voir-l-occurrence': "Voir l'occurrence du {{jour}}",
  'ecran.services-rendus.trancher': 'Trancher la correction du {{jour}}',
  'ecran.services-rendus.motif': 'Motif (obligatoire pour refuser)',
  'ecran.services-rendus.approuver': 'Approuver',
  'ecran.services-rendus.refuser': 'Refuser',
  'ecran.services-rendus.propre-correction': 'Votre propre correction : une autre personne en décide.',
  'ecran.services-rendus.aucune-correction': "Aucune correction n'attend d'approbation.",
  'ecran.services-rendus.correction-approuvee': 'Correction approuvée.',
  'ecran.services-rendus.correction-refusee': 'Correction refusée.',
  'ecran.services-rendus.file': 'File des écarts',
  'ecran.services-rendus.filtrer': 'Filtrer les écarts',
  'ecran.services-rendus.du': 'Du',
  'ecran.services-rendus.au': 'Au',
  'ecran.services-rendus.equipe': 'Équipe',
  'ecran.services-rendus.toutes-mes-equipes': 'Toutes mes équipes',
  'ecran.services-rendus.afficher': 'Afficher',
  'ecran.services-rendus.totaux':
    'Du {{du}} au {{au}} : {{ecarts}} occurrence(s) en écart sur {{rapprochees}} rapprochée(s), le service facturé par les prestataires compris.',
  'ecran.services-rendus.occurrences-en-ecart': 'Occurrences en écart',
  'ecran.services-rendus.a-assigner': 'À assigner',
  'ecran.services-rendus.statut': 'Statut : {{statut}}',
  'ecran.services-rendus.non-confirme': 'non confirmé',
  'ecran.services-rendus.ecarts-du': 'Écarts du {{heure}}',
  'ecran.services-rendus.facture-pour': 'Facturé pour l’occurrence du {{heure}}',
  'ecran.services-rendus.ligne-facturee': 'Facture {{facture}} de {{prestataire}}, ligne {{rang}} : {{ecarts}}',
  'ecran.services-rendus.concorde': 'concorde',
  'ecran.services-rendus.ouvrir-l-occurrence': "Ouvrir l'occurrence du {{heure}}",
  'ecran.services-rendus.aucun-ecart': 'Aucun écart sur cette période.',
  'ecran.services-rendus.facture-sans-occurrence': 'Facturé sans occurrence planifiée',
  'ecran.services-rendus.facture-et-ligne': '{{usager}} · facture {{facture}} de {{prestataire}}, ligne {{rang}}',
  'ecran.services-rendus.concorde-majuscule': 'Concorde',
} as const;
