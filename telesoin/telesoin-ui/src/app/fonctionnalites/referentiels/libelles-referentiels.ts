/**
 * Libellés de `referentiels.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_REFERENTIELS = {
  'ecran.referentiels.referentiels': 'Référentiels',
  'ecran.referentiels.les-listes-de-valeurs-proposees':
    "Les listes de valeurs proposées dans les écrans de votre établissement. Une valeur ne se supprime pas : désactivée, elle n'est plus proposée, et les données qui la portent restent lisibles.",
  'ecran.referentiels.types-de-referentiels': 'Types de référentiels',
  'ecran.referentiels.actives': '{{actives}} actives sur {{valeurs}}',
  'ecran.referentiels.chargement': 'Chargement…',
  'ecran.referentiels.aucun-referentiel-pour-vos-modules': 'Aucun référentiel pour vos modules.',
  'ecran.referentiels.exporter-csv': 'Exporter (CSV)',
  'ecran.referentiels.importer-un-fichier-csv': 'Importer un fichier CSV…',
  'ecran.referentiels.ajouter-une-valeur': 'Ajouter une valeur',
  'ecran.referentiels.import-de-applique': 'Import de « {{nomDuFichier}} » — appliqué',
  'ecran.referentiels.import-de-apercu': 'Import de « {{nomDuFichier}} » — aperçu',
  'ecran.referentiels.creee-s-modifiee-s-inchangee-s-refusee':
    '{{compte}} créée(s), {{compte2}} modifiée(s), {{compte3}} inchangée(s), {{compte4}} refusée(s).',
  'ecran.referentiels.rien-n-a-ete-enregistre-corrigez-les-lignes':
    "Rien n'a été enregistré : corrigez les lignes refusées dans le fichier, puis importez-le de nouveau.",
  'ecran.referentiels.rapport-d-import-ligne-par-ligne': "Rapport d'import, ligne par ligne",
  'ecran.referentiels.ligne': 'Ligne',
  'ecran.referentiels.code': 'Code',
  'ecran.referentiels.resultat': 'Résultat',
  'ecran.referentiels.raison': 'Raison',
  'ecran.referentiels.fermer-le-rapport': 'Fermer le rapport',
  'ecran.referentiels.appliquer-l-import': "Appliquer l'import",
  'ecran.referentiels.valeurs-de-dans-l-ordre-propose': "Valeurs de {{type}}, dans l'ordre proposé",
  'ecran.referentiels.libelle': 'Libellé',
  'ecran.referentiels.etat': 'État',
  'ecran.referentiels.actions': 'Actions',
  'ecran.referentiels.active': 'Active',
  'ecran.referentiels.desactivee': 'Désactivée',
  'ecran.referentiels.monter': 'Monter',
  'ecran.referentiels.descendre': 'Descendre',
  'ecran.referentiels.modifier': 'Modifier',
  'ecran.referentiels.desactiver': 'Désactiver',
  'ecran.referentiels.reactiver': 'Réactiver',
  'ecran.referentiels.modifier-une-valeur': 'Modifier une valeur',
  'ecran.referentiels.libelle-francais-obligatoire': 'Libellé français (obligatoire)',
  'ecran.referentiels.libelle-anglais-facultatif': 'Libellé anglais (facultatif)',
  'ecran.referentiels.majuscules-chiffres-tiret-ou-soulignement-il':
    'Majuscules, chiffres, tiret ou soulignement. Il ne changera plus : il sert aux imports, exports et correspondances.',
  'ecran.referentiels.releve': 'Relève de',
  'ecran.referentiels.code-externe-i-clsc-snomed': 'Code externe (I-CLSC, SNOMED…)',
  'ecran.referentiels.annuler': 'Annuler',
  'ecran.referentiels.enregistrer': 'Enregistrer',
  'ecran.referentiels.creee': 'Créée',
  'ecran.referentiels.modifiee': 'Modifiée',
  'ecran.referentiels.inchangee': 'Inchangée',
  'ecran.referentiels.refusee': 'Refusée',
  'ecran.referentiels.referentiel-mis-a-jour': 'Référentiel mis à jour',
  'ecran.referentiels.enregistree': '« {{libelleFrancais}} » enregistrée.',
  'ecran.referentiels.valeur-desactivee': 'Valeur désactivée',
  'ecran.referentiels.valeur-reactivee': 'Valeur réactivée',
  'ecran.referentiels.n-est-plus-proposee-les-donnees-qui-la-portent':
    "« {{libelleFrancais}} » n'est plus proposée. Les données qui la portent restent lisibles.",
  'ecran.referentiels.est-de-nouveau-proposee': '« {{libelleFrancais}} » est de nouveau proposée.',
  'ecran.referentiels.export-telecharge': 'Export téléchargé : {{nom}}.',
  'ecran.referentiels.import-applique': 'Import appliqué.',
  'ecran.referentiels.apercu-de-l-import-ligne-s-refusee': "Aperçu de l'import : {{compte}} ligne(s) refusée(s).",
} as const;
