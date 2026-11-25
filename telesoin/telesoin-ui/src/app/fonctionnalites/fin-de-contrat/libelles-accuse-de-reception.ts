/**
 * Libellés de `accuse-de-reception.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_ACCUSE_DE_RECEPTION = {
  'ecran.accuse-de-reception.accuse-de-reception-fin-de-contrat': 'Accusé de réception — fin de contrat',
  'ecran.accuse-de-reception.a-l-expiration-du-contrat-le-fournisseur-remet':
    "À l'expiration du contrat, le fournisseur remet à l'organisme toutes ses données (Contrat 10.06). Accusez réception du paquet reçu : l'empreinte SHA-256 de l'archive prouve que c'est bien celui qui a été remis, et qu'il n'a pas été altéré en chemin.",
  'ecran.accuse-de-reception.reception-consignee-le-pour-au-nom':
    'Réception consignée le {{accuseA}} pour {{accuse}}, au nom de {{signataire}} ({{fonction}}).',
  'ecran.accuse-de-reception.code-de-l-etablissement': "Code de l'établissement",
  'ecran.accuse-de-reception.archive-recue-facultatif-calcule-l-empreinte':
    "Archive reçue (facultatif : calcule l'empreinte)",
  'ecran.accuse-de-reception.l-archive-reste-sur-votre-poste-seule':
    "L'archive reste sur votre poste : seule son empreinte est calculée ici.",
  'ecran.accuse-de-reception.empreinte-sha-256-de-l-archive': "Empreinte SHA-256 de l'archive",
  'ecran.accuse-de-reception.64-caracteres-hexadecimaux-sans-l-archive-ici':
    "64 caractères hexadécimaux. Sans l'archive ici :",
  'ecran.accuse-de-reception.shasum-a-256-archive-zip': 'shasum -a 256 archive.zip',
  'ecran.accuse-de-reception.macos-linux': '(macOS, Linux) ou',
  'ecran.accuse-de-reception.certutil-hashfile-archive-zip-sha256': 'certutil -hashfile archive.zip SHA256',
  'ecran.accuse-de-reception.windows': '(Windows).',
  'ecran.accuse-de-reception.votre-nom': 'Votre nom',
  'ecran.accuse-de-reception.votre-fonction': 'Votre fonction',
  'ecran.accuse-de-reception.accuser-reception': 'Accuser réception',
  'ecran.accuse-de-reception.accuse-refuse-verifiez-le-code-et-l-empreinte':
    'Accusé refusé. Vérifiez le code et l’empreinte.',
} as const;
