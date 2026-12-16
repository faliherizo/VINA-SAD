/**
 * Libellés de `parametres.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_PARAMETRES = {
  'ecran.parametres.parametres': 'Paramètres',
  'ecran.parametres.les-reglages-propres-a-votre-etablissement':
    "Les réglages propres à votre établissement. Une nouvelle valeur s'applique à partir de la date choisie — aujourd'hui au plus tôt — et l'ancienne reste à l'historique.",
  'ecran.parametres.en-vigueur': '{{cle}} — en vigueur :',
  'ecran.parametres.a-partir': 'À partir du',
  'ecran.parametres.fixer': 'Fixer',
  'ecran.parametres.a-venir': 'À venir :',
  'ecran.parametres.le': '{{cle}} = {{valeur}} le {{effectifDu}}',
  'ecran.parametres.historique': 'Historique ({{historique}})',
  'ecran.parametres.a-partir-2': ', à partir du {{effectifDu}} — {{auteur}}',
  'ecran.parametres.chargement': 'Chargement…',
  'ecran.parametres.aucun-parametre-pour-vos-modules': 'Aucun paramètre pour vos modules.',
  'ecran.parametres.de': 'De {{minimum}} à {{maximum}}.',
  'ecran.parametres.par-defaut': '{{bornes}}Par défaut : {{defaut}}.',
  'ecran.parametres.parametre-fixe': 'Paramètre fixé',
  'ecran.parametres.vaudra-a-partir': '{{cle}} vaudra {{valeur}} à partir du {{du}}.',
  'ecran.parametres.vaut': '{{cle}} vaut {{valeur}}.',
  'ecran.parametres.aucun': 'aucun',
  'ecran.parametres.oui': 'Oui',
  'ecran.parametres.non': 'Non',
  'ecran.parametres.choisissez': '— Choisissez —',
  'ecran.parametres.choix.avertissement': 'Avertissement',
  'ecran.parametres.choix.blocage': 'Blocage',
  'ecran.parametres.choix.non-declare': 'Non déclaré',
  'ecran.parametres.choix.entrepot-de-la-plateforme': 'Entrepôt de documents de la plateforme',
  'ecran.parametres.choix.entrepot-d-archives-dedie': "Entrepôt d'archives dédié",
  'ecran.parametres.choix.remise-hors-plateforme': 'Remise hors de la plateforme',
  'ecran.parametres.choix.plateforme': 'Selon la configuration de la plateforme',
  'ecran.parametres.choix.interne': 'Signature interne de Télésoin',
  'ecran.parametres.choix.vinasign': 'VinaSign',
  'ecran.parametres.choix.non-requis': 'Signature seule, sans horodatage',
  'ecran.parametres.choix.si-offert': "Horodaté si l'autorité d'horodatage répond",
  'ecran.parametres.choix.requis': 'Horodatage obligatoire',
  'ecran.parametres.choix.redirection': 'Rediriger vers le dossier conservé',
  'ecran.parametres.choix.vue-regroupee': 'Vue regroupée des dossiers fusionnés',
  'ecran.parametres.choix.propose': "Proposé : la personne choisit de l'activer",
  'ecran.parametres.choix.impose': 'Imposé : à activer avant la première connexion',
} as const;
