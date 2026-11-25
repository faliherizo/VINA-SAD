/**
 * Libellés de `conception-enrichie.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_CONCEPTION_ENRICHIE = {
  'ecran.conception-enrichie.sections-et-validations-croisees': 'Sections et validations croisées',
  'ecran.conception-enrichie.une-section-regroupe-des-questions':
    "Une section regroupe des questions qui se suivent; répétable, elle se remplit autant de fois qu'il le faut (une ligne par plaie, par médicament). Une validation croisée dit ce qui doit être vrai entre plusieurs réponses, et quoi corriger sinon.",
  'ecran.conception-enrichie.section': 'Section {{rang}}',
  'ecran.conception-enrichie.code': 'Code',
  'ecran.conception-enrichie.intitule': 'Intitulé',
  'ecran.conception-enrichie.repetable': 'Répétable',
  'ecran.conception-enrichie.lignes-au-plus-1-a-50': 'Lignes au plus (1 à 50)',
  'ecran.conception-enrichie.retirer-la-section': 'Retirer la section {{rang}}',
  'ecran.conception-enrichie.ajouter-une-section': 'Ajouter une section',
  'ecran.conception-enrichie.validation-croisee': 'Validation croisée {{rang}}',
  'ecran.conception-enrichie.ce-qui-doit-etre-vrai-expression': 'Ce qui doit être vrai (expression)',
  'ecran.conception-enrichie.par-exemple-fin-debut-une-reponse-manquante':
    'Par exemple « FIN >= DEBUT ». Une réponse manquante ne déclenche rien.',
  'ecran.conception-enrichie.message-ce-qu-il-faut-corriger': "Message : ce qu'il faut corriger",
  'ecran.conception-enrichie.affiche-sous-la-question': 'Affiché sous la question',
  'ecran.conception-enrichie.choisir': 'Choisir…',
  'ecran.conception-enrichie.retirer-la-validation': 'Retirer la validation {{rang}}',
  'ecran.conception-enrichie.ajouter-une-validation': 'Ajouter une validation',
  'ecran.conception-enrichie.enregistrer-la-structure': 'Enregistrer la structure',
  'ecran.conception-enrichie.applicabilite': 'Applicabilité',
  'ecran.conception-enrichie.a-qui-et-dans-quelle-situation-l-outil':
    "À qui et dans quelle situation l'outil s'adresse. Une dimension sans case cochée ne restreint rien; une dimension cochée exige que la situation porte l'une des valeurs. La règle prend effet à la prochaine publication.",
  'ecran.conception-enrichie.desactivee': ' (désactivée)',
  'ecran.conception-enrichie.aucune-valeur-declaree': 'Aucune valeur déclarée.',
  'ecran.conception-enrichie.les-dimensions-de-l-etablissement-ne-sont-pas':
    "Les dimensions de l'établissement ne sont pas disponibles.",
  'ecran.conception-enrichie.enregistrer-l-applicabilite': "Enregistrer l'applicabilité",
  'ecran.conception-enrichie.essai-en-bac-a-sable': 'Essai en bac à sable',
  'ecran.conception-enrichie.l-essai-construit-la-version':
    "L'essai construit la version que la publication produirait et l'évalue au serveur. Rien n'est enregistré : ni version, ni fiche, ni lecture du dossier d'un usager réel.",
  'ecran.conception-enrichie.essayer-le-brouillon': 'Essayer le brouillon',
  'ecran.conception-enrichie.verifier-au-serveur': 'Vérifier au serveur',
  'ecran.conception-enrichie.faire-evaluer-la-saisie-par-le-serveur-meme':
    'Faire évaluer la saisie par le serveur, même incomplète',
  'ecran.conception-enrichie.verdict-du-serveur': 'Verdict du serveur',
  'ecran.conception-enrichie.aucune': 'aucune',
  'ecran.conception-enrichie.questions-posees': 'Questions posées : {{posees}}.',
  'ecran.conception-enrichie.aucune-anomalie-la-saisie-serait-acceptee':
    'Aucune anomalie : la saisie serait acceptée.',
  'ecran.conception-enrichie.retrait-date-d-une-version': "Retrait daté d'une version",
  'ecran.conception-enrichie.une-version-retiree-ne-s-offre-plus':
    "Une version retirée ne s'offre plus à une nouvelle saisie à partir de la date choisie. Les fiches déjà remplies restent lisibles avec elle. Retirer la version en vigueur retire l'outil; publier une nouvelle version le rend de nouveau disponible.",
  'ecran.conception-enrichie.version': 'Version {{numeroVersion}}',
  'ecran.conception-enrichie.retiree-a-compter': 'retirée à compter du {{effectifA}} par {{auteur}} — {{motif}}',
  'ecran.conception-enrichie.version-a-retirer': 'Version à retirer',
  'ecran.conception-enrichie.motif-obligatoire': 'Motif (obligatoire)',
  'ecran.conception-enrichie.a-compter-du-facultatif': 'À compter du (facultatif)',
  'ecran.conception-enrichie.vide-maintenant-jamais-dans-le-passe': 'Vide : maintenant. Jamais dans le passé.',
  'ecran.conception-enrichie.retirer-la-version': 'Retirer la version',
  'ecran.conception-enrichie.sections-et-validations-enregistrees': 'Sections et validations enregistrées.',
  'ecran.conception-enrichie.regle-d-applicabilite-enregistree': "Règle d'applicabilité enregistrée.",
  'ecran.conception-enrichie.essai-pret-remplissez-le-formulaire-puis':
    'Essai prêt : remplissez le formulaire, puis faites-le vérifier au serveur.',
  'ecran.conception-enrichie.version-retiree': 'Version {{numero}} retirée.',
  'ecran.conception-enrichie.professions': 'Professions',
  'ecran.conception-enrichie.roles': 'Rôles',
  'ecran.conception-enrichie.services': 'Services',
  'ecran.conception-enrichie.programmes': 'Programmes',
  'ecran.conception-enrichie.territoires': 'Territoires',
  'ecran.conception-enrichie.contextes-d-intervention': "Contextes d'intervention",
} as const;
