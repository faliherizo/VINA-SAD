/**
 * Libellés de `avancement-de-la-signature.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_AVANCEMENT_DE_LA_SIGNATURE = {
  'ecran.avancement-de-la-signature.version': 'Signature de la version {{numero}} : {{avancement}}',
  'ecran.avancement-de-la-signature.etape-attendue':
    'Étape {{rang}} sur {{total}} : {{nature}}, attendue de « {{groupe}} » ({{obtenues}} sur {{requises}})',
  'ecran.avancement-de-la-signature.signature-attendue': "Étape 1 sur {{total}} : signature de l'auteur, attendue",
  'ecran.avancement-de-la-signature.circuit-complet': 'Signé, circuit complet ({{total}} étapes sur {{total}})',
  'ecran.avancement-de-la-signature.circuit-interrompu':
    'Circuit interrompu : une version plus récente le remplace',
  'ecran.avancement-de-la-signature.cosignature': 'cosignature',
  'ecran.avancement-de-la-signature.approbation': 'approbation',
  'ecran.avancement-de-la-signature.non-lu': "l'état de signature n'a pas pu être lu",
  'ecran.avancement-de-la-signature.en-lecture': 'lecture en cours…',
} as const;
