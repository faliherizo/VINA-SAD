/**
 * Libellés de `rapports.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_RAPPORTS = {
  'ecran.rapports.rapports': 'Rapports',
  'ecran.rapports.agregations-des-memes-faits-que-l-extraction':
    "Agrégations des mêmes faits que l'extraction d'évaluation — les chiffres ne peuvent pas diverger.",
  'ecran.rapports.periode-du-rapport': 'Période du rapport',
  'ecran.rapports.rapports-offerts': 'Rapports offerts',
  'ecran.rapports.catalogue-indisponible': 'Catalogue indisponible',
  'ecran.rapports.aucun-rapport-n-a-pu-etre-charge': "Aucun rapport n'a pu être chargé.",
  'ecran.rapports.vues-enregistrees': 'Vues enregistrées',
  'ecran.rapports.jours-filtre':
    '{{titreRapport}} · {{periodeJours}} jours · {{filtres}} filtre(s) · {{partageEnClair}}',
  'ecran.rapports.ouvrir-la-vue': 'Ouvrir la vue {{vue}}',
  'ecran.rapports.ouvrir': 'Ouvrir',
  'ecran.rapports.supprimer-la-vue': 'Supprimer la vue {{vue}}',
  'ecran.rapports.supprimer': 'Supprimer',
  'ecran.rapports.aucune-vue-enregistree-affichez-un-rapport':
    'Aucune vue enregistrée. Affichez un rapport, puis enregistrez-le sous un nom.',
  'ecran.rapports.resultat-du-rapport': 'Résultat du rapport',
  'ecran.rapports.du-au-produit': 'Du {{debut}} au {{fin}} · produit le {{produitA}}',
  'ecran.rapports.exporter-en-csv': 'Exporter en CSV',
  'ecran.rapports.rapport-tel-qu-affiche': "— rapport {{rapport}}, tel qu'affiché",
  'ecran.rapports.filtrer-le-rapport': 'Filtrer le rapport',
  'ecran.rapports.colonne': 'Colonne',
  'ecran.rapports.comparaison': 'Comparaison',
  'ecran.rapports.valeur': 'Valeur',
  'ecran.rapports.ajouter-le-filtre': 'Ajouter le filtre',
  'ecran.rapports.filtres-appliques': 'Filtres appliqués',
  'ecran.rapports.retirer-le-filtre': 'Retirer le filtre : {{colonne}} {{enClair}} {{valeur}}',
  'ecran.rapports.aucune-ligne-ne-correspond-aux-filtres-retirez':
    'Aucune ligne ne correspond aux filtres. Retirez un filtre pour élargir le rapport.',
  'ecran.rapports.aucune-donnee-sur-cette-periode-ce-n-est-pas':
    "Aucune donnée sur cette période. Ce n'est pas un résultat nul : c'est l'absence de résultat, et il vaut mieux le dire que d'afficher des zéros.",
  'ecran.rapports.tableau': 'Tableau : {{rapport}}',
  'ecran.rapports.lignes-les-en-tetes-de-colonne-trient':
    '{{rapport}} — {{lignes}} lignes. Les en-têtes de colonne trient le tableau.',
  'ecran.rapports.detail': 'Détail',
  'ecran.rapports.voir-le-detail': 'Voir le détail : {{designation}}',
  'ecran.rapports.que-compte-chaque-colonne': 'Que compte chaque colonne ?',
  'ecran.rapports.enregistrer-cette-vue': 'Enregistrer cette vue',
  'ecran.rapports.le-rapport-la-periode-les-filtres-et-le-tri':
    'Le rapport, la période, les filtres et le tri; jamais les chiffres, recalculés à chaque ouverture.',
  'ecran.rapports.nom-de-la-vue': 'Nom de la vue',
  'ecran.rapports.partager': 'Partager avec',
  'ecran.rapports.personne-d-autre': "Personne d'autre",
  'ecran.rapports.l-equipe': "L'équipe {{equipe}}",
  'ecran.rapports.tout-l-etablissement': "Tout l'établissement",
  'ecran.rapports.detail-2': 'Détail — {{detail}}',
  'ecran.rapports.element': '{{ligneEnClair}} · {{elements}} élément(s)',
  'ecran.rapports.fermer-le-detail': 'Fermer le détail',
  'ecran.rapports.seuls-les-premiers-elements-sont-montres':
    'Seuls les {{elements}} premiers éléments sont montrés : resserrez la période.',
  'ecran.rapports.aucun-element-que-vous-puissiez-consulter':
    'Aucun élément que vous puissiez consulter derrière cette ligne.',
  'ecran.rapports.tableau-du-detail': 'Tableau du détail',
  'ecran.rapports.elements-comptes-par-la-ligne': 'Éléments comptés par la ligne {{ligneEnClair}}',
  'ecran.rapports.aucun-rapport-selectionne': 'Aucun rapport sélectionné',
  'ecran.rapports.choisissez-un-rapport-ci-dessus': 'Choisissez un rapport ci-dessus pour le produire.',
  'ecran.rapports.rapport-trie-par-ordre-decroissant': 'Rapport trié par {{colonne}}, ordre décroissant.',
  'ecran.rapports.rapport-trie-par-ordre-croissant': 'Rapport trié par {{colonne}}, ordre croissant.',
  'ecran.rapports.choisissez-une-colonne-et-saisissez-une-valeur':
    'Choisissez une colonne et saisissez une valeur pour filtrer.',
  'ecran.rapports.filtre-ajoute': 'Filtre ajouté : {{colonne}} {{operateurEnClair}} {{valeur}}.',
  'ecran.rapports.filtre-retire': 'Filtre retiré.',
  'ecran.rapports.donnez-un-nom-a-la-vue-pour-l-enregistrer': 'Donnez un nom à la vue pour l’enregistrer.',
  'ecran.rapports.vue-enregistree': 'Vue « {{vue}} » enregistrée.',
  'ecran.rapports.vue-ouverte': 'Vue « {{vue}} » ouverte.',
  'ecran.rapports.vue-supprimee': 'Vue « {{vue}} » supprimée.',
  'ecran.rapports.detail-ferme': 'Détail fermé.',
  'ecran.rapports.partagee-avec-vous': ' · partagée avec vous',
  'ecran.rapports.equipe': 'équipe {{libelleEquipe}}{{auteur}}',
  'ecran.rapports.tout-l-etablissement-2': "tout l'établissement{{auteur}}",
} as const;
