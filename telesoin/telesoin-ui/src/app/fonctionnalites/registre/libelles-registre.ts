/**
 * Libellés de `registre.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_REGISTRE = {
  'ecran.registre.usagers': 'Usagers',
  'ecran.registre.rechercher-une-personne-suivie-en-inscrire':
    'Rechercher une personne suivie, en inscrire une, ou en importer plusieurs — depuis le dossier clinique ou depuis un fichier.',
  'ecran.registre.fiches-au-registre': 'Fiches au registre',
  'ecran.registre.l-inscription-d-un-usager-a-la-main-depuis':
    "L'inscription d'un usager — à la main, depuis le dossier clinique ou depuis un fichier — est réservée aux agents d'inscription. Vous pouvez consulter le registre et y rechercher une personne.",
  'ecran.registre.voies-d-entree-d-une-fiche': "Voies d'entrée d'une fiche",
  'ecran.registre.rechercher-par-nom-ou-numero-d-assurance': "Rechercher par nom ou numéro d'assurance maladie",
  'ecran.registre.nom-prenom-ou-numero-d-assurance-maladie': "Nom, prénom ou numéro d'assurance maladie",
  'ecran.registre.dossiers-archives-seulement': 'Dossiers archivés seulement',
  'ecran.registre.fermer-le-formulaire': 'Fermer le formulaire',
  'ecran.registre.nouvelle-fiche': 'Nouvelle fiche',
  'ecran.registre.numero-d-assurance-maladie': "Numéro d'assurance maladie",
  'ecran.registre.ce-numero-ne-passe-pas-la-cle-de-controle':
    'Ce numéro ne passe pas la clé de contrôle. Vérifiez la saisie.',
  'ecran.registre.douze-caracteres-quatre-lettres-puis-huit':
    'Douze caractères : quatre lettres puis huit chiffres.',
  'ecran.registre.nom-de-famille': 'Nom de famille',
  'ecran.registre.prenom': 'Prénom',
  'ecran.registre.date-de-naissance': 'Date de naissance',
  'ecran.registre.telephone': 'Téléphone',
  'ecran.registre.facultatif': 'Facultatif.',
  'ecran.registre.courriel': 'Courriel',
  'ecran.registre.creer-la-fiche': 'Créer la fiche',
  'ecran.registre.annuler': 'Annuler',
  'ecran.registre.aucune-fiche-ne-correspond-a-cette-recherche': 'Aucune fiche ne correspond à cette recherche.',
  'ecran.registre.le-registre-est-vide-inscrivez-une-personne':
    'Le registre est vide. Inscrivez une personne, ou importez-en depuis le dossier clinique ou un fichier.',
  'ecran.registre.le-registre-est-vide-un-agent-d-inscription':
    'Le registre est vide. Un agent d’inscription doit y inscrire les personnes suivies.',
  'ecran.registre.fiches-du-registre-des-usagers': 'Fiches du registre des usagers',
  'ecran.registre.personne': 'Personne',
  'ecran.registre.naissance': 'Naissance',
  'ecran.registre.coordonnees': 'Coordonnées',
  'ecran.registre.origine': 'Origine',
  'ecran.registre.chercher-au-dossier-clinique': 'Chercher au dossier clinique',
  'ecran.registre.chercher': 'Chercher',
  'ecran.registre.source': 'Source : {{source}}',
  'ecran.registre.aucune-identite-ne-correspond': 'Aucune identité ne correspond à cette recherche.',
  'ecran.registre.naissance-2': 'Naissance : {{dateDeNaissance}}',
  'ecran.registre.deja-au-registre': 'Déjà au registre',
  'ecran.registre.comparer': 'Comparer',
  'ecran.registre.examiner': 'Examiner',
  'ecran.registre.cherchez-une-personne-au-dossier-clinique':
    "Cherchez une personne au dossier clinique pour en rapatrier l'identité.",
  'ecran.registre.rapprochement': 'Rapprochement de {{nam}}',
  'ecran.registre.cette-personne-n-est-pas-encore-au-registre':
    "Cette personne n'est pas encore au registre. Le rapatriement créera sa fiche.",
  'ecran.registre.la-fiche-locale-et-le-dossier-clinique-disent':
    'La fiche locale et le dossier clinique disent la même chose. Rien à arbitrer.',
  'ecran.registre.votre-equipe-a-pu-corriger-une-coordonnee':
    "Votre équipe a pu corriger une coordonnée que le dossier clinique n'a pas encore. Rapatrier écrase la valeur locale : la comparaison est faite champ par champ, avant le geste.",
  'ecran.registre.ecarts-entre-le-dossier-clinique-et-la-fiche':
    'Écarts entre le dossier clinique et la fiche locale',
  'ecran.registre.champ': 'Champ',
  'ecran.registre.dossier-clinique': 'Dossier clinique',
  'ecran.registre.fiche-locale': 'Fiche locale',
  'ecran.registre.rapatrier-et-ecraser-les-ecarts': 'Rapatrier et écraser les écarts',
  'ecran.registre.rapatrier-au-registre': 'Rapatrier au registre',
  'ecran.registre.renoncer': 'Renoncer',
  'ecran.registre.un-fichier-separe-par-des-points-virgules':
    "Un fichier séparé par des points-virgules, des virgules ou des tabulations. La première ligne porte les noms de colonnes. Les accents d'un export de tableur Windows sont lus sans conversion préalable.",
  'ecran.registre.colonnes-reconnues': 'Colonnes reconnues',
  'ecran.registre.premiere-ligne': 'Première ligne',
  'ecran.registre.fichier-d-usagers': "Fichier d'usagers",
  'ecran.registre.une-ligne-par-personne-le-numero-d-assurance':
    "Une ligne par personne. Le numéro d'assurance maladie sert de clé : relancer le même fichier ne crée pas de doublon.",
  'ecran.registre.lecture-du-fichier': 'Lecture du fichier…',
  'ecran.registre.compte-rendu-de-l-import': "Compte rendu de l'import",
  'ecran.registre.lignes-lues': 'Lignes lues',
  'ecran.registre.fiches-creees': 'Fiches créées',
  'ecran.registre.lignes-refusees': 'Lignes refusées',
  'ecran.registre.lignes-refusees-et-motif-du-refus': 'Lignes refusées et motif du refus',
  'ecran.registre.ligne': 'Ligne',
  'ecran.registre.motif-du-refus': 'Motif du refus',
  'ecran.registre.fermer-le-compte-rendu': 'Fermer le compte rendu',
  'ecran.registre.registre': 'Registre',
  'ecran.registre.fichier': 'Fichier',
  'ecran.registre.personne-encore-inconnue-du-registre': 'Personne encore inconnue du registre',
  'ecran.registre.aucun-ecart-avec-le-dossier-clinique': 'Aucun écart avec le dossier clinique',
  'ecran.registre.ecarts-a-arbitrer-avant-le-rapatriement': 'Écarts à arbitrer avant le rapatriement',
  'ecran.registre.index-patient': 'Index patient',
} as const;
