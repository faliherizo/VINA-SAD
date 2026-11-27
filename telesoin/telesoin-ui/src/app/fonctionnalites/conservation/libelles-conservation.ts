/**
 * Libellés de `conservation.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_CONSERVATION = {
  'ecran.conservation.conservation-et-epuration': 'Conservation et épuration',
  'ecran.conservation.le-calendrier-de-conservation-approuve':
    'Le calendrier de conservation approuvé par votre organisme, les gels qui suspendent toute épuration, et les épurations proposées puis approuvées avant toute destruction.',
  'ecran.conservation.calendrier-de-conservation': 'Calendrier de conservation',
  'ecran.conservation.dates-lues-au-fuseau-de-l-etablissement':
    'Dates lues au fuseau de l’établissement ({{fuseau}}), aujourd’hui {{aujourdhui}}. Une catégorie dont la durée est à fixer n’est jamais épurée.',
  'ecran.conservation.retiree-de-la-liste': 'Retirée de la liste',
  'ecran.conservation.categorie-de-piece-jointe': '— catégorie de pièce jointe « {{categorieDePiece}} »',
  'ecran.conservation.version-en-vigueur-depuis':
    'Version {{version}} en vigueur depuis le {{enVigueurLe}} : {{dureeEnClair}} · {{pointDeDepartEnClair}} · {{referenceDApprobation}}',
  'ecran.conservation.consigner-une-nouvelle-version': 'Consigner une nouvelle version pour {{categorie}}',
  'ecran.conservation.nouvelle-version': 'Nouvelle version',
  'ecran.conservation.duree-de-conservation': 'Durée de conservation',
  'ecran.conservation.a-fixer-rien-n-est-detruit': 'À fixer (rien n’est détruit)',
  'ecran.conservation.duree-en-mois': 'Durée en mois',
  'ecran.conservation.conservation-permanente': 'Conservation permanente',
  'ecran.conservation.nombre-de-mois-1-a-1200': 'Nombre de mois (1 à 1200)',
  'ecran.conservation.point-de-depart': 'Point de départ',
  'ecran.conservation.a-l-echeance': 'À l’échéance',
  'ecran.conservation.archiver-scelle-le-dossier-dans-un-paquet':
    'Archiver scelle le dossier dans un paquet d’archive et le met en lecture seule; il n’est pas détruit.',
  'ecran.conservation.en-vigueur': 'En vigueur le',
  'ecran.conservation.reference-de-l-approbation-du-calendrier': 'Référence de l’approbation du calendrier',
  'ecran.conservation.numero-de-la-regle-au-calendrier-approuve':
    'Numéro de la règle au calendrier approuvé et date de son approbation.',
  'ecran.conservation.consigner-la-version': 'Consigner la version',
  'ecran.conservation.annuler': 'Annuler',
  'ecran.conservation.versions': 'Versions de {{categorie}} ({{versions}})',
  'ecran.conservation.version': 'Version {{version}}',
  'ecran.conservation.en-vigueur-2':
    ', en vigueur le {{enVigueurLe}} : {{dureeEnClair}} · {{pointDeDepartEnClair}} · {{referenceDApprobation}}',
  'ecran.conservation.consignee': '— consignée par {{consigneePar}} le {{consigneeA}}',
  'ecran.conservation.aucune-categorie-de-conservation-completez':
    'Aucune catégorie de conservation : complétez la liste à l’écran Référentiels.',
  'ecran.conservation.le-calendrier-n-a-pas-pu-etre-lu': 'Le calendrier n’a pas pu être lu.',
  'ecran.conservation.gels': 'Gels',
  'ecran.conservation.un-gel-suspend-toute-epuration-de-l-usager':
    'Un gel suspend toute épuration de l’usager ou de la catégorie visée, jusqu’à sa levée. Le gel d’un usager arrête l’épuration du journal d’utilisation à la première entrée qui le désigne ; un gel de catégorie la suspend en entier.',
  'ecran.conservation.poser-un-gel': 'Poser un gel',
  'ecran.conservation.ce-que-le-gel-vise': 'Ce que le gel vise',
  'ecran.conservation.un-usager': 'Un usager',
  'ecran.conservation.une-categorie': 'Une catégorie',
  'ecran.conservation.identifiant-de-l-usager': 'Identifiant de l’usager',
  'ecran.conservation.l-identifiant-affiche-a-la-fiche-de-l-usager':
    'L’identifiant affiché à la fiche de l’usager (36 caractères).',
  'ecran.conservation.categorie': 'Catégorie',
  'ecran.conservation.motif-du-gel': 'Motif du gel',
  'ecran.conservation.autorite-qui-l-ordonne': 'Autorité qui l’ordonne',
  'ecran.conservation.poser-le-gel': 'Poser le gel',
  'ecran.conservation.actif': 'Actif',
  'ecran.conservation.leve': 'Levé',
  'ecran.conservation.pose-par-le-autorite': 'Posé par {{posePar}} le {{poseA}} · autorité : {{autorite}}',
  'ecran.conservation.motif': 'Motif : {{motif}}',
  'ecran.conservation.leve-par-le-autorite-motif':
    'Levé par {{par}} le {{a}} · autorité : {{autorite}} · motif : {{motif}}',
  'ecran.conservation.lever-le-gel-visant': 'Lever le gel visant {{cibleDuGel}}',
  'ecran.conservation.lever': 'Lever',
  'ecran.conservation.motif-de-la-levee': 'Motif de la levée',
  'ecran.conservation.autorite-qui-la-decide': 'Autorité qui la décide',
  'ecran.conservation.lever-le-gel': 'Lever le gel',
  'ecran.conservation.aucun-gel-n-a-ete-pose': 'Aucun gel n’a été posé.',
  'ecran.conservation.epurations': 'Épurations',
  'ecran.conservation.l-ordonnanceur-repere-chaque-jour':
    'L’ordonnanceur repère chaque jour ce qui est échu et n’est pas gelé, et le propose. Rien n’est détruit avant qu’une autre personne que celle qui a proposé ne l’approuve.',
  'ecran.conservation.proposer-une-epuration': 'Proposer une épuration',
  'ecran.conservation.proposee': 'Proposée le {{proposeeA}} — {{situationEnClair}}',
  'ecran.conservation.par-element': 'Par {{proposeePar}} · {{elements}} élément(s)',
  'ecran.conservation.decidee': '· décidée par {{decideePar}} le {{decideeA}}',
  'ecran.conservation.voir-le-detail-de-l-epuration-proposee':
    'Voir le détail de l’épuration proposée par {{proposeePar}}',
  'ecran.conservation.voir-le-detail': 'Voir le détail',
  'ecran.conservation.aucune-epuration-n-a-ete-proposee': 'Aucune épuration n’a été proposée.',
  'ecran.conservation.epuration-proposee': 'Épuration proposée par {{proposeePar}} — {{situationEnClair}}',
  'ecran.conservation.ce-qui-est-echu': 'Ce qui est échu',
  'ecran.conservation.usager': '— usager {{usager}}',
  'ecran.conservation.echu-depuis-le-a-archiver-le-dossier-sera':
    'Échu depuis le {{echeance}} · à archiver : le dossier sera scellé dans un paquet d’archive et mis en lecture seule, sans être détruit',
  'ecran.conservation.pieces-deposees-avant-le-piece-s-seules-ces':
    'Pièces déposées avant le {{echeance}} · {{volume}} pièce(s) · seules ces pièces seront effacées, le reste du dossier demeure',
  'ecran.conservation.echu-depuis-le-volume': 'Échu depuis le {{echeance}} · volume : {{volume}}',
  'ecran.conservation.l-approbation-detruit-aussitot-de-facon':
    'L’approbation détruit aussitôt, de façon définitive, les données des éléments ci-dessus — sauf les dossiers à archiver, scellés puis mis en lecture seule. Chaque élément est revérifié au moment d’agir : un élément gelé ou qui n’est plus échu est épargné.',
  'ecran.conservation.je-comprends-que-cette-destruction': 'Je comprends que cette destruction est irréversible.',
  'ecran.conservation.motif-de-la-decision-obligatoire-pour-refuser':
    'Motif de la décision (obligatoire pour refuser)',
  'ecran.conservation.approuver-et-detruire': 'Approuver et détruire',
  'ecran.conservation.refuser-l-epuration': 'Refuser l’épuration',
  'ecran.conservation.approuvee': 'Approuvée par {{par}} le {{a}}',
  'ecran.conservation.refusee': 'Refusée par {{par}} le {{a}}',
  'ecran.conservation.motif-2': '· motif : {{motif}}',
  'ecran.conservation.rapport-d-execution': 'Rapport d’exécution',
  'ecran.conservation.executee': 'Exécutée par {{executeePar}}, du {{debut}} au {{fin}} : {{bilan}}.',
  'ecran.conservation.instruction-de-destruction': 'Instruction de destruction : {{instruction}}',
  'ecran.conservation.volume': 'Volume : {{volume}}',
  'ecran.conservation.paquet-d-archive-chiffre-pour-la-cle':
    'Paquet d’archive « {{nomDuFichier}} » · {{taille}} · chiffré pour la clé du destinataire',
  'ecran.conservation.paquet-d-archive-non-chiffre':
    'Paquet d’archive « {{nomDuFichier}} » · {{taille}} · non chiffré',
  'ecran.conservation.empreinte-sha-256': 'Empreinte SHA-256 : {{empreinte}}',
  'ecran.conservation.elements-effaces': 'Éléments effacés ({{effaces}}) :',
  'ecran.conservation.piece-jointe': 'Pièce jointe {{efface}}',
  'ecran.conservation.dossiers-archives': 'Dossiers archivés',
  'ecran.conservation.conservation-semi-active-un-dossier-archive':
    'Conservation semi-active : un dossier archivé est en lecture seule et retiré des listes courantes (filtre « Dossiers archivés seulement » au registre). Son paquet scellé se télécharge ici; chaque relecture est journalisée. Le versement à BAnQ se fait hors de la plateforme.',
  'ecran.conservation.usager-2': 'Usager {{usager}}',
  'ecran.conservation.chiffre-pour-la-cle': 'chiffré pour la clé {{chiffrePour}}',
  'ecran.conservation.non-chiffre': 'non chiffré',
  'ecran.conservation.archive':
    'Archivé le {{archiveLe}} par {{archivePar}} · {{formatEnClair}} · {{taille}} · {{chiffrePour}}',
  'ecran.conservation.usager-empreinte-sha-256': 'Usager {{usager}} · empreinte SHA-256 : {{empreinte}}',
  'ecran.conservation.telecharger-le-paquet-d-archive': 'Télécharger le paquet d’archive de {{usager}}',
  'ecran.conservation.telecharger-le-paquet': 'Télécharger le paquet',
  'ecran.conservation.aucun-dossier-n-est-archive': 'Aucun dossier n’est archivé.',
  'ecran.conservation.categorie-2': 'Catégorie « {{categorie}} »',
  'ecran.conservation.nouvelle-version-consignee': 'Nouvelle version consignée pour « {{categorie}} ».',
  'ecran.conservation.gel-pose-toute-epuration-de-ce-qu-il-vise':
    'Gel posé : toute épuration de ce qu’il vise est suspendue.',
  'ecran.conservation.de-la-levee': 'de la levée',
  'ecran.conservation.la-levee': 'la levée',
  'ecran.conservation.gel-leve': 'Gel levé.',
  'ecran.conservation.epuration-proposee-elle-attend-l-approbation':
    'Épuration proposée : elle attend l’approbation d’une autre personne.',
  'ecran.conservation.cochez-je-comprends-que-cette-destruction':
    'Cochez « Je comprends que cette destruction est irréversible » pour approuver.',
  'ecran.conservation.epuration-approuvee-et-executee-le-rapport':
    'Épuration approuvée et exécutée : le rapport d’exécution est affiché.',
  'ecran.conservation.indiquez-le-motif-du-refus': 'Indiquez le motif du refus.',
  'ecran.conservation.epuration-refusee-rien-n-a-ete-detruit': 'Épuration refusée : rien n’a été détruit.',
  'ecran.conservation.paquet-d-archive-telecharge': 'Paquet d’archive « {{nomDuFichier}} » téléchargé.',
  'ecran.conservation.indiquez-une-duree-entiere-de-1-a-1200-mois':
    'Indiquez une durée entière de 1 à 1200 mois.',
  'ecran.conservation.choisissez-le-point-de-depart-de-la-duree': 'Choisissez le point de départ de la durée.',
  'ecran.conservation.indiquez-la-date-d-entree-en-vigueur': 'Indiquez la date d’entrée en vigueur.',
  'ecran.conservation.indiquez-la-reference-de-l-approbation':
    'Indiquez la référence de l’approbation du calendrier.',
  'ecran.conservation.indiquez-l-identifiant-de-l-usager-tel-qu-il':
    'Indiquez l’identifiant de l’usager, tel qu’il figure à sa fiche (36 caractères).',
  'ecran.conservation.choisissez-la-categorie-a-geler': 'Choisissez la catégorie à geler.',
  'ecran.conservation.du-gel': 'du gel',
  'ecran.conservation.le-gel': 'le gel',
  'ecran.conservation.indiquez-le-motif': 'Indiquez le motif {{de}}.',
  'ecran.conservation.indiquez-l-autorite-qui-ordonne': 'Indiquez l’autorité qui ordonne {{quoi}}.',
  'ecran.conservation.l-emporte-sur-le-dossier':
    'Cette règle l’emporte sur celle du dossier : un dossier n’est pas détruit tant qu’il porte une pièce de cette catégorie encore conservée.',
  'ecran.conservation.reglages-d-archivage': 'Réglages d’archivage',
  'ecran.conservation.duree-de-l-archive': 'Durée de conservation de l’archive',
  'ecran.conservation.lieu-d-archivage': 'Lieu d’archivage',
  'ecran.conservation.destination': 'Destination',
  'ecran.conservation.archivage-admis':
    'L’archivage d’un dossier inscrira cette durée et ce lieu à l’archive et au manifeste de son paquet.',
  'ecran.conservation.archivage-refuse-tant-que':
    'L’archivage est refusé tant que ces réglages manquent : {{manques}}.',
  'ecran.conservation.reglages-fixes-a-l-ecran': 'Ces réglages se fixent à l’écran',
  'ecran.conservation.parametres-module-conservation': 'Paramètres, module « conservation »',
  'ecran.conservation.archive-sans-conditions':
    'Durée et lieu non déclarés : archive scellée avant leur réglage.',
} as const;
