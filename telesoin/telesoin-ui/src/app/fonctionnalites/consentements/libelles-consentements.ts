/**
 * Libellés de `consentements.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_CONSENTEMENTS = {
  'ecran.consentements.consentements-par-finalite': 'Consentements par finalité',
  'ecran.consentements.ce-que-l-usager-accepte-ou-refuse-pour-chaque':
    "Ce que l'usager accepte ou refuse pour chaque finalité, la preuve de chaque déclaration et son historique. Une révocation s'ajoute à l'historique : rien ne s'efface.",
  'ecran.consentements.usager': 'Usager',
  'ecran.consentements.nom-prenom-ou-numero-d-assurance-maladie': "Nom, prénom ou numéro d'assurance maladie",
  'ecran.consentements.rechercher': 'Rechercher',
  'ecran.consentements.voir-les-consentements': 'Voir les consentements de {{nomAffichage}}',
  'ecran.consentements.voir-ses-consentements': 'Voir ses consentements',
  'ecran.consentements.aucun-usager-ne-correspond': 'Aucun usager ne correspond.',
  'ecran.consentements.afficher-plus-d-usagers': "Afficher plus d'usagers",
  'ecran.consentements.consentements': 'Consentements de {{nomAffichage}}',
  'ecran.consentements.retiree-de-la-liste': 'Retirée de la liste',
  'ecran.consentements.encadre': '· encadre {{traitementEnClair}}',
  'ecran.consentements.consigner-une-declaration': 'Consigner une déclaration pour {{finalite}}',
  'ecran.consentements.consigner': 'Consigner',
  'ecran.consentements.declaration-de-l-usager': "Déclaration de l'usager",
  'ecran.consentements.moyen-de-recueil': 'Moyen de recueil',
  'ecran.consentements.version-du-texte-presente-a-l-usager': "Version du texte présenté à l'usager",
  'ecran.consentements.reference-du-formulaire-ou-du-depliant-lu':
    "Référence du formulaire ou du dépliant lu à l'usager, par exemple son numéro et sa version.",
  'ecran.consentements.motif-donne-par-l-usager-facultatif': "Motif donné par l'usager (facultatif)",
  'ecran.consentements.consigner-la-declaration': 'Consigner la déclaration',
  'ecran.consentements.annuler': 'Annuler',
  'ecran.consentements.historique': 'Historique de {{finalite}} ({{historique}})',
  'ecran.consentements.le-recueilli': 'le {{survenueA}}, recueilli par {{recueilliPar}} ({{moyen}})',
  'ecran.consentements.texte': '· texte : {{versionDuTexte}}',
  'ecran.consentements.motif': '· motif : {{motif}}',
  'ecran.consentements.aucune-finalite-n-est-declaree-completez':
    "Aucune finalité n'est déclarée : complétez la liste à l'écran Référentiels.",
  'ecran.consentements.consentements-de-affiches': 'Consentements de {{nomAffichage}} affichés.',
  'ecran.consentements.declaration-consignee': 'Déclaration consignée pour « {{finalite}} » : {{nature}}.',
} as const;
