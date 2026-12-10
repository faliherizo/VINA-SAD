/**
 * Libellés de `questionnaires.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_QUESTIONNAIRES = {
  'ecran.questionnaires.questionnaires': 'Questionnaires',
  'ecran.questionnaires.creation-et-modification-sans-programmation':
    'Création et modification sans programmation. Publier fige une version ; les réponses déjà recueillies restent attachées à la leur.',
  'ecran.questionnaires.nouveau-questionnaire': 'Nouveau questionnaire',
  'ecran.questionnaires.creation-d-un-questionnaire': "Création d'un questionnaire",
  'ecran.questionnaires.code': 'Code',
  'ecran.questionnaires.majuscules-chiffres-et-tirets-il-identifie':
    'Majuscules, chiffres et tirets. Il identifie le questionnaire dans les extractions, et ne changera plus une fois des réponses recueillies.',
  'ecran.questionnaires.ce-code-est-deja-pris-par-un-brouillon':
    'Ce code est déjà pris par un brouillon existant — ouvrez-le, ou choisissez-en un autre.',
  'ecran.questionnaires.titre': 'Titre',
  'ecran.questionnaires.annuler': 'Annuler',
  'ecran.questionnaires.creer-le-brouillon': 'Créer le brouillon',
  'ecran.questionnaires.brouillons-de-questionnaires': 'Brouillons de questionnaires',
  'ecran.questionnaires.brouillons': 'Brouillons',
  'ecran.questionnaires.aucun-brouillon-pour-le-moment': 'Aucun brouillon pour le moment.',
  'ecran.questionnaires.question': '{{questions}} question(s)',
  'ecran.questionnaires.modifie': '· modifié le {{modifieA}}',
  'ecran.questionnaires.edition-du-questionnaire': 'Édition du questionnaire',
  'ecran.questionnaires.fermer': 'Fermer',
  'ecran.questionnaires.provenance-et-droits-d-usage': "Provenance et droits d'usage",
  'ecran.questionnaires.non-declaree': 'Non déclarée',
  'ecran.questionnaires.instrument-sous-licence-de-dont-le-droit':
    "Instrument sous licence de {{source}}, dont le droit d'usage n'a pas été confirmé. La publication est refusée tant qu'il ne l'est pas.",
  'ecran.questionnaires.droit-d-usage-confirme': "Droit d'usage confirmé par {{confirmePar}} le {{confirmeA}}.",
  'ecran.questionnaires.regime-de-droits': 'Régime de droits',
  'ecran.questionnaires.regime-a-etablir': 'Régime à établir',
  'ecran.questionnaires.libre-de-droits-ou-redige-sur-place': 'Libre de droits ou rédigé sur place',
  'ecran.questionnaires.sous-licence-droit-d-usage-requis': "Sous licence : droit d'usage requis",
  'ecran.questionnaires.detenteur-ou-source': 'Détenteur ou source',
  'ecran.questionnaires.reference': 'Référence',
  'ecran.questionnaires.enregistrer-la-provenance': 'Enregistrer la provenance',
  'ecran.questionnaires.retirer-le-droit-d-usage': "Retirer le droit d'usage",
  'ecran.questionnaires.confirmer-le-droit-d-usage': "Confirmer le droit d'usage",
  'ecran.questionnaires.destination-et-champs-tires-d-un-referentiel':
    "Destination et champs tirés d'un référentiel",
  'ecran.questionnaires.un-questionnaire-de-l-usager-se-remplit':
    "Un questionnaire de l'usager se remplit dans son espace; un formulaire de l'intervenant (évaluation, grille) se remplit depuis le dossier de l'usager. La destination vaut pour la prochaine version publiée : les fiches déjà remplies gardent la leur.",
  'ecran.questionnaires.destine': 'Destiné à',
  'ecran.questionnaires.l-usager-dans-son-espace': "L'usager, dans son espace",
  'ecran.questionnaires.l-intervenant-au-dossier-de-l-usager': "L'intervenant, au dossier de l'usager",
  'ecran.questionnaires.enregistrer-la-destination': 'Enregistrer la destination',
  'ecran.questionnaires.question-tiree-d-un-referentiel': "Question tirée d'un référentiel",
  'ecran.questionnaires.les-options-sont-copiees-des-valeurs-actives':
    'Les options sont copiées des valeurs actives du référentiel, puis figées à la publication : réorganiser le référentiel ne change pas une version publiée.',
  'ecran.questionnaires.referentiel': 'Référentiel',
  'ecran.questionnaires.choisir': 'Choisir…',
  'ecran.questionnaires.code-de-la-question': 'Code de la question',
  'ecran.questionnaires.libelle-de-la-question': 'Libellé de la question',
  'ecran.questionnaires.reponse-obligatoire': 'Réponse obligatoire',
  'ecran.questionnaires.ajouter-la-question': 'Ajouter la question',
  'ecran.questionnaires.partir-d-une-serie-clinique': "Partir d'une série clinique",
  'ecran.questionnaires.un-point-de-depart-non-un-instrument-valide':
    "Un point de départ, non un instrument validé : ces séries ne portent ni score ni interprétation automatique. Elles évitent la page blanche, devant laquelle chaque établissement recompose un questionnaire que l'évaluation ne pourra pas comparer.",
  'ecran.questionnaires.inserer-question': 'Insérer {{nombreDeQuestions}} question(s)',
  'ecran.questionnaires.serie': '— série {{serie}}',
  'ecran.questionnaires.questions': 'Questions',
  'ecran.questionnaires.aucune-question-un-questionnaire-sans-question':
    "Aucune question. Un questionnaire sans question ne peut pas être publié : il apparaîtrait à l'usager comme une tâche vide.",
  'ecran.questionnaires.libelle-presente-a-l-usager': "Libellé présenté à l'usager",
  'ecran.questionnaires.type': 'Type',
  'ecran.questionnaires.texte-d-aide-facultatif': "Texte d'aide (facultatif)",
  'ecran.questionnaires.s-affiche-sous-la-question-il-permet-de-garder':
    "S'affiche sous la question. Il permet de garder la question courte tout en précisant ce qu'on entend par là.",
  'ecran.questionnaires.choix': 'Choix',
  'ecran.questionnaires.une-option-par-point-virgule-sous-la-forme':
    "Une option par point-virgule, sous la forme « CODE = libellé ». Le code part à l'extraction, le libellé s'adresse à l'usager : reformuler le libellé ne coupe donc pas la série de réponses en deux.",
  'ecran.questionnaires.proprietes-enrichies-de-la-question':
    'Propriétés enrichies de la question {{index}}',
  'ecran.questionnaires.section-code': 'Section (code)',
  'ecran.questionnaires.code-d-une-section-declaree-plus-bas':
    "Code d'une section déclarée plus bas; les questions d'une section se suivent.",
  'ecran.questionnaires.n-afficher-que-si-expression': "N'afficher que si (expression)",
  'ecran.questionnaires.facultatif-par-exemple-poids-100-et-chute':
    'Facultatif, par exemple « POIDS > 100 et CHUTE ». Ne lit que des questions antérieures; à la place de la condition simple, pas en plus.',
  'ecran.questionnaires.calcul-expression': 'Calcul (expression)',
  'ecran.questionnaires.par-exemple-arrondi-poids-taille-taille-1':
    "Par exemple « arrondi(POIDS / (TAILLE * TAILLE), 1) ». La valeur est recalculée par le serveur à l'enregistrement de la fiche.",
  'ecran.questionnaires.preremplir-depuis-le-dossier': 'Préremplir depuis le dossier',
  'ecran.questionnaires.aucune': 'Aucune',
  'ecran.questionnaires.condition-d-affichage-de-la-question':
    'Condition d’affichage de la question {{index}}',
  'ecran.questionnaires.ne-poser-que-si-la-question': 'Ne poser que si la question',
  'ecran.questionnaires.toujours-poser-cette-question': '— toujours poser cette question —',
  'ecran.questionnaires.vaut-l-une-de-ces-reponses': "vaut l'une de ces réponses",
  'ecran.questionnaires.codes-d-option-separes-par-des-virgules':
    "Codes d'option séparés par des virgules. Réponses possibles : {{codesOffertsPar}}",
  'ecran.questionnaires.retirer': 'Retirer',
  'ecran.questionnaires.la-question': 'la question {{index}}',
  'ecran.questionnaires.ajouter-une-question': 'Ajouter une question',
  'ecran.questionnaires.enregistrer-le-brouillon': 'Enregistrer le brouillon',
  'ecran.questionnaires.publier-une-version': 'Publier une version',
  'ecran.questionnaires.apercu-ce-que-l-usager-verra': "Aperçu — ce que l'usager verra",
  'ecran.questionnaires.une-question-a-la-fois-comme-dans-l-espace':
    "Une question à la fois, comme dans l'espace de l'usager. C'est la seule façon de voir qu'une question est trop longue, qu'un choix manque, ou qu'un libellé se comprend mal une fois isolé de sa liste.",
  'ecran.questionnaires.apercu-de-la-question': 'Aperçu de la question',
  'ecran.questionnaires.question-2': 'Question {{rangApercu}} sur {{questions}}',
  'ecran.questionnaires.libelle-a-saisir': '(libellé à saisir)',
  'ecran.questionnaires.oui': 'Oui',
  'ecran.questionnaires.non': 'Non',
  'ecran.questionnaires.aucun-choix-saisi': 'Aucun choix saisi.',
  'ecran.questionnaires.une-valeur-chiffree': 'Une valeur chiffrée',
  'ecran.questionnaires.une-date': 'Une date',
  'ecran.questionnaires.expression-a-saisir': '(expression à saisir)',
  'ecran.questionnaires.une-valeur-calculee': 'Une valeur calculée : {{calcul}}',
  'ecran.questionnaires.une-reponse-ecrite': 'Une réponse écrite',
  'ecran.questionnaires.cette-question-peut-etre-laissee-sans-reponse':
    'Cette question peut être laissée sans réponse.',
  'ecran.questionnaires.precedent': 'Précédent',
  'ecran.questionnaires.continuer': 'Continuer',
  'ecran.questionnaires.versions-publiees': 'Versions publiées',
  'ecran.questionnaires.version': 'Version {{numeroVersion}}',
  'ecran.questionnaires.question-s-en-vigueur-depuis':
    '— {{nombreDeQuestions}} question(s), en vigueur depuis le {{entreeEnVigueur}}',
  'ecran.questionnaires.aucune-choisissez-d-abord-une-question': 'aucune (choisissez d’abord une question)',
  'ecran.questionnaires.aucune-option-definie': 'aucune option définie',
  'ecran.questionnaires.abandonner-le-brouillon': 'Abandonner le brouillon…',
  'ecran.questionnaires.abandonner-le-brouillon-titre': 'Abandonner ce brouillon ?',
  'ecran.questionnaires.l-abandon-efface-le-brouillon': "Ce questionnaire n'a jamais été publié : l'abandon efface le brouillon et ses questions, et le code redevient libre. Ce geste ne se reprend pas.",
  'ecran.questionnaires.abandonner-definitivement': 'Abandonner définitivement',
  'ecran.questionnaires.garder-le-brouillon': 'Garder le brouillon',
} as const;
