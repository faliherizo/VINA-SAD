/**
 * Libellés de `regles-des-types-de-partenaires.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_REGLES_DES_TYPES_DE_PARTENAIRES = {
  'ecran.regles-des-types-de-partenaires.titre': 'Règles par type de prestataire',
  'ecran.regles-des-types-de-partenaires.precision':
    'Ce que chaque type de prestataire du continuum ouvre au portail, ce qu’il voit du dossier et à quelles conditions. Chaque changement publie une version signée et motivée.',
  'ecran.regles-des-types-de-partenaires.refus-par-defaut':
    'Un type que vous n’avez pas réglé n’ouvre rien : ni portail, ni renseignement, ni compte.',
  'ecran.regles-des-types-de-partenaires.type': 'Type de prestataire',
  'ecran.regles-des-types-de-partenaires.type.regle': '{{type}} — version {{numero}}',
  'ecran.regles-des-types-de-partenaires.type.non-regle': '{{type}} — non réglé, fermé',
  'ecran.regles-des-types-de-partenaires.type.inactif': '{{type}} (inactif)',
  'ecran.regles-des-types-de-partenaires.regles-du-type': 'Règles de {{type}}',
  'ecran.regles-des-types-de-partenaires.en-vigueur':
    'Version {{numero}} en vigueur, publiée par {{par}} le {{le}} : {{motif}}',
  'ecran.regles-des-types-de-partenaires.jamais-regle':
    'Ce type n’a jamais été réglé : ses règles sont fermées. Cochez ce que vous lui ouvrez.',
  'ecran.regles-des-types-de-partenaires.fonctions': 'Fonctions du portail ouvertes',
  'ecran.regles-des-types-de-partenaires.fonctions.aucune':
    'Aucune fonction cochée : les partenaires de ce type n’ont pas de portail.',
  'ecran.regles-des-types-de-partenaires.fonction.orientations':
    'Recevoir des orientations, les accepter, les refuser et les commenter',
  'ecran.regles-des-types-de-partenaires.fonction.messages': 'Écrire à l’établissement sur un mandat',
  'ecran.regles-des-types-de-partenaires.fonction.signalements': 'Signaler un écart ou un événement',
  'ecran.regles-des-types-de-partenaires.fonction.confirmation-des-services': 'Confirmer les visites planifiées',
  'ecran.regles-des-types-de-partenaires.fonction.services-declares': 'Déclarer un service rendu hors plan',
  'ecran.regles-des-types-de-partenaires.fonction.disponibilites': 'Déclarer ses disponibilités',
  'ecran.regles-des-types-de-partenaires.fonction.pieces-partagees': 'Lire les pièces que l’équipe lui ouvre',
  'ecran.regles-des-types-de-partenaires.fonction.depot-de-pieces': 'Déposer des pièces en quarantaine',
  'ecran.regles-des-types-de-partenaires.fonction.plans-partages': 'Lire en lecture seule les plans qui lui sont ouverts',
  'ecran.regles-des-types-de-partenaires.renseignements': 'Renseignements du dossier montrés (minimum nécessaire)',
  'ecran.regles-des-types-de-partenaires.renseignements.precision':
    'Le service demandé reste toujours lisible; le reste ne paraît que si vous le cochez, et tant que l’usager admet le partage.',
  'ecran.regles-des-types-de-partenaires.renseignement.nom-de-l-usager': 'Nom de l’usager',
  'ecran.regles-des-types-de-partenaires.renseignement.objet-de-la-demande': 'Objet de la demande',
  'ecran.regles-des-types-de-partenaires.renseignement.motif-de-l-orientation': 'Motif de l’orientation',
  'ecran.regles-des-types-de-partenaires.renseignement.echeance': 'Échéance de la demande',
  'ecran.regles-des-types-de-partenaires.renseignement.plan-complet': 'Éléments d’un plan partagé confiés à d’autres',
  'ecran.regles-des-types-de-partenaires.pieces-visibles': 'Catégories de pièces que l’équipe peut lui ouvrir',
  'ecran.regles-des-types-de-partenaires.pieces-deposables': 'Catégories où ses dépôts peuvent être versés',
  'ecran.regles-des-types-de-partenaires.aucune-categorie': 'Aucune catégorie de pièces active dans l’établissement.',
  'ecran.regles-des-types-de-partenaires.conditions': 'Conditions d’accès',
  'ecran.regles-des-types-de-partenaires.duree': 'Durée maximale d’un mandat (jours)',
  'ecran.regles-des-types-de-partenaires.duree.sans-limite': 'Aucune durée maximale',
  'ecran.regles-des-types-de-partenaires.comptes': 'Nombre maximal de comptes par partenaire',
  'ecran.regles-des-types-de-partenaires.comptes.sans-limite': 'Aucun nombre maximal',
  'ecran.regles-des-types-de-partenaires.second-facteur': 'Second facteur exigé de chaque compte',
  'ecran.regles-des-types-de-partenaires.second-facteur.application-d-authentification':
    'Application d’authentification (code à six chiffres)',
  'ecran.regles-des-types-de-partenaires.second-facteur.obligatoire':
    'Obligatoire pour tout compte de partenaire : il se règle par type, il ne s’écarte pas. Un compte sans second facteur l’active à sa connexion.',
  'ecran.regles-des-types-de-partenaires.approbation':
    'Les services déclarés attendent la reconnaissance de l’équipe',
  'ecran.regles-des-types-de-partenaires.approbation.precision':
    'Décochée, un service déclaré est reconnu d’office par la règle, et la décision le dit.',
  'ecran.regles-des-types-de-partenaires.plages': 'Plages horaires d’accès (heure de l’établissement)',
  'ecran.regles-des-types-de-partenaires.plages.aucune': 'Aucune plage : le portail n’est ouvert à aucune heure.',
  'ecran.regles-des-types-de-partenaires.plage': 'Plage {{rang}}',
  'ecran.regles-des-types-de-partenaires.plage.debut': 'Première minute',
  'ecran.regles-des-types-de-partenaires.plage.fin': 'Dernière minute',
  'ecran.regles-des-types-de-partenaires.plage.retirer': 'Retirer la plage {{rang}}',
  'ecran.regles-des-types-de-partenaires.plage.ajouter': 'Ajouter une plage',
  'ecran.regles-des-types-de-partenaires.jour.monday': 'Lundi',
  'ecran.regles-des-types-de-partenaires.jour.tuesday': 'Mardi',
  'ecran.regles-des-types-de-partenaires.jour.wednesday': 'Mercredi',
  'ecran.regles-des-types-de-partenaires.jour.thursday': 'Jeudi',
  'ecran.regles-des-types-de-partenaires.jour.friday': 'Vendredi',
  'ecran.regles-des-types-de-partenaires.jour.saturday': 'Samedi',
  'ecran.regles-des-types-de-partenaires.jour.sunday': 'Dimanche',
  'ecran.regles-des-types-de-partenaires.motif': 'Motif du changement',
  'ecran.regles-des-types-de-partenaires.motif.precision':
    'Inscrit avec la version : l’entente, la décision ou la demande qui justifie ces règles.',
  'ecran.regles-des-types-de-partenaires.publier': 'Publier la version {{numero}}',
  'ecran.regles-des-types-de-partenaires.publiee': 'Règles publiées',
  'ecran.regles-des-types-de-partenaires.publiee.detail': 'Version {{numero}} des règles de {{type}}.',
  'ecran.regles-des-types-de-partenaires.historique': 'Versions publiées',
  'ecran.regles-des-types-de-partenaires.historique.voir': 'Voir les versions publiées de {{type}}',
  'ecran.regles-des-types-de-partenaires.historique.version': 'Version {{numero}} — {{par}}, {{le}}',
  'ecran.regles-des-types-de-partenaires.historique.ouvre': 'Ouvre : {{fonctions}}',
  'ecran.regles-des-types-de-partenaires.historique.rien': 'Ouvre : aucune fonction',
  'ecran.regles-des-types-de-partenaires.historique.aucune': 'Aucune version publiée.',
  'ecran.regles-des-types-de-partenaires.chargement': 'Chargement…',
  'ecran.regles-des-types-de-partenaires.illisible': 'Les règles par type n’ont pas pu être lues.',
} as const;
