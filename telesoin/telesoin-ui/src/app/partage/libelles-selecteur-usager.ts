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
  'ecran.selecteur-usager.recherche': 'Recherche…',
  'ecran.selecteur-usager.au-moins-trois-caracteres': 'Saisissez au moins 3 caractères du nom ou du numéro.',
  'ecran.selecteur-usager.aucun-usager-suivi-ne-correspond': 'Aucun usager suivi ne correspond à « {{terme}} ».',
  'ecran.selecteur-usager.usagers-trouves': 'Usagers trouvés',
  'ecran.selecteur-usager.jour': '{{codeProtocole}} · {{libelleEtat}} · {{joursDeSuivi}} jour(s)',
} as const;
