/**
 * Libellés de la coquille — en-tête, évitement, messages —, par clé du fichier de référence
 * `i18n/interface_fr.properties` (critère 1.2, ADR-0087, ADR-0108). La valeur ici est la valeur livrée,
 * montrée tant que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_DE_LA_COQUILLE = {
  'coquille.evitement': 'Aller au contenu principal',
  'coquille.marque.sigle': 'VT',
  'coquille.marque.nom': 'VINA TÉLÉSOIN',
  'coquille.marque.precision': 'Soins virtuels et télésurveillance',
  'coquille.navigation.principale': 'Navigation principale',
  'coquille.navigation.accueil': 'Accueil',
  'coquille.theme.clair': 'Thème clair',
  'coquille.theme.sombre': 'Thème sombre',
  'coquille.theme.systeme': 'Thème système',
  'coquille.theme.changer': 'Thème : {{theme}}. Changer de thème.',
  'coquille.aide': "Mode d'emploi",
  'coquille.aide.ecran': "Mode d'emploi de cet écran",
  'coquille.messagerie': 'Messages',
  'coquille.messagerie.aucun': 'Messagerie : aucun message non lu.',
  'coquille.messagerie.un': 'Messagerie : 1 message non lu.',
  'coquille.messagerie.plusieurs': 'Messagerie : {{nombre}} messages non lus.',
  'coquille.messages.region': 'Messages',
  'coquille.message.ouvrir': 'Ouvrir',
  'coquille.message.fermer': 'Fermer le message',
  'coquille.environnement.developpement': 'développement',
  'coquille.environnement.recette': 'recette',
  'coquille.environnement.formation': 'formation',
  'coquille.environnement.production': 'production',
} as const;
