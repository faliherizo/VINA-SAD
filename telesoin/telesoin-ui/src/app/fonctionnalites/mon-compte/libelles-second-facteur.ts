/**
 * Libellés de `second-facteur.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SECOND_FACTEUR = {
  'ecran.second-facteur.second-facteur-d-authentification': "Second facteur d'authentification",
  'ecran.second-facteur.un-code-a-six-chiffres-changeant-toutes':
    "Un code à six chiffres, changeant toutes les trente secondes, s'ajoute à votre mot de passe. Il se lit dans une application d'authentification, sur votre téléphone, et",
  'ecran.second-facteur.ne-demande-aucun-reseau': 'ne demande aucun réseau',
  'ecran.second-facteur.il-fonctionne-la-ou-le-cellulaire-ne-passe-pas':
    '— il fonctionne là où le cellulaire ne passe pas.',
  'ecran.second-facteur.activer-le-second-facteur': 'Activer le second facteur',
  'ecran.second-facteur.scannez-le-code-qr':
    "Dans votre application d'authentification (Microsoft Authenticator, Google Authenticator…), ajoutez un compte et scannez ce code QR.",
  'ecran.second-facteur.code-qr-alternative':
    'Code QR de votre second facteur. La même clé figure en texte ci-dessous, pour la saisir à la main.',
  'ecran.second-facteur.lettres-o-et-i':
    'La clé ne contient que des lettres de A à Z et des chiffres de 2 à 7 : un « O » ou un « I » est une lettre, jamais un zéro ou un un. Dans Microsoft Authenticator, choisissez « Autre compte », puis « Entrer le code manuellement ».',
  'ecran.second-facteur.dans-votre-application-d-authentification':
    "Dans votre application d'authentification, ajoutez un compte et recopiez cette clé. Elle ne sera plus affichée ensuite.",
  'ecran.second-facteur.cle-a-recopier': 'Clé à recopier',
  'ecran.second-facteur.code-affiche-par-l-application': "Code affiché par l'application",
  'ecran.second-facteur.confirmer': 'Confirmer',
  'ecran.second-facteur.tant-que-vous-n-avez-pas-confirme-rien':
    "Tant que vous n'avez pas confirmé, rien ne change : vous vous connectez comme avant.",
  'ecran.second-facteur.le-second-facteur-est-actif-sur-votre-compte':
    'Le second facteur est actif sur votre compte. {{codesDeSecoursRestants}} code(s) de secours restant(s).',
  'ecran.second-facteur.renouveler-mes-codes-de-secours': 'Renouveler mes codes de secours',
  'ecran.second-facteur.retirer-le-second-facteur': 'Retirer le second facteur',
  'ecran.second-facteur.notez-ces-codes-maintenant': 'Notez ces codes maintenant.',
  'ecran.second-facteur.ils-ne-seront-plus-affiches-chacun-ne-sert-qu':
    "Ils ne seront plus affichés. Chacun ne sert qu'une fois, le jour où vous n'aurez pas votre téléphone.",
  'ecran.second-facteur.je-les-ai-notes': 'Je les ai notés',
} as const;
