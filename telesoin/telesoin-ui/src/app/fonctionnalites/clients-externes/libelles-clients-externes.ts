/**
 * Libellés de `clients-externes.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_CLIENTS_EXTERNES = {
  'ecran.clients-externes.clients-de-l-api-externe': 'Clients de l’API externe',
  'ecran.clients-externes.les-systemes-de-vos-partenaires-qui-echangent':
    'Les systèmes de vos partenaires qui échangent avec la plateforme sans passer par le portail : chacun présente un jeton de l’émetteur, agit sous un compte de service rattaché à son partenaire, et n’ouvre que les scopes que vous lui accordez.',
  'ecran.clients-externes.emetteur-de-jetons-exige': 'Émetteur de jetons exigé :',
  'ecran.clients-externes.audience': '— audience',
  'ecran.clients-externes.declarez-chaque-client-chez-cet-emetteur-avant':
    '. Déclarez chaque client chez cet émetteur avant de l’enregistrer ici.',
  'ecran.clients-externes.aucun-emetteur-de-jetons-n-est-configure-l-api':
    'Aucun émetteur de jetons n’est configuré : l’API externe refuse tout appel. Les clients enregistrés ici ne pourront appeler qu’une fois l’émetteur de l’organisme branché.',
  'ecran.clients-externes.enregistrer-un-client': 'Enregistrer un client',
  'ecran.clients-externes.identifiant-du-client-chez-l-emetteur': 'Identifiant du client chez l’émetteur',
  'ecran.clients-externes.le-client-id-que-l-emetteur-inscrit':
    'Le « client_id » que l’émetteur inscrit dans le jeton.',
  'ecran.clients-externes.compte-de-service': 'Compte de service',
  'ecran.clients-externes.un-compte-de-l-etablissement-au-seul-role':
    'Un compte de l’établissement au seul rôle partenaire, rattaché au partenaire dans le répertoire.',
  'ecran.clients-externes.scopes-accordes': 'Scopes accordés',
  'ecran.clients-externes.exiger-que-chaque-jeton-soit-lie-au-certificat':
    'Exiger que chaque jeton soit lié au certificat client (TLS mutuel, RFC 8705)',
  'ecran.clients-externes.enregistrer-le-client': 'Enregistrer le client',
  'ecran.clients-externes.clients-enregistres': 'Clients enregistrés',
  'ecran.clients-externes.actif': 'Actif',
  'ecran.clients-externes.revoque': 'Révoqué',
  'ecran.clients-externes.liaison-au-certificat': 'Liaison au certificat',
  'ecran.clients-externes.exigee': 'Exigée',
  'ecran.clients-externes.non-exigee': 'Non exigée',
  'ecran.clients-externes.enregistre': 'Enregistré',
  'ecran.clients-externes.motif-de-la-revocation': 'Motif de la révocation',
  'ecran.clients-externes.les-jetons-de-ce-client-seront-refuses':
    'Les jetons de ce client seront refusés aussitôt, même encore valides chez l’émetteur. La révocation ne se défait pas.',
  'ecran.clients-externes.confirmer-la-revocation': 'Confirmer la révocation',
  'ecran.clients-externes.annuler': 'Annuler',
  'ecran.clients-externes.revoquer': 'Révoquer',
  'ecran.clients-externes.chargement': 'Chargement…',
  'ecran.clients-externes.les-clients-n-ont-pas-pu-etre-lus': 'Les clients n’ont pas pu être lus.',
  'ecran.clients-externes.aucun-client-enregistre-l-api-externe-n-admet':
    'Aucun client enregistré : l’API externe n’admet encore aucun système de cet établissement.',
  'ecran.clients-externes.clients-enregistres-2': '{{nombre}} clients enregistrés.',
  'ecran.clients-externes.client-enregistre': '{{nombre}} client enregistré.',
  'ecran.clients-externes.client-enregistre-2': 'Client enregistré',
  'ecran.clients-externes.peut-appeler-l-api-externe': '{{identifiantDeClient}} peut appeler l’API externe.',
  'ecran.clients-externes.client-revoque': 'Client révoqué',
  'ecran.clients-externes.les-jetons-de-sont-desormais-refuses':
    'Les jetons de {{identifiantDeClient}} sont désormais refusés.',
} as const;
