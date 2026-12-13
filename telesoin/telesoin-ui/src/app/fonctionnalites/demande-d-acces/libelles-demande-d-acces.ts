/**
 * Libellés de `demande-d-acces.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). Préfixés « ecran.connexion. » : l'écran est public, et le serveur ne sert avant la
 * connexion que les libellés de ce préfixe (ADR-0120).
 */
export const LIBELLES_DEMANDE_D_ACCES = {
  'ecran.connexion.demande-d-acces.titre': "Demander l'accès au portail",
  'ecran.connexion.demande-d-acces.introduction':
    'Vous êtes suivi par un établissement et souhaitez consulter votre dossier à distance? Remplissez ce formulaire. Votre demande n’ouvre aucun compte : votre établissement la vérifie d’abord.',
  'ecran.connexion.demande-d-acces.obligatoires': 'Tous les champs sont obligatoires.',
  'ecran.connexion.demande-d-acces.etablissement': 'Établissement qui vous suit',
  'ecran.connexion.demande-d-acces.etablissement.choisir': 'Choisissez votre établissement',
  'ecran.connexion.demande-d-acces.etablissements-indisponibles':
    'La liste des établissements ne peut pas être lue pour le moment. Réessayez plus tard.',
  'ecran.connexion.demande-d-acces.prenom': 'Prénom',
  'ecran.connexion.demande-d-acces.nom': 'Nom de famille',
  'ecran.connexion.demande-d-acces.date-de-naissance': 'Date de naissance',
  'ecran.connexion.demande-d-acces.courriel': 'Adresse courriel',
  'ecran.connexion.demande-d-acces.courriel.aide':
    'Celle que votre établissement a inscrite à votre dossier : le lien ne part jamais à une autre adresse.',
  'ecran.connexion.demande-d-acces.accord':
    'J’accepte que mes renseignements de santé me soient accessibles à distance par le portail VINA Télésoin.',
  'ecran.connexion.demande-d-acces.accord.aide':
    'Votre accord est consigné à votre dossier. Vous pourrez le retirer en tout temps auprès de votre équipe de soins.',
  'ecran.connexion.demande-d-acces.site-web': 'Ne pas remplir ce champ',
  'ecran.connexion.demande-d-acces.envoyer': 'Envoyer ma demande',
  'ecran.connexion.demande-d-acces.envoi-en-cours': 'Envoi en cours…',
  'ecran.connexion.demande-d-acces.verification':
    'Vérification de votre appareil, puis envoi : quelques secondes.',
  'ecran.connexion.demande-d-acces.erreurs':
    'La demande n’est pas complète : corrigez les champs signalés.',
  'ecran.connexion.demande-d-acces.erreur.etablissement': 'Choisissez l’établissement qui vous suit.',
  'ecran.connexion.demande-d-acces.erreur.prenom': 'Saisissez votre prénom.',
  'ecran.connexion.demande-d-acces.erreur.nom': 'Saisissez votre nom de famille.',
  'ecran.connexion.demande-d-acces.erreur.date-de-naissance':
    'Saisissez votre date de naissance, qui doit être passée.',
  'ecran.connexion.demande-d-acces.erreur.courriel':
    'Saisissez une adresse courriel complète, par exemple nom@exemple.ca.',
  'ecran.connexion.demande-d-acces.erreur.accord':
    'Cochez la case d’accord : sans votre accord explicite, aucun accès au portail ne peut être ouvert.',
  'ecran.connexion.demande-d-acces.refus-saisie':
    'Votre demande n’a pas pu être lue. Vérifiez chaque champ, puis envoyez-la de nouveau.',
  'ecran.connexion.demande-d-acces.trop-d-essais':
    'Trop de demandes depuis cet appareil. Patientez quelques minutes avant de réessayer.',
  'ecran.connexion.demande-d-acces.injoignable':
    'Le service ne répond pas pour le moment. Votre demande n’est pas partie : réessayez plus tard.',
  'ecran.connexion.demande-d-acces.recue.titre': 'Demande reçue',
  'ecran.connexion.demande-d-acces.recue':
    'Si les renseignements concordent avec votre dossier, vous recevrez un courriel à l’adresse inscrite à votre dossier. Sinon, votre établissement communiquera avec vous pour vérifier votre identité.',
  'ecran.connexion.demande-d-acces.recue.aide':
    'Le lien reçu par courriel vous demandera votre date de naissance, puis d’activer un second facteur pour protéger votre compte.',
  'ecran.connexion.demande-d-acces.retour': 'Retour à la connexion',
  'ecran.connexion.mot-de-passe-oublie.titre': 'Mot de passe oublié',
  'ecran.connexion.mot-de-passe-oublie.introduction':
    'Vous avez oublié le mot de passe de votre compte du portail? Remplissez ce formulaire : votre établissement vérifie d’abord votre identité. Ce formulaire ne réinitialise pas votre second facteur : pour un téléphone perdu, communiquez avec votre équipe de soins.',
  'ecran.connexion.mot-de-passe-oublie.recue':
    'Si les renseignements concordent avec votre dossier, vous recevrez un nouveau lien d’activation à l’adresse courriel inscrite à votre dossier. Sinon, votre établissement communiquera avec vous pour vérifier votre identité.',
  'ecran.connexion.mot-de-passe-oublie.recue.aide':
    'Le nouveau lien vous demandera votre date de naissance et vous fera choisir un nouveau mot de passe. Votre identifiant de connexion ne change pas.',
} as const;
