/**
 * Libellés de `protocoles.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_PROTOCOLES = {
  'ecran.protocoles.protocoles-de-telesuivi': 'Protocoles de télésuivi',
  'ecran.protocoles.parametres-surveilles-frequences-et-regles':
    "Paramètres surveillés, fréquences et règles d'alerte. Le brouillon se modifie librement ; la publication engage les prochains suivis.",
  'ecran.protocoles.nouveau-protocole': 'Nouveau protocole',
  'ecran.protocoles.creation-d-un-protocole': "Création d'un protocole",
  'ecran.protocoles.code': 'Code',
  'ecran.protocoles.court-et-stable-il-figurera-dans-les-dossiers':
    'Court et stable — il figurera dans les dossiers des usagers suivis.',
  'ecran.protocoles.intitule': 'Intitulé',
  'ecran.protocoles.annuler': 'Annuler',
  'ecran.protocoles.creer-le-brouillon': 'Créer le brouillon',
  'ecran.protocoles.protocoles-de-l-etablissement': "Protocoles de l'établissement",
  'ecran.protocoles.aucun-protocole': 'Aucun protocole',
  'ecran.protocoles.creez-un-premier-brouillon-pour-commencer': 'Créez un premier brouillon pour commencer.',
  'ecran.protocoles.parametre-s-regle': '{{parametres}} paramètre(s) · {{regles}} règle(s)',
  'ecran.protocoles.edition-du-protocole': 'Édition du protocole',
  'ecran.protocoles.brouillon': 'Brouillon',
  'ecran.protocoles.modifie': '· modifié le {{modifieA}}',
  'ecran.protocoles.par': 'par {{modifiePar}}',
  'ecran.protocoles.fermer': 'Fermer',
  'ecran.protocoles.parametres-surveilles': 'Paramètres surveillés',
  'ecran.protocoles.aucun-parametre-un-protocole-sans-parametre':
    'Aucun paramètre. Un protocole sans paramètre ne collecte rien.',
  'ecran.protocoles.parametres-du-protocole': 'Paramètres du protocole {{brouillon}}',
  'ecran.protocoles.parametre': 'Paramètre',
  'ecran.protocoles.frequence-h': 'Fréquence (h)',
  'ecran.protocoles.tolerance-h': 'Tolérance (h)',
  'ecran.protocoles.seuil-bas': 'Seuil bas',
  'ecran.protocoles.seuil-haut': 'Seuil haut',
  'ecran.protocoles.actions': 'Actions',
  'ecran.protocoles.retirer': 'Retirer',
  'ecran.protocoles.le-parametre': 'le paramètre {{libelleParametre}}',
  'ecran.protocoles.ajouter-un-parametre': 'Ajouter un paramètre',
  'ecran.protocoles.ajouter': 'Ajouter',
  'ecran.protocoles.regles-d-alerte': "Règles d'alerte",
  'ecran.protocoles.aucune-regle-le-protocole-collectera':
    'Aucune règle. Le protocole collectera des mesures sans jamais rien signaler.',
  'ecran.protocoles.regles-d-alerte-du-protocole': "Règles d'alerte du protocole {{brouillon}}",
  'ecran.protocoles.type': 'Type',
  'ecran.protocoles.niveau': 'Niveau',
  'ecran.protocoles.reglage': 'Réglage',
  'ecran.protocoles.la-regle': 'la règle {{regle}}',
  'ecran.protocoles.ajouter-une-regle': 'Ajouter une règle',
  'ecran.protocoles.ecart-occurrences': 'Écart / occurrences',
  'ecran.protocoles.ecart-declencheur-pour-une-variation-nombre':
    "Écart déclencheur pour une variation, nombre d'occurrences pour une absence.",
  'ecran.protocoles.fenetre-j': 'Fenêtre (j)',
  'ecran.protocoles.questionnaire': 'Questionnaire',
  'ecran.protocoles.choisir': '— choisir —',
  'ecran.protocoles.code-de-la-question': 'Code de la question',
  'ecran.protocoles.reponses-declenchantes': 'Réponses déclenchantes',
  'ecran.protocoles.codes-d-option-separes-par-des-virgules-tels':
    "Codes d'option séparés par des virgules, tels qu'ils figurent au questionnaire.",
  'ecran.protocoles.fraicheur-h': 'Fraîcheur (h)',
  'ecran.protocoles.au-dela-la-reponse-est-trop-ancienne':
    'Au-delà, la réponse est trop ancienne pour se rapporter à la mesure reçue.',
  'ecran.protocoles.exiger-aussi-une-mesure-hors-seuil': 'Exiger aussi une mesure hors seuil',
  'ecran.protocoles.enregistrer-le-brouillon': 'Enregistrer le brouillon',
  'ecran.protocoles.simuler-sur-jours': 'Simuler sur {{joursDeSimulation}} jours',
  'ecran.protocoles.publier': 'Publier',
  'ecran.protocoles.la-publication-reste-fermee-tant':
    "La publication reste fermée tant que le brouillon n'a pas été simulé : c'est le seul moment où l'on découvre qu'une règle produirait des dizaines d'alertes par jour.",
  'ecran.protocoles.apercu-de-la-simulation': 'Aperçu de la simulation',
  'ecran.protocoles.rejoue-sur-jours-d-historique-reel-aucune':
    "Rejoué sur {{joursSimules}} jours d'historique réel — aucune alerte n'a été produite.",
  'ecran.protocoles.declenchements': 'Déclenchements',
  'ecran.protocoles.usagers-concernes': 'Usagers concernés',
  'ecran.protocoles.sur-examines': 'sur {{usagersExamines}} examinés',
  'ecran.protocoles.mesures-examinees': 'Mesures examinées',
  'ecran.protocoles.declenchements-par-regle': 'Déclenchements par règle',
  'ecran.protocoles.regle': 'Règle',
  'ecran.protocoles.echantillon': 'Échantillon',
  'ecran.protocoles.versions-publiees': 'Versions publiées',
  'ecran.protocoles.un-suivi-ouvert-conserve-la-version-sous':
    'Un suivi ouvert conserve la version sous laquelle il a commencé : publier ne rattrape jamais un usager en cours de route.',
  'ecran.protocoles.versions-publiees-du-protocole': 'Versions publiées du protocole',
  'ecran.protocoles.version': 'Version',
  'ecran.protocoles.publiee': 'Publiée le',
  'ecran.protocoles.par-2': 'Par',
  'ecran.protocoles.parametres': 'Paramètres',
  'ecran.protocoles.regles': 'Règles',
  'ecran.protocoles.aucun-protocole-ouvert': 'Aucun protocole ouvert',
  'ecran.protocoles.choisissez-un-protocole-dans-la-liste':
    'Choisissez un protocole dans la liste pour le modifier.',
  'ecran.protocoles.ecart-sur-j': 'écart {{deltaDeclencheur}} sur {{fenetreJours}} j',
  'ecran.protocoles.occurrence-s-manquee': '{{occurrencesConsecutives}} occurrence(s) manquée(s)',
  'ecran.protocoles.seuils-du-parametre': 'seuils du paramètre',
  'ecran.protocoles.hors-seuil-et-h':
    'hors seuil ET « {{codeQuestion}} » = {{reponsesDeclenchantes}} ({{fenetreHeures}} h)',
  'ecran.protocoles.h': '« {{codeQuestion}} » = {{reponsesDeclenchantes}} ({{fenetreHeures}} h)',
} as const;
