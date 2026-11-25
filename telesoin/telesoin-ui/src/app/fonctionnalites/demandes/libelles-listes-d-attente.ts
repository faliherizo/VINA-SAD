/**
 * Libellés de `listes-d-attente.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_LISTES_D_ATTENTE = {
  'ecran.listes-d-attente.listes-d-attente': "Listes d'attente",
  'ecran.listes-d-attente.la-liste-d-attente-de-chaque-service':
    "La liste d'attente de chaque service : les demandes inscrites, la plus prioritaire d'abord, puis la plus ancienne. Une demande s'inscrit depuis sa fiche, à l'écran Demandes.",
  'ecran.listes-d-attente.liste-du-service': 'Liste du service',
  'ecran.listes-d-attente.service': 'Service',
  'ecran.listes-d-attente.choisissez-un-service': '— Choisissez un service —',
  'ecran.listes-d-attente.demande-s-en-attente': '{{total}} demande(s) en attente.',
  'ecran.listes-d-attente.inscriptions-en-attente': 'Inscriptions en attente',
  'ecran.listes-d-attente.urgente': 'Urgente ·',
  'ecran.listes-d-attente.priorite-inscrite':
    'Priorité {{priorite}} · inscrite le {{inscriteA}} par {{inscritePar}} ·',
  'ecran.listes-d-attente.jour-s-d-attente': "{{joursDAttente}} jour(s) d'attente",
  'ecran.listes-d-attente.historique-des-priorites': 'Historique des priorités de {{nomUsager}}',
  'ecran.listes-d-attente.inscription': 'Inscription à',
  'ecran.listes-d-attente.par': '{{survenuA}} — {{avant}}{{apres}}, par {{auteur}}{{motif}}',
  'ecran.listes-d-attente.historique': 'Historique',
  'ecran.listes-d-attente.changer-la-priorite': 'Changer la priorité de {{nomUsager}}',
  'ecran.listes-d-attente.changer-la-priorite-2': 'Changer la priorité',
  'ecran.listes-d-attente.sortir-de-la-liste': 'Sortir {{nomUsager}} de la liste',
  'ecran.listes-d-attente.sortir-de-la-liste-2': 'Sortir de la liste',
  'ecran.listes-d-attente.nouvelle-priorite': 'Nouvelle priorité',
  'ecran.listes-d-attente.motif': 'Motif',
  'ecran.listes-d-attente.enregistrer-la-priorite': 'Enregistrer la priorité',
  'ecran.listes-d-attente.annuler': 'Annuler',
  'ecran.listes-d-attente.motif-de-la-sortie': 'Motif de la sortie',
  'ecran.listes-d-attente.confirmer-la-sortie': 'Confirmer la sortie',
  'ecran.listes-d-attente.aucune-demande-n-attend-pour-ce-service': "Aucune demande n'attend pour ce service.",
  'ecran.listes-d-attente.afficher-plus-d-inscriptions': "Afficher plus d'inscriptions",
  'ecran.listes-d-attente.choisissez-un-service-pour-voir-sa-liste':
    "Choisissez un service pour voir sa liste d'attente.",
  'ecran.listes-d-attente.priorite-de-changee': 'Priorité de {{nomUsager}} changée.',
  'ecran.listes-d-attente.inscription-de-sortie-de-la-liste-d-attente':
    "Inscription de {{nomUsager}} sortie de la liste d'attente.",
} as const;
