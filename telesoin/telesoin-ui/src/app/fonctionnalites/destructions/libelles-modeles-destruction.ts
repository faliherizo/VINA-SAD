/**
 * Libellés de `modeles-destruction.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_MODELES_DESTRUCTION = {
  'ecran.modeles-destruction.usager-en-cours-de-contrat-10-23-06':
    'Usager {{usager}} (en cours de contrat, 10.23.06 a)',
  'ecran.modeles-destruction.piece-s-jointe-s-de-l-usager-et-elles-seules':
    '{{pieces}} pièce(s) jointe(s) de l’usager {{usager}}, et elles seules (épuration selon le calendrier de conservation, 16.19)',
  'ecran.modeles-destruction.tout-l-etablissement-fin-du-contrat-10-23-06-b':
    'Tout l’établissement (fin du contrat, 10.23.06 b)',
  'ecran.modeles-destruction.a-executer-echeance-aujourd-hui': 'À exécuter — échéance aujourd’hui',
  'ecran.modeles-destruction.a-executer-jour-s-restant': 'À exécuter — {{joursRestants}} jour(s) restant(s)',
  'ecran.modeles-destruction.echeance-depassee-de-jour': 'Échéance dépassée de {{joursRestants}} jour(s)',
  'ecran.modeles-destruction.executee-dans-le-delai': 'Exécutée dans le délai',
  'ecran.modeles-destruction.executee-hors-delai': 'Exécutée hors délai',
} as const;
