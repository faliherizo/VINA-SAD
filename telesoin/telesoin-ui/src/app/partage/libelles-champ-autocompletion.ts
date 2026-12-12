/**
 * Libellés de `champ-autocompletion.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_CHAMP_AUTOCOMPLETION = {
  'ecran.champ-autocompletion.au-moins-trois-caracteres':
    'Saisissez au moins 3 caractères pour obtenir des suggestions.',
  'ecran.champ-autocompletion.recherche': 'Recherche…',
  'ecran.champ-autocompletion.aucune-suggestion': 'Aucune suggestion pour « {{saisie}} ».',
  'ecran.champ-autocompletion.suggestions-offertes':
    '{{nombre}} suggestion(s) : flèches pour parcourir, Entrée pour choisir.',
  'ecran.champ-autocompletion.suggestions': 'Suggestions',
  'ecran.champ-autocompletion.erreur': 'La recherche n’a pas abouti. Modifiez la saisie pour réessayer.',
} as const;
