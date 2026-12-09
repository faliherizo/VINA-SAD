/**
 * Libellés de `suivi-des-interventions.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SUIVI_DES_INTERVENTIONS = {
  'ecran.suivi-des-interventions.suivi-des-interventions': 'Suivi des interventions',
  'ecran.suivi-des-interventions.l-etat-de-chaque-intervention-d-une-equipe':
    "L'état de chaque intervention d'une équipe : planifiée, non assignée, réalisée, refusée, reportée, annulée…",
  'ecran.suivi-des-interventions.periode-et-filtres': 'Période et filtres',
  'ecran.suivi-des-interventions.choisir-la-periode-et-les-filtres-du-suivi':
    'Choisir la période et les filtres du suivi',
  'ecran.suivi-des-interventions.equipe': 'Équipe',
  'ecran.suivi-des-interventions.du': 'Du',
  'ecran.suivi-des-interventions.au': 'Au',
  'ecran.suivi-des-interventions.etat': 'État',
  'ecran.suivi-des-interventions.tous-les-etats': 'Tous les états',
  'ecran.suivi-des-interventions.intervenant': 'Intervenant',
  'ecran.suivi-des-interventions.tous-les-intervenants': 'Tous les intervenants',
  'ecran.suivi-des-interventions.afficher': 'Afficher',
  'ecran.suivi-des-interventions.du-au-intervention': 'Du {{du}} au {{au}} — {{total}} intervention(s).',
  'ecran.suivi-des-interventions.du-au-intervention-dont-a-l-etat':
    'Du {{du}} au {{au}} — {{total}} intervention(s), dont {{affichees}} à l\'état « {{etat}} », affichée(s) ci-dessous.',
  'ecran.suivi-des-interventions.l-etat-se-deduit-le-dernier-constat-en-vigueur':
    "L'état se déduit : le dernier constat en vigueur du service rendu, sinon l'annulation ou la suspension à la planification, sinon l'absence de tout intervenant assigné.",
  'ecran.suivi-des-interventions.decompte-par-etat': 'Décompte par état',
  'ecran.suivi-des-interventions.nombre-d-interventions-par-etat': "Nombre d'interventions par état",
  'ecran.suivi-des-interventions.interventions': 'Interventions',
  'ecran.suivi-des-interventions.interventions-suivies': 'Interventions suivies',
  'ecran.suivi-des-interventions.constat': '(constat : {{statut}})',
  'ecran.suivi-des-interventions.etat-2': 'État : {{libelleEtat}}{{statut}}',
  'ecran.suivi-des-interventions.sans-usager': 'Sans usager',
  'ecran.suivi-des-interventions.participants': 'Participants : {{participants}}',
  'ecran.suivi-des-interventions.aucune-intervention-sur-cette-periode-pour-ces':
    'Aucune intervention sur cette période pour ces filtres.',
  'ecran.suivi-des-interventions.suivi-du-au-affiche-intervention':
    'Suivi du {{du}} au {{au}} affiché : {{interventions}} intervention(s).',
} as const;
