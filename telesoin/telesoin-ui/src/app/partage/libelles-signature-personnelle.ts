/**
 * Libellés de la signature personnelle chez VinaSign (critère 4.8, ADR-0126), par clé du fichier de référence
 * `i18n/interface_fr.properties` : chacun peut être renommé par l'établissement (ADR-0087). La valeur ici est la
 * valeur livrée, montrée tant que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_SIGNATURE_PERSONNELLE = {
  'signature.personnelle.titre': 'Signer avec VinaSign',
  'signature.personnelle.consigne':
    'Signez dans la fenêtre de VinaSign ci-dessous. Seule l’empreinte du document lui est transmise.',
  'signature.personnelle.iframe': 'Signature du document dans VinaSign',
  'signature.personnelle.conclusion': 'Signature reçue de VinaSign : consignation en cours…',
  'signature.personnelle.refusee': 'Vous avez refusé de signer dans VinaSign : aucun acte n’est consigné.',
  'signature.personnelle.erreur':
    'La signature dans VinaSign n’a pas abouti : aucun acte n’est consigné. Fermez cette fenêtre et réessayez.',
  'signature.personnelle.adresse-refusee':
    'La session de signature ne provient pas de l’adresse de VinaSign configurée : elle n’est pas affichée.',
  'signature.personnelle.exigee': 'Cet établissement exige la signature personnelle dans VinaSign (niveau {{niveau}}).',
  'signature.personnelle.a-consigner':
    'Votre signature dans VinaSign est faite, mais pas encore consignée dans Télésoin.',
  'signature.personnelle.consigner': 'Consigner ma signature VinaSign',
  'signature.personnelle.preuve':
    'signé en personne dans {{fournisseur}} le {{signeeLe}} (enveloppe {{enveloppe}}, niveau {{niveau}}, authentification {{methodes}} attestée le {{authentifieeA}})',
} as const;

export type CleDeLaSignaturePersonnelle = keyof typeof LIBELLES_SIGNATURE_PERSONNELLE;
