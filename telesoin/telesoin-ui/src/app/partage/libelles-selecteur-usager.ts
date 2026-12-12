/**
 * Libellés de `selecteur-usager.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SELECTEUR_USAGER = {
  'ecran.selecteur-usager.jour-s-de-suivi':
    '{{codeProtocole}} · {{libelleEtat}} · {{joursDeSuivi}} jour(s) de suivi',
  'ecran.selecteur-usager.changer': 'Changer',
  'ecran.selecteur-usager.usager': 'Usager',
  'ecran.selecteur-usager.cherchez-parmi-les-usagers-que-vous-suivez':
    'Cherchez parmi les usagers que vous suivez, puis choisissez-en un dans la liste.',
  'ecran.selecteur-usager.jour': '{{codeProtocole}} · {{libelleEtat}} · {{joursDeSuivi}} jour(s)',
} as const;
