/**
 * Libellés de l'accueil, par clé du fichier de référence `i18n/interface_fr.properties` (critère 1.2,
 * ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les libellés
 * effectifs.
 */
export const LIBELLES_DE_L_ACCUEIL = {
  'ecran.accueil.titre': 'Bonjour',
  'ecran.accueil.aucun-espace': 'Aucun espace ne vous est ouvert',
  'ecran.accueil.aucun-espace.precision':
    "Votre compte n'a pas encore reçu d'habilitation. Adressez-vous à la personne qui vous a inscrit : c'est elle qui peut vous en accorder une.",
  'ecran.accueil.espaces': 'Vos espaces',
  'ecran.accueil.non-identifie': 'Vous n’êtes pas identifié.',
  'ecran.accueil.un-espace': '{{nom}} — {{description}}',
  'ecran.accueil.plusieurs-espaces': '{{nom}}, voici ce qui vous est ouvert.',
  'ecran.accueil.espace.ma-journee.titre': 'Ma journée',
  'ecran.accueil.espace.ma-journee.description': 'Les alertes à traiter, les tâches du jour et la cohorte suivie.',
  'ecran.accueil.espace.pilotage.titre': 'Pilotage clinique',
  'ecran.accueil.espace.pilotage.description': 'Protocoles, questionnaires, contenu éducatif et rapports.',
  'ecran.accueil.espace.inscription.titre': 'Inscription au suivi',
  'ecran.accueil.espace.inscription.description':
    'Inscrire une personne à la main, rapatrier son identité du dossier clinique, ou importer un fichier.',
  'ecran.accueil.espace.parc.titre': "Parc d'appareils",
  'ecran.accueil.espace.parc.description': 'Inventaire, attribution, récupération et désinfection.',
  'ecran.accueil.espace.objets-connectes.titre': 'Objets connectés',
  'ecran.accueil.espace.objets-connectes.description': 'Modèles pris en charge, appairages et diagnostic des trames.',
  'ecran.accueil.espace.extraction.titre': 'Extraction des données',
  'ecran.accueil.espace.extraction.description': "Jeux de données d'évaluation et dictionnaire.",
  'ecran.accueil.espace.administration.titre': "Administration de l'établissement",
  'ecran.accueil.espace.administration.description': "Comptes, rôles, paramètres et réglages de l'établissement, sans accès aux dossiers.",
  'ecran.accueil.espace.exploitation.titre': 'Exploitation de la plateforme',
  'ecran.accueil.espace.exploitation.description':
    'Établissements, modules, incidents et maintenance de la plateforme, sans aucune donnée de santé.',
  'ecran.accueil.espace.mon-suivi.titre': 'Mon suivi',
  'ecran.accueil.espace.mon-suivi.description':
    'Vos mesures à prendre, vos fiches, vos messages, et un assistant qui répond à vos questions ou les transmet à votre équipe.',
  'ecran.accueil.espace.mes-acces.titre': 'Les personnes que j’accompagne',
  'ecran.accueil.espace.mes-acces.description': 'Ce que vous pouvez consulter, et pour qui vous pouvez transmettre.',
  'ecran.accueil.espace.portail-partenaire.titre': 'Portail partenaire',
  'ecran.accueil.espace.portail-partenaire.description':
    'Les demandes que l’établissement vous oriente, vos mandats, vos échanges et vos avis.',
} as const;

export type CleDeLAccueil = keyof typeof LIBELLES_DE_L_ACCUEIL;
