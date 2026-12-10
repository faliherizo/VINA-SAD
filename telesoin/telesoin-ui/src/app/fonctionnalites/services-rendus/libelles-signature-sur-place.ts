/**
 * Libellés de la signature de l'usager, ou de son représentant légal, sur place dans une session VinaSign (critère
 * 7.6, ADR-0209), par clé du fichier de référence `i18n/interface_fr.properties` (critère 1.2, ADR-0108). La valeur
 * ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_SIGNATURE_SUR_PLACE = {
  'ecran.signature-sur-place.moyen': 'Signer sur place dans une session VinaSign',
  'ecran.signature-sur-place.avis':
    'À « Confirmer », la fenêtre de VinaSign s’ouvre sur cet appareil : la personne y signe le récapitulatif ci-dessus. VinaSign reçoit le nom de qui signe et l’empreinte du récapitulatif, jamais son texte.',
  'ecran.signature-sur-place.au-nom-de': 'Le représentant légal signe au nom de l’usager, {{usager}}.',
  'ecran.signature-sur-place.titre': 'Signature sur place avec VinaSign',
  'ecran.signature-sur-place.consigne':
    'Remettez l’appareil à {{signataire}}. La personne signe dans la fenêtre de VinaSign ci-dessous.',
  'ecran.signature-sur-place.iframe': 'Signature sur place dans VinaSign',
  'ecran.signature-sur-place.signee': 'Signature reçue de VinaSign : confirmation du service en cours.',
  'ecran.signature-sur-place.refusee': 'La personne a refusé de signer : rien n’est confirmé. Fermez la fenêtre.',
  'ecran.signature-sur-place.erreur':
    'La signature dans VinaSign n’a pas abouti : rien n’est confirmé. Fermez la fenêtre et réessayez, ou faites tracer la signature.',
  'ecran.signature-sur-place.adresse-refusee':
    'La session de signature ne vient pas de l’adresse de VinaSign configurée : elle n’est pas affichée.',
  'ecran.signature-sur-place.abandonnee': 'Signature sur place abandonnée : rien n’est confirmé.',
  'ecran.signature-sur-place.moyen-de-la-preuve': 'sur place dans VinaSign',
  'ecran.signature-sur-place.preuve': 'Signé sur place dans une session VinaSign (enveloppe {{enveloppe}}).',
} as const;

export type CleDeLaSignatureSurPlace = keyof typeof LIBELLES_SIGNATURE_SUR_PLACE;
