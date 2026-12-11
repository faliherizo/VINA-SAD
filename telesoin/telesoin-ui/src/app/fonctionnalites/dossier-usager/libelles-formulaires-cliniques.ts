/**
 * Libellés de `formulaires-cliniques.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_FORMULAIRES_CLINIQUES = {
  'ecran.formulaires-cliniques.formulaires-cliniques': 'Formulaires cliniques',
  'ecran.formulaires-cliniques.saisies-en-cours': 'Saisies en cours',
  'ecran.formulaires-cliniques.version-enregistree-le-reponse':
    '{{titreDe}} (version {{numeroVersion}}) — enregistrée le {{modifieeA}}, {{nombreDeReponses}} réponse(s)',
  'ecran.formulaires-cliniques.reprendre-la-saisie': 'Reprendre la saisie {{titreDe}}',
  'ecran.formulaires-cliniques.reprendre': 'Reprendre',
  'ecran.formulaires-cliniques.version': '{{formulaire}} (version {{numeroVersion}})',
  'ecran.formulaires-cliniques.finaliser-la-fiche': 'Finaliser la fiche',
  'ecran.formulaires-cliniques.enregistrer-le-brouillon': 'Enregistrer le brouillon',
  'ecran.formulaires-cliniques.abandonner-la-saisie': 'Abandonner la saisie',
  'ecran.formulaires-cliniques.contexte-d-intervention': "Contexte d'intervention",
  'ecran.formulaires-cliniques.non-precise': 'Non précisé',
  'ecran.formulaires-cliniques.aucun-formulaire-de-l-intervenant':
    "Aucun formulaire de l'intervenant ne s'applique à cette situation. Le pilotage clinique en conçoit dans l'éditeur de questionnaires, destination « intervenant ».",
  'ecran.formulaires-cliniques.formulaire-a-remplir': 'Formulaire à remplir',
  'ecran.formulaires-cliniques.choisir': 'Choisir…',
  'ecran.formulaires-cliniques.ouvrir-la-saisie': 'Ouvrir la saisie',
  'ecran.formulaires-cliniques.fiches-remplies': 'Fiches remplies',
  'ecran.formulaires-cliniques.aucune-fiche-remplie-pour-cette-personne':
    'Aucune fiche remplie pour cette personne.',
  'ecran.formulaires-cliniques.version-2': 'version {{numeroVersion}} · {{rempliA}} · {{auteur}}',
  'ecran.formulaires-cliniques.prerempli-depuis': '(prérempli depuis : {{origine}})',
  'ecran.formulaires-cliniques.non-precise-facultatif-pour-ce-formulaire':
    'non précisé (facultatif pour ce formulaire)',
  'ecran.formulaires-cliniques.corrige-une-fiche-anterieure-qui-demeure':
    'Corrige une fiche antérieure, qui demeure lisible. Motif : {{motifCorrection}}',
  'ecran.formulaires-cliniques.corrigee-par-une-fiche-plus-recente-elle':
    'Corrigée par une fiche plus récente; elle demeure lisible telle quelle.',
  'ecran.formulaires-cliniques.corriger': 'Corriger « {{fiche}} »',
  'ecran.formulaires-cliniques.motif-de-la-correction-obligatoire': 'Motif de la correction (obligatoire)',
  'ecran.formulaires-cliniques.motif-de-la-correction-facultatif': 'Motif de la correction (facultatif)',
  'ecran.formulaires-cliniques.la-correction-est-une-fiche-nouvelle-liee':
    'La correction est une fiche nouvelle, liée à celle-ci, avec votre nom, la date, l’heure et le motif. La fiche d’origine n’est pas modifiée.',
  'ecran.formulaires-cliniques.enregistrer-la-correction': 'Enregistrer la correction',
  'ecran.formulaires-cliniques.renoncer-a-la-correction': 'Renoncer à la correction',
  'ecran.formulaires-cliniques.corriger-la-fiche': 'Corriger la fiche {{fiche}} du {{rempliA}}',
  'ecran.formulaires-cliniques.corriger-cette-fiche': 'Corriger cette fiche',
  'ecran.formulaires-cliniques.version-retiree-la-correction-garde-la-version':
    'Cette fiche a été remplie sur la version {{numeroVersion}}, qui n’est plus offerte : la correction se fait sur cette même version, et la fiche d’origine demeure lisible.',
  'ecran.formulaires-cliniques.signature-de-la-fiche': 'Signature de la fiche {{fiche}} du {{rempliA}}',
  'ecran.formulaires-cliniques.signature': 'Signature',
  'ecran.formulaires-cliniques.brouillon-ouvert-il-s-enregistre-au-fil':
    'Brouillon ouvert. Il s’enregistre au fil de la saisie.',
  'ecran.formulaires-cliniques.saisie-ouverte': 'Saisie « {{formulaire}} » ouverte.',
  'ecran.formulaires-cliniques.brouillon-repris-il-s-enregistre-au-fil':
    'Brouillon repris. Il s’enregistre au fil de la saisie.',
  'ecran.formulaires-cliniques.saisie-reprise': 'Saisie « {{formulaire}} » reprise.',
  'ecran.formulaires-cliniques.modifications-non-enregistrees': 'Modifications non enregistrées…',
  'ecran.formulaires-cliniques.fiche-enregistree': 'Fiche « {{formulaire}} » enregistrée.',
  'ecran.formulaires-cliniques.saisie-abandonnee': 'Saisie « {{formulaire}} » abandonnée.',
  'ecran.formulaires-cliniques.oui': 'Oui',
  'ecran.formulaires-cliniques.non': 'Non',
  'ecran.formulaires-cliniques.le-motif-de-la-correction-est-obligatoire':
    'Le motif de la correction est obligatoire pour ce formulaire.',
  'ecran.formulaires-cliniques.fiche-corrigee-la-fiche-d-origine-demeure':
    'Fiche « {{fiche}} » corrigée. La fiche d’origine demeure lisible.',
  'ecran.formulaires-cliniques.fiche-corrigee': 'Fiche « {{fiche}} » corrigée.',
  'ecran.formulaires-cliniques.aucune-modification-a-enregistrer': 'Aucune modification à enregistrer.',
  'ecran.formulaires-cliniques.brouillon-enregistre': 'Brouillon enregistré à {{heure}}.',
  'ecran.formulaires-cliniques.le-brouillon-n-a-pas-pu-etre-enregistre-vos':
    'Le brouillon n’a pas pu être enregistré. Vos réponses restent à l’écran; réessayez.',
} as const;
