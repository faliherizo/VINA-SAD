/**
 * Libellés de `facturation-des-usagers.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_FACTURATION_DES_USAGERS = {
  'ecran.facturation-des-usagers.titre': 'Facturation des usagers',
  'ecran.facturation-des-usagers.precision':
    'Les relevés mensuels de votre établissement : usagers facturables au court et au long terme, montant, cumul contre le volume du bordereau, et le détail sous pseudonyme.',
  'ecran.facturation-des-usagers.mois': 'Mois du relevé',
  'ecran.facturation-des-usagers.afficher': 'Afficher le relevé',
  'ecran.facturation-des-usagers.chargement': 'Chargement du relevé…',
  'ecran.facturation-des-usagers.indisponible':
    'Relevé indisponible pour ce mois : aucun contrat, aucune grille de prix, ou un mois hors du contrat.',
  'ecran.facturation-des-usagers.exporter': 'Exporter le relevé',
  'ecran.facturation-des-usagers.exporter-en': 'Exporter en {{format}}',
  'ecran.facturation-des-usagers.exporte': 'Relevé exporté',
  'ecran.facturation-des-usagers.exporte-detail': 'Le fichier {{nom}} est enregistré.',
  'ecran.facturation-des-usagers.detail': 'Détail sous pseudonyme',
  'ecran.facturation-des-usagers.detail-precision':
    'Chaque usager facturable apparaît une fois, sous un pseudonyme propre à votre établissement : il ne se relie à aucun dossier hors de la plateforme.',
  'ecran.facturation-des-usagers.legende-detail': 'Usagers facturables du mois, sous pseudonyme',
  'ecran.facturation-des-usagers.pseudonyme': 'Pseudonyme',
  'ecran.facturation-des-usagers.type': 'Type facturé',
  'ecran.facturation-des-usagers.court-terme': 'Court terme',
  'ecran.facturation-des-usagers.long-terme': 'Long terme',
  'ecran.facturation-des-usagers.bascule': 'Passé au long terme ce mois',
  'ecran.facturation-des-usagers.oui': 'Oui',
  'ecran.facturation-des-usagers.non': 'Non',
  'ecran.facturation-des-usagers.usagers': 'Usagers facturables',
  'ecran.facturation-des-usagers.aucun-usager': 'Aucun usager facturable ce mois.',
  'ecran.facturation-des-usagers.historique': 'Mois clos',
  'ecran.facturation-des-usagers.legende-historique': 'Mois clos de l’établissement, du plus récent au plus ancien',
  'ecran.facturation-des-usagers.mois-clos': 'Mois',
  'ecran.facturation-des-usagers.facturables-court-terme': 'Court terme',
  'ecran.facturation-des-usagers.facturables-long-terme': 'Long terme',
  'ecran.facturation-des-usagers.montant-net': 'Montant net',
  'ecran.facturation-des-usagers.clos-le': 'Clos le',
  'ecran.facturation-des-usagers.ouvrir': 'Ouvrir',
  'ecran.facturation-des-usagers.ouvrir-le-mois': 'Ouvrir le relevé de {{mois}}',
  'ecran.facturation-des-usagers.montant': '{{montant}} $',
  'ecran.facturation-des-usagers.aucun-mois-clos': 'Aucun mois clos pour l’instant.',
} as const;
