/**
 * Libellés de `panneau-interpretation.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_PANNEAU_INTERPRETATION = {
  'ecran.panneau-interpretation.aide-a-l-interpretation': "Aide à l'interprétation",
  'ecran.panneau-interpretation.aide-a-la-decision-ne-remplace-pas-le-jugement':
    'Aide à la décision — ne remplace pas le jugement clinique',
  'ecran.panneau-interpretation.etat-du-consentement': 'État du consentement',
  'ecran.panneau-interpretation.consentement-non-recueilli': 'Consentement non recueilli',
  'ecran.panneau-interpretation.consentement-accorde': 'Consentement accordé',
  'ecran.panneau-interpretation.aide-automatisee-refusee-par-la-personne':
    'Aide automatisée refusée par la personne',
  'ecran.panneau-interpretation.la-question-n-a-jamais-ete-posee':
    "La question n'a jamais été posée à cette personne. Aucune lecture ne sera produite tant qu'elle ne l'aura pas été.",
  'ecran.panneau-interpretation.cette-personne-accepte-une-relecture':
    "Cette personne accepte une relecture automatisée; c'est l'établissement qui n'est pas autorisé à la faire rédiger par un modèle d'IA.",
  'ecran.panneau-interpretation.cette-personne-accepte-une-relecture-mais':
    "Cette personne accepte une relecture, mais refuse que ses données sortent de l'établissement. Le rédacteur configuré transmet hors du parc.",
  'ecran.panneau-interpretation.redacteur-configure': 'Rédacteur configuré : {{redacteurConfigure}}',
  'ecran.panneau-interpretation.transmet-des-donnees-hors-de-l-etablissement':
    "— transmet des données hors de l'établissement",
  'ecran.panneau-interpretation.aucune-donnee-ne-sort-du-parc': '— aucune donnée ne sort du parc',
  'ecran.panneau-interpretation.modele-d-intelligence-artificielle-soumis':
    "· modèle d'intelligence artificielle, soumis à l'autorisation de l'organisme",
  'ecran.panneau-interpretation.regles-deterministes-qui-ne-sont-pas':
    "· règles déterministes, qui ne sont pas de l'intelligence artificielle",
  'ecran.panneau-interpretation.aucune-nouvelle-lecture-ne-peut-etre-demandee':
    'Aucune nouvelle lecture ne peut être demandée : {{empechement}} (Contrat 10.26). Les lectures déjà produites restent consultables et se relisent comme avant.',
  'ecran.panneau-interpretation.annuler': 'Annuler',
  'ecran.panneau-interpretation.recueillir-la-decision': 'Recueillir la décision',
  'ecran.panneau-interpretation.la-personne-accepte-qu-une-aide-automatisee':
    "La personne accepte qu'une aide automatisée relise son dossier.",
  'ecran.panneau-interpretation.elle-accepte-en-outre-que-ses-donnees':
    "Elle accepte en outre que ses données, dépouillées de son nom et de son numéro d'assurance maladie, soient transmises à un rédacteur hébergé hors de l'établissement.",
  'ecran.panneau-interpretation.note-facultatif': 'Note (facultatif)',
  'ecran.panneau-interpretation.consigner-la-decision': 'Consigner la décision',
  'ecran.panneau-interpretation.reessayer': 'Réessayer',
  'ecran.panneau-interpretation.motif-de-la-demande-facultatif': 'Motif de la demande (facultatif)',
  'ecran.panneau-interpretation.tousse-depuis-trois-jours-ne-se-lit-pas-comme':
    '« Tousse depuis trois jours » ne se lit pas comme un bilan de routine.',
  'ecran.panneau-interpretation.fenetre-lue': 'Fenêtre lue',
  'ecran.panneau-interpretation.7-derniers-jours': '7 derniers jours',
  'ecran.panneau-interpretation.14-derniers-jours': '14 derniers jours',
  'ecran.panneau-interpretation.30-derniers-jours': '30 derniers jours',
  'ecran.panneau-interpretation.90-derniers-jours': '90 derniers jours',
  'ecran.panneau-interpretation.lecture-en-cours': 'Lecture en cours…',
  'ecran.panneau-interpretation.demander-une-lecture': 'Demander une lecture',
  'ecran.panneau-interpretation.aucune-lecture-n-a-encore-ete-produite':
    "Aucune lecture n'a encore été produite pour ce dossier.",
  'ecran.panneau-interpretation.lecture-ancienne-d-autres-donnees-ont-pu':
    "· lecture ancienne, d'autres données ont pu survenir depuis",
  'ecran.panneau-interpretation.cette-lecture-ne-fonde-aucune-decision-tant-qu':
    "— cette lecture ne fonde aucune décision tant qu'une personne soignante ne l'a pas relue.",
  'ecran.panneau-interpretation.ce-qui-a-ete-observe': 'Ce qui a été observé',
  'ecran.panneau-interpretation.appui': 'Appui : {{appui}}',
  'ecran.panneau-interpretation.pistes-proposees-a-confirmer-par-examen':
    'Pistes proposées — à confirmer par examen clinique',
  'ecran.panneau-interpretation.a-verifier': 'À vérifier :',
  'ecran.panneau-interpretation.suites-proposees': 'Suites proposées',
  'ecran.panneau-interpretation.retenir-et-ouvrir-une-tache': 'Retenir et ouvrir une tâche',
  'ecran.panneau-interpretation.valider': 'Valider',
  'ecran.panneau-interpretation.corriger': 'Corriger',
  'ecran.panneau-interpretation.ecarter': 'Écarter',
  'ecran.panneau-interpretation.redigee-par-donnee-s-lue':
    'Rédigée par {{signature}} · {{sourcesLues}} donnée(s) lue(s) du {{fenetreDebut}} au {{fenetreFin}}',
  'ecran.panneau-interpretation.decision-de-consentement-consignee': 'Décision de consentement consignée.',
  'ecran.panneau-interpretation.lecture-produite-elle-attend-votre-revue':
    'Lecture produite. Elle attend votre revue.',
  'ecran.panneau-interpretation.la-lecture-n-a-pas-pu-etre-produite': "La lecture n'a pas pu être produite.",
  'ecran.panneau-interpretation.que-corrigez-vous-dans-cette-lecture': 'Que corrigez-vous dans cette lecture ?',
  'ecran.panneau-interpretation.pourquoi-ecartez-vous-cette-lecture': 'Pourquoi écartez-vous cette lecture ?',
  'ecran.panneau-interpretation.revue-enregistree': 'Revue enregistrée.',
  'ecran.panneau-interpretation.avait-deja-ete-retenue-la-tache-existe':
    '« {{libelle}} » avait déjà été retenue : la tâche existe.',
  'ecran.panneau-interpretation.tache-ouverte': 'Tâche ouverte : « {{tache}} ».',
  'ecran.panneau-interpretation.tache-deja-ouverte': 'Tâche déjà ouverte.',
  'ecran.panneau-interpretation.tache-ouverte-2': 'Tâche ouverte.',
  'ecran.panneau-interpretation.motif-de-la-revue': 'Motif',
} as const;
