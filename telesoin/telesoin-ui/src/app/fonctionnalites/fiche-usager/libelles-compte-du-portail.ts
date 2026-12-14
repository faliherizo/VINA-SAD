/**
 * Libellés de `compte-du-portail.ts`, par clé du fichier de référence `i18n/interface_fr.properties` (critère 1.2,
 * ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_COMPTE_DU_PORTAIL = {
  'ecran.compte-du-portail.titre': "Compte de l'usager",
  'ecran.compte-du-portail.aucun-compte': "Aucun compte n'est ouvert pour l'usager.",
  'ecran.compte-du-portail.identifiant': 'Identifiant de connexion',
  'ecran.compte-du-portail.etat': 'État du compte',
  'ecran.compte-du-portail.actif': 'Actif',
  'ecran.compte-du-portail.suspendu': 'Suspendu',
  'ecran.compte-du-portail.inactif': 'Inactif',
  'ecran.compte-du-portail.second-facteur': 'Second facteur',
  'ecran.compte-du-portail.second-facteur-configure': 'Configuré',
  'ecran.compte-du-portail.second-facteur-absent': 'Non configuré',
  'ecran.compte-du-portail.suspendu-depuis': 'Suspendu depuis le {{le}} : {{motif}}',
  'ecran.compte-du-portail.motif.fin-du-suivi': 'fin du suivi',
  'ecran.compte-du-portail.motif.deces': 'décès signalé',
  'ecran.compte-du-portail.motif.fusion-de-dossiers': 'fusion de dossiers',
  'ecran.compte-du-portail.motif.inaptitude': 'inaptitude consignée',
  'ecran.compte-du-portail.aide.fin-du-suivi':
    "Le compte a été suspendu après la clôture du dernier épisode. Il sera réactivé à la réinscription de l'usager.",
  'ecran.compte-du-portail.aide.deces':
    "Le décès de l'usager a été signalé par un système source : le compte est suspendu et ses invitations révoquées.",
  'ecran.compte-du-portail.aide.fusion-de-dossiers':
    "Le dossier a été versé dans un autre lors d'une fusion : l'usager se connecte par le compte du dossier conservé.",
  'ecran.compte-du-portail.aide.inaptitude':
    "Une inaptitude est consignée à la fiche : son représentant agit pour l'usager par son propre compte. La levée de l'inaptitude réactive le compte.",
  'ecran.compte-du-portail.reemettre': "Réémettre l'invitation",
  'ecran.compte-du-portail.aide-reemettre':
    "Pour un lien échu, un code perdu ou un mot de passe oublié : l'invitation précédente est révoquée et une nouvelle part.",
  'ecran.compte-du-portail.titre-reemettre': "Réémettre l'invitation de l'usager",
  'ecran.compte-du-portail.precision-reemettre':
    "L'invitation précédente cesse aussitôt de fonctionner. Si un compte est ouvert, il garde son identifiant et son second facteur : l'usager choisira un nouveau mot de passe à l'activation.",
  'ecran.compte-du-portail.confirmer-reemettre': 'Réémettre',
  'ecran.compte-du-portail.reinitialiser': 'Réinitialiser le second facteur',
  'ecran.compte-du-portail.titre-reinitialiser': 'Réinitialiser le second facteur',
  'ecran.compte-du-portail.precision-reinitialiser':
    "Vérifiez d'abord l'identité de l'usager. Le second facteur est retiré : l'usager en inscrira un nouveau à sa prochaine connexion. Le geste est journalisé.",
  'ecran.compte-du-portail.legende-verification': "Comment l'identité a-t-elle été vérifiée ?",
  'ecran.compte-du-portail.verification.en-personne': 'En personne',
  'ecran.compte-du-portail.verification.questions': 'Par les questions de récupération',
  'ecran.compte-du-portail.aide-questions-absentes': "L'usager n'a rédigé aucune question de récupération.",
  'ecran.compte-du-portail.piece-verifiee': "J'atteste avoir vu en personne une pièce d'identité avec photo de l'usager",
  'ecran.compte-du-portail.chargement-questions': 'Lecture des questions…',
  'ecran.compte-du-portail.reponse': 'Réponse donnée par l’usager',
  'ecran.compte-du-portail.confirmer-reinitialiser': 'Réinitialiser',
  'ecran.compte-du-portail.annuler': 'Annuler',
  'ecran.compte-du-portail.piece-non-attestee': "Attestez la vérification de la pièce d'identité.",
  'ecran.compte-du-portail.reponses-vides': 'Inscrivez chacune des réponses données par l’usager.',
  'ecran.compte-du-portail.second-facteur-reinitialise':
    "Second facteur réinitialisé. L'usager en inscrira un nouveau à sa prochaine connexion.",
} as const;
