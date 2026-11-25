/**
 * Libellés de `destructions.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_DESTRUCTIONS = {
  'ecran.destructions.destruction-des-renseignements': 'Destruction des renseignements',
  'ecran.destructions.les-instructions-de-destruction-donnees':
    'Les instructions de destruction données pour l’organisme, leur exécution par le fournisseur, et le compte rendu ou l’attestation qui en font foi (Contrat 10.23.06).',
  'ecran.destructions.instructions-de-l-organisme': 'Instructions de l’organisme',
  'ecran.destructions.pour-demander-la-destruction':
    'Pour demander la destruction des renseignements d’un usager, adressez l’instruction au fournisseur : il la consigne avec votre nom, l’exécute dans le délai fixé, et le journal d’effacement est conservé au moins 3 ans. Le document téléchargé dit exactement ce qui a été effacé, ce qui a été conservé et pourquoi, et ce que le traitement ne couvre pas.',
  'ecran.destructions.instruction-de-du-echeance-le-consignee':
    'Instruction de {{donneePar}} du {{recueLe}}; échéance le {{echeance}}; consignée par {{consigneePar}} le {{consigneeA}}.',
  'ecran.destructions.telecharger-le-document-pdf': 'Télécharger le document (PDF)',
  'ecran.destructions.aucune-instruction-de-destruction': 'Aucune instruction de destruction.',
  'ecran.destructions.document-telecharge': 'Document téléchargé : {{nom}}.',
} as const;
