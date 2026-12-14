/**
 * Libellés de `activation.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). Préfixés « ecran.connexion. » : l'écran est public, et le serveur ne sert avant la
 * connexion que les libellés de ce préfixe (ADR-0120).
 */
export const LIBELLES_ACTIVATION = {
  'ecran.connexion.activation.titre': 'Activer votre compte',
  'ecran.connexion.activation.introduction':
    'Saisissez le code de remise que votre équipe de soins vous a donné et la date de naissance de la personne suivie, puis choisissez votre mot de passe.',
  'ecran.connexion.activation.introduction-sans-code':
    'Vous avez demandé l’accès au portail : saisissez votre date de naissance et choisissez votre mot de passe. Vous activerez ensuite un second facteur, obligatoire pour ce compte.',
  'ecran.connexion.activation.lien-absent':
    "Ce lien d'activation est incomplet. Ouvrez de nouveau le lien reçu, au complet, ou demandez une nouvelle invitation à votre équipe de soins.",
  'ecran.connexion.activation.code-de-remise': 'Code de remise',
  'ecran.connexion.activation.code-de-remise.aide':
    'Huit lettres et chiffres, remis par votre équipe de soins. Les espaces et les tirets sont ignorés.',
  'ecran.connexion.activation.date-de-naissance': 'Date de naissance de la personne suivie',
  'ecran.connexion.activation.date-de-naissance.aide': "Un proche aidant saisit celle de la personne qu'il accompagne.",
  'ecran.connexion.activation.mot-de-passe': 'Mot de passe choisi',
  'ecran.connexion.activation.confirmation': 'Confirmez le mot de passe',
  'ecran.connexion.activation.criteres': 'Votre mot de passe',
  'ecran.connexion.activation.critere.longueur': 'Au moins {{minimum}} caractères ({{saisis}} saisis)',
  'ecran.connexion.activation.critere.concordance': 'La confirmation est identique au mot de passe',
  'ecran.connexion.activation.critere.fait': 'Fait :',
  'ecran.connexion.activation.critere.a-faire': 'À faire :',
  'ecran.connexion.activation.criteres.etablissement':
    "Votre établissement peut exiger davantage : il vous le dira à l'envoi.",
  'ecran.connexion.activation.activer': 'Activer mon compte',
  'ecran.connexion.activation.activation-en-cours': 'Activation…',
  'ecran.connexion.activation.refus':
    'Activation impossible. Vérifiez que vous avez ouvert le lien le plus récent, puis le code de remise et la date de naissance. Après cinq essais, ou si le lien a expiré, demandez une nouvelle invitation à votre équipe de soins.',
  'ecran.connexion.activation.trop-d-essais':
    "Trop d'essais depuis cet appareil. Attendez quelques minutes, puis réessayez.",
  'ecran.connexion.activation.injoignable':
    'Le service est momentanément injoignable. Réessayez dans quelques minutes.',
  'ecran.connexion.activation.second-facteur.titre': 'Protégez votre compte par un second facteur',
  'ecran.connexion.activation.second-facteur.impose':
    "Votre établissement exige un second facteur : à chaque connexion, un code à six chiffres de votre téléphone s'ajoutera au mot de passe.",
  'ecran.connexion.activation.second-facteur.propose':
    "Recommandé : à chaque connexion, un code à six chiffres de votre téléphone s'ajoutera au mot de passe. Vous pourrez aussi l'activer plus tard, dans « Mon compte ».",
  'ecran.connexion.activation.second-facteur.commencer': 'Activer le second facteur',
  'ecran.connexion.activation.second-facteur.plus-tard': 'Plus tard',
  'ecran.connexion.activation.second-facteur.scanner':
    "Scannez ce code avec votre application d'authentification, ou recopiez la clé.",
  'ecran.connexion.activation.second-facteur.image': "Code QR à scanner avec l'application d'authentification",
  'ecran.connexion.activation.second-facteur.cle': 'Clé :',
  'ecran.connexion.activation.second-facteur.code': "Code à six chiffres affiché par l'application",
  'ecran.connexion.activation.second-facteur.confirmer': 'Confirmer',
  'ecran.connexion.activation.second-facteur.code-refuse':
    "Ce code ne correspond pas. Vérifiez l'heure de votre téléphone, puis saisissez le code affiché.",
  'ecran.connexion.activation.second-facteur.session-close':
    "Le délai pour activer le second facteur est passé. Connectez-vous : vous pourrez l'activer dans « Mon compte », ou votre établissement vous le demandera.",
  'ecran.connexion.activation.codes-de-secours': 'Vos codes de secours',
  'ecran.connexion.activation.codes-de-secours.aide':
    'Notez-les en lieu sûr : chacun remplace une fois le code du téléphone, si vous le perdez. Ils ne seront plus montrés.',
  'ecran.connexion.activation.codes-de-secours.notes': 'Je les ai notés',
  'ecran.connexion.activation.termine.titre': 'Votre compte est ouvert',
  'ecran.connexion.activation.termine.identifiant': 'Votre identifiant de connexion :',
  'ecran.connexion.activation.termine.aide':
    "Notez-le : c'est lui, avec votre mot de passe, qui vous connecte. Il ne vous nomme pas, pour protéger votre vie privée.",
  'ecran.connexion.activation.termine.connexion': 'Aller à la connexion',
  'ecran.connexion.activation.voie': 'Comment voulez-vous vous connecter?',
  'ecran.connexion.activation.voie.mot-de-passe': 'Avec un mot de passe que je choisis',
  'ecran.connexion.activation.voie.identite-numerique': 'Avec l’identité numérique',
  'ecran.connexion.activation.voie.identite-numerique.aide':
    'Vous vous authentifierez sur le site du service d’identité numérique; votre compte y sera lié, et vous vous connecterez ensuite par ce service, sans mot de passe ici.',
  'ecran.connexion.activation.activer-avec-l-identite-numerique': 'Activer avec l’identité numérique',
  'ecran.connexion.activation.identite-numerique.activee':
    'Votre compte est ouvert et lié à votre identité numérique. Pour vous connecter, choisissez « Se connecter avec » le service d’identité numérique sur la page de connexion.',
  'ecran.connexion.activation.identite-numerique.garantie-insuffisante':
    'Le niveau de garantie de votre identité numérique ne suffit pas pour ce service : votre compte n’a pas été activé.',
  'ecran.connexion.activation.identite-numerique.deja-liee':
    'Cette identité numérique est déjà liée à un compte de l’établissement, ou ce compte à une autre identité : rien n’a été modifié.',
  'ecran.connexion.activation.identite-numerique.non-offerte':
    'Votre établissement n’offre pas l’identité numérique. Activez votre compte en choisissant un mot de passe.',
  'ecran.connexion.activation.identite-numerique.refus':
    'Le service d’identité numérique n’a pas confirmé votre identité : votre compte n’a pas été activé.',
  'ecran.connexion.activation.identite-numerique.reprendre':
    'Ouvrez de nouveau le lien d’activation reçu pour réessayer, ou pour choisir un mot de passe.',
} as const;
