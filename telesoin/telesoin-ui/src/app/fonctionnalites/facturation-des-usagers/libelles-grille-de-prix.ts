/**
 * Libellés de `grille-de-prix.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_GRILLE_DE_PRIX = {
  'ecran.grille-de-prix.titre': 'Grille de prix du contrat',
  'ecran.grille-de-prix.precision':
    'Les coûts unitaires annuels du bordereau signé, par item et par année du contrat. Chaque saisie crée une nouvelle version : les mois clos gardent la version qui les a calculés.',
  'ecran.grille-de-prix.aucune-grille':
    'Aucune grille saisie : les relevés de cet établissement ne portent pas de montant tant que les prix du contrat signé ne sont pas saisis.',
  'ecran.grille-de-prix.en-vigueur': 'Version {{version}} en vigueur, saisie le {{saisieLe}} par {{saisiePar}}',
  'ecran.grille-de-prix.versions': 'Versions de la grille',
  'ecran.grille-de-prix.legende-versions': 'Versions de la grille de prix, de la plus récente à la plus ancienne',
  'ecran.grille-de-prix.version': 'Version',
  'ecran.grille-de-prix.modele': 'Modèle de licence',
  'ecran.grille-de-prix.modele-usagers': 'Par usager (items 11 et 12)',
  'ecran.grille-de-prix.modele-utilisateurs': 'Par utilisateur (items 5 à 10)',
  'ecran.grille-de-prix.seuil': 'Seuil d’alerte (% du volume)',
  'ecran.grille-de-prix.nombre-de-prix': 'Prix saisis',
  'ecran.grille-de-prix.saisie-le': 'Saisie le',
  'ecran.grille-de-prix.saisie-par': 'Saisie par',
  'ecran.grille-de-prix.saisir': 'Saisir une nouvelle version',
  'ecran.grille-de-prix.prix': 'Prix du bordereau',
  'ecran.grille-de-prix.prix-n': 'Prix {{rang}}',
  'ecran.grille-de-prix.item': 'Item du bordereau',
  'ecran.grille-de-prix.item-n': 'Item {{item}}',
  'ecran.grille-de-prix.annee': 'Année du contrat',
  'ecran.grille-de-prix.cout': 'Coût unitaire annuel ($)',
  'ecran.grille-de-prix.aide-cout': 'Le montant du bordereau signé, en dollars, point décimal : 1250.00.',
  'ecran.grille-de-prix.volume': 'Volume annuel (facultatif)',
  'ecran.grille-de-prix.retirer': 'Retirer',
  'ecran.grille-de-prix.retirer-le-prix': 'Retirer le prix {{rang}}',
  'ecran.grille-de-prix.ajouter-une-annee': 'Ajouter l’année {{annee}}',
  'ecran.grille-de-prix.aucun-prix': 'Aucun prix : ajoutez une année du contrat.',
  'ecran.grille-de-prix.enregistrer': 'Enregistrer la version',
  'ecran.grille-de-prix.enregistree': 'Grille enregistrée',
  'ecran.grille-de-prix.enregistree-detail': 'La version {{version}} de la grille est en vigueur.',
  'ecran.grille-de-prix.chargement': 'Chargement de la grille…',
  'ecran.grille-de-prix.indisponible': 'Grille indisponible.',
} as const;
