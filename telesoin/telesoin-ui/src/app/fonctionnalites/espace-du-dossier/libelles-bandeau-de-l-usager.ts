/**
 * Libellés de `bandeau-de-l-usager.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_BANDEAU_DE_L_USAGER = {
  'ecran.bandeau-de-l-usager.identite-et-consignes': 'Identité et consignes',
  'ecran.bandeau-de-l-usager.chargement': "Chargement de l'identité de l'usager…",
  'ecran.bandeau-de-l-usager.fiche-indisponible': 'Fiche indisponible',
  'ecran.bandeau-de-l-usager.fiche-indisponible-precision':
    "L'identité de cet usager ne peut pas être lue : la fiche est introuvable ou hors de votre portée.",
  'ecran.bandeau-de-l-usager.revenir-aux-usagers': 'Revenir aux usagers',
  'ecran.bandeau-de-l-usager.age': '{{age}} ans',
  'ecran.bandeau-de-l-usager.nam': 'NAM {{nam}}',
  'ecran.bandeau-de-l-usager.nam-masque': 'Numéro d’assurance maladie masqué, se terminant par {{fin}}',
  'ecran.bandeau-de-l-usager.allergie': 'Allergie : {{substance}} ({{criticite}})',
  'ecran.bandeau-de-l-usager.actions': 'Actions sur le dossier',
  'ecran.bandeau-de-l-usager.nouvelle-note': 'Nouvelle note',
  'ecran.bandeau-de-l-usager.planifier': 'Planifier',
} as const;
