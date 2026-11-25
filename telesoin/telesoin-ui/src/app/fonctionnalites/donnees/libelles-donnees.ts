/**
 * Libellés de `donnees.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_DONNEES = {
  'ecran.donnees.donnees-de-l-etablissement': "Données de l'établissement",
  'ecran.donnees.toutes-les-donnees-de-l-etablissement':
    "Toutes les données de l'établissement, à emporter librement dans un format ouvert, et le suivi des demandes de transmission de l'organisme.",
  'ecran.donnees.exporter-les-donnees': 'Exporter les données',
  'ecran.donnees.l-archive-zip-contient-chaque-table-identites':
    "L'archive ZIP contient chaque table — identités, dossiers, mesures, réponses, journal et paramétrage compris — en deux formats : un fichier CSV (UTF-8) pour le tableur, et le même en JSON Lines, qui garde les types (nombres, booléens, valeurs absentes, dates ISO 8601). S'y ajoutent le dictionnaire des données et un manifeste donnant, pour chaque fichier, son nombre de lignes et son empreinte SHA-256. Les secrets d'authentification n'en font pas partie; le dictionnaire dit pourquoi. L'export est journalisé.",
  'ecran.donnees.l-archive-sera-chiffree-pour-la-cle':
    "L'archive sera chiffrée pour la clé du destinataire d'empreinte",
  'ecran.donnees.fichier': '(fichier',
  'ecran.donnees.zip-gpg': '.zip.gpg',
  'ecran.donnees.aucune-cle-du-destinataire-n-est-enregistree':
    "Aucune clé du destinataire n'est enregistrée : l'archive sera exportée en clair.",
  'ecran.donnees.en-reponse-a-une-demande-facultatif': 'En réponse à une demande (facultatif)',
  'ecran.donnees.aucune-export-a-l-initiative': "Aucune — export à l'initiative de l'établissement",
  'ecran.donnees.delai': '{{objet}} — délai : {{echeance}}',
  'ecran.donnees.export-en-cours': 'Export en cours…',
  'ecran.donnees.exporter-toutes-les-donnees-zip-chiffre': 'Exporter toutes les données (ZIP chiffré)',
  'ecran.donnees.exporter-toutes-les-donnees-zip': 'Exporter toutes les données (ZIP)',
  'ecran.donnees.cle-publique-du-destinataire': 'Clé publique du destinataire',
  'ecran.donnees.enregistrez-la-cle-publique-openpgp':
    "Enregistrez la clé publique OpenPGP du destinataire que l'organisme désigne : chaque archive exportée ensuite est chiffrée pour elle (OpenPGP, AES-256 avec contrôle d'intégrité), et seul le détenteur de la clé privée l'ouvre, par exemple avec",
  'ecran.donnees.gpg-output-donnees-zip-decrypt-donnees-zip-gpg':
    'gpg --output donnees.zip --decrypt donnees.zip.gpg',
  'ecran.donnees.exige-rsa-d-au-moins-3072-bits-ou-courbe':
    ". Exigé : RSA d'au moins 3072 bits ou courbe elliptique d'au moins 256 bits. Ne collez jamais la clé privée.",
  'ecran.donnees.empreinte-de-la-cle-en-vigueur': 'Empreinte de la clé en vigueur',
  'ecran.donnees.algorithme': 'Algorithme',
  'ecran.donnees.bits': '{{algorithme}}, {{bits}} bits',
  'ecran.donnees.enregistree': 'Enregistrée',
  'ecran.donnees.le': 'le {{enregistreeA}} par {{enregistreePar}}',
  'ecran.donnees.aucune-cle-enregistree-l-archive-est-exportee':
    "Aucune clé enregistrée : l'archive est exportée en clair.",
  'ecran.donnees.nouvelle-cle-publique-remplace-la-cle': 'Nouvelle clé publique (remplace la clé en vigueur)',
  'ecran.donnees.cle-publique-openpgp-du-destinataire': 'Clé publique OpenPGP du destinataire',
  'ecran.donnees.du-debut-begin-pgp-public-key-block-a-la-ligne':
    'Du début « -----BEGIN PGP PUBLIC KEY BLOCK----- » à la ligne de fin, par exemple la sortie de',
  'ecran.donnees.gpg-armor-export': 'gpg --armor --export',
  'ecran.donnees.remplacer-la-cle': 'Remplacer la clé',
  'ecran.donnees.enregistrer-la-cle': 'Enregistrer la clé',
  'ecran.donnees.paquets-produits': 'Paquets produits',
  'ecran.donnees.la-plateforme-ne-conserve-pas-les-paquets':
    'La plateforme ne conserve pas les paquets. Pour vérifier un fichier reçu, comparez son empreinte SHA-256 (par exemple',
  'ecran.donnees.shasum-a-256-fichier-zip': 'shasum -a 256 fichier.zip',
  'ecran.donnees.a-celle-inscrite-ici-celle-du-fichier-chiffre':
    ") à celle inscrite ici : celle du fichier chiffré avant de le déchiffrer, celle de l'archive après.",
  'ecran.donnees.aucun-paquet-produit-pour-l-instant': "Aucun paquet produit pour l'instant.",
  'ecran.donnees.par': 'par {{produitPar}}',
  'ecran.donnees.ligne-s-fichier': '{{lignes}} ligne(s), {{fichiers}} fichier(s), {{kilooctets}}',
  'ecran.donnees.remis-pour-une-demande': 'Remis pour une demande',
  'ecran.donnees.empreinte-de-l-archive': "Empreinte de l'archive :",
  'ecran.donnees.chiffree': 'Chiffrée',
  'ecran.donnees.pour-la-cle': 'pour la clé',
  'ecran.donnees.fichier-chiffre-de-empreinte': '; fichier chiffré de {{kilooctets}}, empreinte',
  'ecran.donnees.remise-en-clair-aucune-cle-du-destinataire':
    "Remise en clair : aucune clé du destinataire n'était enregistrée.",
  'ecran.donnees.manifeste-fichiers-schema': 'Manifeste ({{fichiers}} fichiers, schéma {{versionDuSchema}})',
  'ecran.donnees.fichiers-du-paquet': 'Fichiers du paquet du {{produitA}}',
  'ecran.donnees.fichier-2': 'Fichier',
  'ecran.donnees.lignes': 'Lignes',
  'ecran.donnees.octets': 'Octets',
  'ecran.donnees.empreinte-sha-256': 'Empreinte SHA-256',
  'ecran.donnees.demandes-de-transmission': 'Demandes de transmission',
  'ecran.donnees.contrat-10-23-03-d-vi-l-organisme-obtient-ses':
    "Contrat, 10.23.03 d) vi) : l'organisme obtient ses renseignements, sans frais, dans le délai qu'il fixe. Consignez chaque demande reçue; la remise s'inscrit d'elle-même lorsque vous exportez en réponse.",
  'ecran.donnees.objet-de-la-demande': 'Objet de la demande',
  'ecran.donnees.recue': 'Reçue le',
  'ecran.donnees.delai-fixe-par-l-organisme': "Délai fixé par l'organisme",
  'ecran.donnees.consigner-la-demande': 'Consigner la demande',
  'ecran.donnees.aucune-demande-consignee': 'Aucune demande consignée.',
  'ecran.donnees.demandes-de-transmission-de-l-organisme': "Demandes de transmission de l'organisme",
  'ecran.donnees.objet': 'Objet',
  'ecran.donnees.delai-2': 'Délai',
  'ecran.donnees.situation': 'Situation',
  'ecran.donnees.remise': 'Remise',
  'ecran.donnees.cle-remplacee-empreinte': 'Clé remplacée. Empreinte : {{groupee}}.',
  'ecran.donnees.cle-enregistree-empreinte': 'Clé enregistrée. Empreinte : {{groupee}}.',
  'ecran.donnees.cle-du-destinataire-remplacee': 'Clé du destinataire remplacée.',
  'ecran.donnees.cle-du-destinataire-enregistree': 'Clé du destinataire enregistrée.',
  'ecran.donnees.donnees-exportees-empreinte-sha-256':
    "Données exportées : {{nom}}. Empreinte SHA-256 de l'archive : {{empreinte}}.",
  'ecran.donnees.donnees-exportees': 'Données exportées.',
  'ecran.donnees.la-remise-est-inscrite-au-registre': 'La remise est inscrite au registre des demandes.',
  'ecran.donnees.demande-consignee': 'Demande consignée.',
  'ecran.donnees.en-cours-echeance-aujourd-hui': 'En cours — échéance aujourd’hui',
  'ecran.donnees.en-cours-jour-s-restant': 'En cours — {{joursRestants}} jour(s) restant(s)',
  'ecran.donnees.delai-depasse-de-jour': 'Délai dépassé de {{joursRestants}} jour(s)',
  'ecran.donnees.remise-dans-le-delai': 'Remise dans le délai',
  'ecran.donnees.remise-en-retard': 'Remise en retard',
  'ecran.donnees.ko': '{{max}} Ko',
  'ecran.donnees.mo': '{{octets}} Mo',
  'ecran.donnees.cle-non-enregistree': "La clé n'a pas pu être enregistrée : vérifiez qu'elle est copiée en entier.",
} as const;
