/**
 * Libellés de `grille-tarifaire.ts`, par clé du fichier de référence `i18n/interface_fr.properties` (critère 1.2,
 * ADR-0108).
 */
export const LIBELLES_GRILLE_TARIFAIRE = {
  'ecran.grille-tarifaire.titre':
    'Importer une grille tarifaire',
  'ecran.grille-tarifaire.aide':
    'Fichier CSV : reference;service;unite;prix;du;au — la référence de l’entente, le code du service, HEURE ou VISITE, le prix en dollars, la période (AAAA-MM-JJ, fin facultative). Essayez-le à blanc avant de le mettre en vigueur.',
  'ecran.grille-tarifaire.fichier':
    'Fichier de la grille',
  'ecran.grille-tarifaire.essayer':
    'Essayer à blanc',
  'ecran.grille-tarifaire.resultat':
    '{{acceptees}} ligne(s) acceptée(s), {{refusees}} refusée(s).',
  'ecran.grille-tarifaire.ligne-refusee':
    'Ligne {{ligne}} : {{motif}}',
  'ecran.grille-tarifaire.motif':
    'Motif de la mise en vigueur',
  'ecran.grille-tarifaire.mettre-en-vigueur':
    'Mettre en vigueur',
  'ecran.grille-tarifaire.versions':
    'Versions en vigueur',
  'ecran.grille-tarifaire.version':
    'Version {{numero}} : {{tarifs}} tarif(s), par {{par}} le {{le}} — {{motif}}',
  'ecran.grille-tarifaire.en-vigueur':
    'Grille mise en vigueur',
  'ecran.grille-tarifaire.version-numero':
    'Version {{numero}}.',
} as const;
