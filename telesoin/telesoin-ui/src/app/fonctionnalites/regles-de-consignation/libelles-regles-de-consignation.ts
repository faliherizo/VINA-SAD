/**
 * Libellés de `regles-de-consignation.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_REGLES_DE_CONSIGNATION = {
  'ecran.regles-de-consignation.regles-de-consignation': 'Règles de consignation',
  'ecran.regles-de-consignation.qui-peut-consigner-chaque-type-de-note-chaque':
    "Qui peut consigner chaque type de note, chaque formulaire clinique, chaque type de plan d'intervention, chaque paramètre mesuré et chaque volet du dossier de santé (problèmes, allergies, médication, consultations), selon son champ d'exercice, et si leur correction exige un motif. Sans règle, la permission de consigner suffit et le motif est exigé.",
  'ecran.regles-de-consignation.regles-definies': 'Règles définies',
  'ecran.regles-de-consignation.aucune-regle-definie-chaque-type-suit-la-regle':
    'Aucune règle définie : chaque type suit la règle par défaut.',
  'ecran.regles-de-consignation.tous-les-champs-d-exercice': 'tous les champs d’exercice',
  'ecran.regles-de-consignation.motif-de-correction-exige':
    '{{libelleDeLaNature}} · {{regle}} · motif de correction exigé',
  'ecran.regles-de-consignation.motif-de-correction-facultatif':
    '{{libelleDeLaNature}} · {{regle}} · motif de correction facultatif',
  'ecran.regles-de-consignation.definie': 'Définie par {{definiePar}} le {{definieA}}',
  'ecran.regles-de-consignation.definir-une-regle': 'Définir une règle',
  'ecran.regles-de-consignation.type-d-information': "Type d'information",
  'ecran.regles-de-consignation.choisir': 'Choisir…',
  'ecran.regles-de-consignation.aucune-valeur-offerte-pour-cette-categorie':
    "Aucune valeur offerte pour cette catégorie : publiez d'abord le formulaire, ou activez le type.",
  'ecran.regles-de-consignation.seules-les-valeurs-du-catalogue':
    "Seules les valeurs du catalogue de l'établissement se règlent.",
  'ecran.regles-de-consignation.champs-d-exercice-autorises-aucun-coche-tous':
    "Champs d'exercice autorisés (aucun coché : tous)",
  'ecran.regles-de-consignation.toute-correction-exige-un-motif': 'Toute correction exige un motif',
  'ecran.regles-de-consignation.enregistrer-la-regle': 'Enregistrer la règle',
  'ecran.regles-de-consignation.champs-d-exercice-d-un-compte': "Champs d'exercice d'un compte",
  'ecran.regles-de-consignation.le-champ-d-exercice-est-reconnu':
    "Le champ d'exercice est reconnu par l'établissement, jamais déclaré par la personne : la profession de son profil ne donne aucun droit.",
  'ecran.regles-de-consignation.identifiant-du-compte': 'Identifiant du compte',
  'ecran.regles-de-consignation.afficher': 'Afficher',
  'ecran.regles-de-consignation.champs': 'Champs de {{compte}}',
  'ecran.regles-de-consignation.aucun-champ-d-exercice-reconnu-a-ce-compte':
    "Aucun champ d'exercice reconnu à ce compte.",
  'ecran.regles-de-consignation.valeur-desactivee': '(valeur désactivée)',
  'ecran.regles-de-consignation.retirer-le-champ': 'Retirer le champ {{champ}} à {{compte}}',
  'ecran.regles-de-consignation.retirer': 'Retirer',
  'ecran.regles-de-consignation.champ-a-reconnaitre': 'Champ à reconnaître',
  'ecran.regles-de-consignation.reconnaitre-ce-champ': 'Reconnaître ce champ',
  'ecran.regles-de-consignation.registre': 'Registre',
  'ecran.regles-de-consignation.registre-des-champs': 'Registre des champs de {{compte}}',
  'ecran.regles-de-consignation.attribue': 'Attribué : {{champ}} — par {{par}}, le {{le}}',
  'ecran.regles-de-consignation.retire': 'Retiré : {{champ}} — par {{par}}, le {{le}}',
  'ecran.regles-de-consignation.regle-de-consignation-enregistree': 'Règle de consignation enregistrée.',
  'ecran.regles-de-consignation.champs-de-affiches': 'Champs de {{compte}} affichés.',
  'ecran.regles-de-consignation.champ-d-exercice-reconnu': 'Champ d’exercice reconnu.',
  'ecran.regles-de-consignation.champ-retire': 'Champ « {{libelle}} » retiré.',
  'ecran.regles-de-consignation.type-de-note': 'Type de note',
  'ecran.regles-de-consignation.formulaire-clinique': 'Formulaire clinique',
  'ecran.regles-de-consignation.type-de-plan-d-intervention': 'Type de plan d’intervention',
  'ecran.regles-de-consignation.parametre-mesure': 'Paramètre mesuré',
  'ecran.regles-de-consignation.problemes-de-sante': 'Problèmes de santé',
  'ecran.regles-de-consignation.allergies': 'Allergies',
  'ecran.regles-de-consignation.medication': 'Médication',
  'ecran.regles-de-consignation.consultations': 'Consultations',
  'ecran.regles-de-consignation.administration-de-medicament': 'Administration de médicaments (acte délégué, par voie)',
  'ecran.regles-de-consignation.suivi-de-la-medication': 'Suivi infirmier de la médication',
} as const;
