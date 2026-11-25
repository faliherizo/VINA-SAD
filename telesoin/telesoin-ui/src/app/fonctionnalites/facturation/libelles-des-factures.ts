/**
 * Libellés de l’écran des factures passés aux clés (ADR-0108) : le format en vigueur (ADR-0110).
 * La valeur ici est la valeur livrée; le reste de l’écran suivra, sous le plafond.
 */
export const LIBELLES_DES_FACTURES_DES_PRESTATAIRES = {
  'ecran.factures-des-prestataires.fichier': 'Fichier de la facture',
  'ecran.factures-des-prestataires.fichier.format-livre': 'Format en vigueur : {{nom}} (livré), une ligne d’en-tête « nam;date;service;quantite;montant ».',
  'ecran.factures-des-prestataires.fichier.format': 'Format en vigueur : {{nom}}, version {{version}}.',
  'ecran.factures-des-prestataires.fichier.trop-gros': 'Ce fichier dépasse 2 Mio.',
} as const;
