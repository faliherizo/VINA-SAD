/**
 * Libellés de `remise-de-l-invitation.ts` et de `choix-de-la-remise.ts` (US-644), par clé du fichier de référence
 * `i18n/interface_fr.properties` (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le
 * serveur n'a pas rendu les libellés effectifs.
 */
export const LIBELLES_REMISE_DE_L_INVITATION = {
  'ecran.remise-de-l-invitation.legende-lien': "Comment la personne recevra-t-elle le lien d'activation ?",
  'ecran.remise-de-l-invitation.lien.en-personne': "À l'écran, maintenant : code QR à lire avec son téléphone",
  'ecran.remise-de-l-invitation.lien.lettre': 'Par une lettre imprimée, remise en main propre',
  'ecran.remise-de-l-invitation.lien.courriel': 'Par courriel, au courriel inscrit à la fiche',
  'ecran.remise-de-l-invitation.lien.texto': 'Par texto, au téléphone inscrit à la fiche',
  'ecran.remise-de-l-invitation.aide-lien-en-main-propre':
    'Le code de remise accompagne le lien : à l’écran, ou sur la même lettre.',
  'ecran.remise-de-l-invitation.aide-lien-a-distance':
    'Le lien part aux coordonnées déjà inscrites à la fiche. Pour en changer, corrigez d’abord la fiche.',
  'ecran.remise-de-l-invitation.legende-code': 'Comment le code de remise sera-t-il remis ?',
  'ecran.remise-de-l-invitation.code.en-personne': "En personne ou au téléphone, affiché une seule fois à l'écran",
  'ecran.remise-de-l-invitation.code.lettre': 'Par une lettre imprimée',
  'ecran.remise-de-l-invitation.code.texto': 'Par texto, au téléphone inscrit à la fiche',
  'ecran.remise-de-l-invitation.aide-code':
    'Le code ne voyage jamais avec le lien, ni par courriel : une boîte partagée ne doit pas suffire à ouvrir le compte.',
  'ecran.remise-de-l-invitation.legende-langue': 'Langue des messages envoyés',
  'ecran.remise-de-l-invitation.titre': 'Invitation émise pour {{qui}}',
  'ecran.remise-de-l-invitation.lien-envoye-par-courriel':
    'Le lien d’activation est parti par courriel, au courriel inscrit à la fiche.',
  'ecran.remise-de-l-invitation.lien-envoye-par-texto':
    'Le lien d’activation est parti par texto, au téléphone inscrit à la fiche.',
  'ecran.remise-de-l-invitation.code-envoye-par-texto':
    'Le code de remise est parti par texto, au téléphone inscrit à la fiche. Il ne sera pas affiché.',
  'ecran.remise-de-l-invitation.consigne-en-personne':
    "Montrez le code QR à la personne : elle le lit avec l'appareil photo de son téléphone. Dictez-lui ensuite le code. Ni l'un ni l'autre ne sera plus affiché.",
  'ecran.remise-de-l-invitation.consigne-lettre':
    'Imprimez la lettre et remettez-la en main propre. Le code ne sera plus affiché.',
  'ecran.remise-de-l-invitation.consigne-code-seul':
    'Remettez ce code en personne ou au téléphone, jamais par le canal du lien. Il ne sera plus affiché.',
  'ecran.remise-de-l-invitation.code': 'Code de remise',
  'ecran.remise-de-l-invitation.lien': "Lien d'activation",
  'ecran.remise-de-l-invitation.alternative-qr':
    "Code QR du lien d'activation : la personne le lit avec l'appareil photo de son téléphone",
  'ecran.remise-de-l-invitation.echeance': "Valide jusqu'au {{le}}",
  'ecran.remise-de-l-invitation.copier': 'Copier le code',
  'ecran.remise-de-l-invitation.code-copie': 'Code copié.',
  'ecran.remise-de-l-invitation.copie-impossible': "Le code n'a pas pu être copié : recopiez-le à la main.",
  'ecran.remise-de-l-invitation.imprimer': 'Imprimer la lettre',
  'ecran.remise-de-l-invitation.remise-faite': "J'ai remis l'invitation",
  'ecran.remise-de-l-invitation.fermer': 'Fermer',
  'ecran.remise-de-l-invitation.lettre-titre': 'Votre invitation au portail VINA Télésoin',
  'ecran.remise-de-l-invitation.lettre-introduction':
    'Votre équipe de soins vous invite à ouvrir votre compte au portail VINA Télésoin. Gardez cette lettre pour vous.',
  'ecran.remise-de-l-invitation.lettre-etape-lien':
    "Ouvrez le lien ci-dessous, ou lisez le code QR avec l'appareil photo de votre téléphone.",
  'ecran.remise-de-l-invitation.lettre-etape-lien-courriel': 'Ouvrez le lien reçu par courriel.',
  'ecran.remise-de-l-invitation.lettre-etape-lien-texto': 'Ouvrez le lien reçu par texto.',
  'ecran.remise-de-l-invitation.lettre-etape-code': 'Saisissez le code de remise ci-dessous et votre date de naissance.',
  'ecran.remise-de-l-invitation.lettre-etape-mot-de-passe':
    'Notez l’identifiant que le portail vous attribue, puis choisissez votre mot de passe.',
  'ecran.remise-de-l-invitation.lettre-prudence':
    'Personne de votre équipe ne vous demandera ce code ni votre mot de passe. Si vous ne l’attendiez pas, détruisez cette lettre.',
} as const;
