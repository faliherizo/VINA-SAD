/**
 * Libellés de `service-conservation.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SERVICE_CONSERVATION = {
  'ecran.service-conservation.categorie-documentaire-la-plateforme':
    'Catégorie documentaire : la plateforme n’en épure rien.',
  'ecran.service-conservation.aucune-categorie-de-piece-jointe':
    'Aucune catégorie de pièce jointe n’est désignée (attribut du référentiel) : rien n’est épuré.',
  'ecran.service-conservation.duree-a-fixer-par-l-etablissement-rien':
    'Durée à fixer par l’établissement : rien n’est détruit tant qu’elle ne l’est pas.',
  'ecran.service-conservation.conservation-permanente-rien-n-est-detruit':
    'Conservation permanente : rien n’est détruit.',
  'ecran.service-conservation.pieces-epurables-apres-leur-depot':
    'Pièces « {{categorieDePiece}} » épurables {{dureeEnClair}} après leur dépôt, sur approbation seulement; le reste du dossier n’est pas touché.',
  'ecran.service-conservation.archive-apres-sur-approbation-seulement':
    'Archivé {{dureeEnClair}} après {{pointDeDepartEnClair}}, sur approbation seulement : le dossier est scellé dans un paquet d’archive et passe en lecture seule, sans être détruit.',
  'ecran.service-conservation.epurable-apres-sur-approbation-seulement':
    'Épurable {{dureeEnClair}} après {{pointDeDepartEnClair}}, sur approbation seulement.',
  'ecran.service-conservation.archive': '{{archives}} archivé(s),',
  'ecran.service-conservation.detruit-s-epargne-s-echec':
    '{{detruits}} détruit(s), {{archives}}{{epargnes}} épargné(s), {{echecs}} échec(s)',
} as const;
