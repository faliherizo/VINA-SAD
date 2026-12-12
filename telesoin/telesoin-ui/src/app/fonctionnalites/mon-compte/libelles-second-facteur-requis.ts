/**
 * Libellés de `second-facteur-requis.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_SECOND_FACTEUR_REQUIS = {
  'ecran.second-facteur-requis.activez-votre-second-facteur': 'Activez votre second facteur',
  'ecran.second-facteur-requis.votre-compte-donne-des-droits-etendus-ou-vous':
    "Votre compte donne des droits étendus, ou vous vous connectez sans passer par le service d'identités de votre établissement : un second facteur d'authentification y est obligatoire. Activez-le ci-dessous, puis continuez.",
  'ecran.second-facteur-requis.continuer-vers-l-application': "Continuer vers l'application",
  'ecran.second-facteur-requis.partenaire.obligatoire':
    "Votre compte de partenaire est géré par l'établissement, hors de son service d'identités : un second facteur d'authentification y est obligatoire. Activez-le maintenant; vous ne pourrez rien faire d'autre avant.",
  'ecran.second-facteur-requis.etapes':
    'Les étapes',
  'ecran.second-facteur-requis.etape.installer':
    "Installez sur votre téléphone une application d'authentification à codes temporaires, si vous n'en avez pas déjà une.",
  'ecran.second-facteur-requis.etape.activer':
    "Choisissez « Activer le second facteur », puis scannez le code QR avec l'application, ou recopiez la clé affichée.",
  'ecran.second-facteur-requis.etape.confirmer':
    "Saisissez le code à six chiffres que montre l'application, puis choisissez « Confirmer ».",
  'ecran.second-facteur-requis.etape.noter':
    'Notez vos codes de secours en lieu sûr : ils vous servent si vous perdez votre téléphone. Choisissez ensuite « Je les ai notés ».',
  'ecran.second-facteur-requis.continuer-apres-activation':
    'Le bouton pour continuer apparaît une fois le second facteur actif et vos codes de secours notés.',
} as const;
