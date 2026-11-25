/**
 * Libellés de `integration.ts`, par clé du fichier de référence `i18n/interface_fr.properties`
 * (critère 1.2, ADR-0108). La valeur ici est la valeur livrée, montrée tant que le serveur n'a pas rendu les
 * libellés effectifs.
 */
export const LIBELLES_INTEGRATION = {
  'ecran.integration.connecter-un-appareil': 'Connecter un appareil',
  'ecran.integration.comment-une-mesure-part-d-un-appareil':
    "Comment une mesure part d'un appareil et arrive au dossier : protocole, format, adresse et authentification. Pour installer un modèle précis chez quelqu'un, la marche à suivre est sur sa fiche, à l'écran",
  'ecran.integration.objets-connectes': 'Objets connectés',
  'ecran.integration.sections-de-la-page': 'Sections de la page',
  'ecran.integration.les-deux-chemins': 'Les deux chemins',
  'ecran.integration.appairage': 'Appairage',
  'ecran.integration.deposer-une-trame': 'Déposer une trame',
  'ecran.integration.deposer-un-lot': 'Déposer un lot',
  'ecran.integration.reseau-d-une-passerelle': "Réseau d'une passerelle",
  'ecran.integration.console-d-essai': "Console d'essai",
  'ecran.integration.tables-de-reference': 'Tables de référence',
  'ecran.integration.description-openapi': 'Description OpenAPI',
  'ecran.integration.les-deux-chemins-d-entree': "Les deux chemins d'entrée",
  'ecran.integration.une-mesure-entre-par-l-une-de-deux-adresses':
    "Une mesure entre par l'une de deux adresses, et le choix n'est pas indifférent : il décide de qui affirme l'identité de la personne mesurée.",
  'ecran.integration.comparaison-des-deux-adresses-d-entree': "Comparaison des deux adresses d'entrée",
  'ecran.integration.adresse': 'Adresse',
  'ecran.integration.qui-l-appelle': "Qui l'appelle",
  'ecran.integration.qui-designe-l-usager': "Qui désigne l'usager",
  'ecran.integration.post-api-objets-connectes-trames': 'POST /api/objets-connectes/trames',
  'ecran.integration.un-appareil-une-passerelle-un-relais': 'Un appareil, une passerelle, un relais de fabricant',
  'ecran.integration.l-appairage': "L'appairage",
  'ecran.integration.a-partir-du-numero-de-serie-l-appelant':
    ", à partir du numéro de série. L'appelant ne fournit jamais l'usager — il ne le connaît pas, et ne doit pas pouvoir l'affirmer.",
  'ecran.integration.post-api-ingestion-mesures': 'POST /api/ingestion/mesures',
  'ecran.integration.un-systeme-deja-autorise-application':
    "Un système déjà autorisé : application de l'usager, saisie assistée en RI ou RPA, report de carnet, relais téléphonique",
  'ecran.integration.l-appelant': "L'appelant",
  'ecran.integration.qui-porte-la-responsabilite-de-l-identite':
    ", qui porte la responsabilité de l'identité transmise.",
  'ecran.integration.pourquoi-cette-separation': 'Pourquoi cette séparation.',
  'ecran.integration.un-appareil-qui-pourrait-nommer-la-personne':
    "Un appareil qui pourrait nommer la personne mesurée permettrait, en changeant un identifiant dans une trame, d'écrire une saturation au dossier de quelqu'un d'autre. Le numéro de série, lui, ne vaut que ce que l'appairage en dit — et l'appairage est un geste tracé, fait par une personne habilitée.",
  'ecran.integration.1-apparier-l-appareil': "1. Apparier l'appareil",
  'ecran.integration.l-appairage-lie-un-numero-de-serie':
    "L'appairage lie un numéro de série à une personne. Sans lui, une trame est reçue puis",
  'ecran.integration.ecartee': 'écartée',
  'ecran.integration.le-serveur-ne-devine-pas-a-qui-elle-appartient':
    ': le serveur ne devine pas à qui elle appartient.',
  'ecran.integration.reserve-aux-habilitations': 'Réservé aux habilitations',
  'ecran.integration.parc': 'parc',
  'ecran.integration.intervenant': 'intervenant',
  'ecran.integration.pilotage': 'pilotage',
  'ecran.integration.et': 'et',
  'ecran.integration.inscription': 'inscription',
  'ecran.integration.la-cloture-d-un-appairage-exige-un-motif':
    ". La clôture d'un appairage exige un motif — un appareil qui cesse d'émettre sans qu'on sache pourquoi est indiscernable d'un appareil en panne.",
  'ecran.integration.2-deposer-une-trame': '2. Déposer une trame',
  'ecran.integration.transport': 'Transport',
  'ecran.integration.https-port-443-sur-le-domaine':
    ": HTTPS, port 443, sur le domaine de l'établissement. Aucun autre port n'est ouvert — ni MQTT direct, ni port propriétaire. Une passerelle cellulaire ou un relais de fabricant traduit son protocole radio en cet appel.",
  'ecran.integration.la-charge-utile-est-transmise': 'La charge utile est transmise en',
  'ecran.integration.hexadecimal': 'hexadécimal',
  'ecran.integration.non-en-base64-elle-se-relit-octet-par-octet':
    ", non en base64 : elle se relit octet par octet quand on cherche pourquoi une trame n'a pas été décodée, ce que le base64 interdit. Les appareils qui n'émettent pas de binaire renseignent",
  'ecran.integration.champs': 'champs',
  'ecran.integration.a-la-place': 'à la place.',
  'ecran.integration.horodatage': 'Horodatage',
  'ecran.integration.recuea': 'recueA',
  'ecran.integration.est-l-heure-de-reception-l-heure': "est l'heure de réception. L'heure de",
  'ecran.integration.prise': 'prise',
  'ecran.integration.est-deduite-du-decodage-c-est-elle':
    "est déduite du décodage. C'est elle qui gouverne le rapprochement et l'évaluation des seuils — une passerelle qui revient en ligne après trois jours de coupure retransmet son tampon, et ses mesures s'inscrivent aux heures où elles ont réellement été prises.",
  'ecran.integration.deposer-un-lot-de-mesures-deja-decodees': 'Déposer un lot de mesures déjà décodées',
  'ecran.integration.cinq-cents-mesures-au-plus-par-lot-la-reponse':
    'Cinq cents mesures au plus par lot. La réponse est',
  'ecran.integration.202-accepted': '202 Accepted',
  'ecran.integration.et-rend-pour-chaque-mesure-l-occurrence':
    "et rend, pour chaque mesure, l'occurrence rapprochée, le nombre d'alertes engendrées et le délai de transmission — de quoi diagnostiquer une passerelle qui accumule du retard.",
  'ecran.integration.configurer-le-reseau-d-une-passerelle': "Configurer le réseau d'une passerelle",
  'ecran.integration.un-capteur-bluetooth-zigbee-ou-lorawan':
    'Un capteur Bluetooth, Zigbee ou LoRaWAN ne joint jamais le serveur lui-même : il parle à une',
  'ecran.integration.passerelle': 'passerelle',
  'ecran.integration.et-c-est-elle-qu-on-configure-un-appareil':
    ", et c'est elle qu'on configure. Un appareil cellulaire ou un relais de fabricant, lui, se configure directement.",
  'ecran.integration.adresse-du-serveur-un-nom-jamais-une-adresse':
    'Adresse du serveur — un nom, jamais une adresse IP',
  'ecran.integration.parametres-reseau-a-saisir-sur-la-passerelle':
    'Paramètres réseau à saisir sur la passerelle',
  'ecran.integration.parametre': 'Paramètre',
  'ecran.integration.valeur': 'Valeur',
  'ecran.integration.pourquoi': 'Pourquoi',
  'ecran.integration.adresse-de-depot': 'Adresse de dépôt',
  'ecran.integration.https-api-objets-connectes-trames': 'https://{{hote}}/api/objets-connectes/trames',
  'ecran.integration.le-certificat-est-delivre': 'Le certificat est délivré au',
  'ecran.integration.nom': 'nom',
  'ecran.integration.saisir-une-adresse-ip-fait-echouer':
    ": saisir une adresse IP fait échouer la validation TLS, et l'adresse change à chaque redéploiement.",
  'ecran.integration.port': 'Port',
  'ecran.integration.443-https': '443 (HTTPS)',
  'ecran.integration.aucun-autre-port-n-est-ouvert-vers': "Aucun autre port n'est ouvert vers la plateforme.",
  'ecran.integration.sortie-reseau': 'Sortie réseau',
  'ecran.integration.443-tcp-autorise-vers-l-exterieur': "443/TCP autorisé vers l'extérieur",
  'ecran.integration.aucune-entree-n-est-requise-la-passerelle':
    "Aucune entrée n'est requise : la passerelle appelle, elle n'est jamais appelée. Elle n'a donc besoin d'aucune redirection de port ni d'adresse IP publique.",
  'ecran.integration.resolution-de-noms-dns': 'Résolution de noms (DNS)',
  'ecran.integration.celui-de-la-residence-ou-9-9-9-9': 'Celui de la résidence, ou 9.9.9.9',
  'ecran.integration.sans-resolution-le-nom-du-serveur-ne-mene':
    'Sans résolution, le nom du serveur ne mène nulle part.',
  'ecran.integration.horloge-ntp': 'Horloge (NTP)',
  'ecran.integration.synchronisee': 'Synchronisée —',
  'ecran.integration.pool-ntp-org': 'pool.ntp.org',
  'ecran.integration.le-point-le-plus-souvent-neglige': 'Le point le plus souvent négligé.',
  'ecran.integration.une-mesure-porte-son-heure-de-prise': 'Une mesure porte son heure de prise, et le serveur',
  'ecran.integration.refuse': 'refuse',
  'ecran.integration.une-heure-situee-dans-le-futur-une-passerelle':
    "une heure située dans le futur : une passerelle dont l'horloge avance voit ses mesures rejetées. Une horloge en retard, elle, les inscrit au mauvais moment — et les seuils sont évalués sur ces heures-là.",
  'ecran.integration.mandataire-proxy': 'Mandataire (proxy)',
  'ecran.integration.selon-l-etablissement': "Selon l'établissement",
  'ecran.integration.en-residence-ou-en-chsld-la-sortie-passe':
    "En résidence ou en CHSLD, la sortie passe souvent par un mandataire : il doit laisser passer le nom du serveur sans interception TLS, faute de quoi la passerelle refuse un certificat qu'elle ne reconnaît pas.",
  'ecran.integration.adresse-fixe-sur-le-reseau-local': 'Adresse fixe sur le réseau local',
  'ecran.integration.elle': "Elle n'est",
  'ecran.integration.jamais-necessaire-pour-joindre-la-plateforme':
    'jamais nécessaire pour joindre la plateforme',
  'ecran.integration.la-passerelle-sort-elle-n-entre-pas-elle':
    "— la passerelle sort, elle n'entre pas. Elle ne se justifie qu'à l'intérieur du domicile ou de l'établissement : réserver son adresse au routeur (bail statique par adresse MAC) évite qu'un technicien la cherche à chaque intervention. Le choix appartient au réseau hôte, non à la plateforme.",
  'ecran.integration.verifier-depuis-la-passerelle': 'Vérifier depuis la passerelle',
  'ecran.integration.une-reponse': 'Une réponse',
  'ecran.integration.est-un-bon-signe-le-nom-se-resout':
    "est un bon signe : le nom se résout, le certificat est accepté, le serveur répond — il ne manque que l'authentification. Une erreur de résolution ou de certificat se distingue ainsi d'un identifiant refusé.",
  'ecran.integration.lues-depuis-le-serveur': 'lues depuis le serveur',
  'ecran.integration.protocoles-de-transport-reconnus': 'Protocoles de transport reconnus',
  'ecran.integration.protocoles-de-transport-et-besoin': 'Protocoles de transport et besoin de passerelle',
  'ecran.integration.code': 'Code',
  'ecran.integration.protocole': 'Protocole',
  'ecran.integration.passerelle-requise': 'Passerelle requise',
  'ecran.integration.oui': 'Oui',
  'ecran.integration.non': 'Non',
  'ecran.integration.formats-de-message-decodes': 'Formats de message décodés',
  'ecran.integration.formats-de-message': 'Formats de message',
  'ecran.integration.format': 'Format',
  'ecran.integration.parametres-mesurables': 'Paramètres mesurables',
  'ecran.integration.le-code-loinc-accompagne-chaque-parametre-c':
    "Le code LOINC accompagne chaque paramètre : c'est lui qui fait foi hors de la plateforme, lorsqu'une mesure part vers un dossier clinique.",
  'ecran.integration.parametres-unites-et-codes-loinc': 'Paramètres, unités et codes LOINC',
  'ecran.integration.unite': 'Unité',
  'ecran.integration.loinc': 'LOINC',
  'ecran.integration.familles-d-appareils': "Familles d'appareils",
  'ecran.integration.familles-d-appareils-et-parametres-produits': "Familles d'appareils et paramètres produits",
  'ecran.integration.famille': 'Famille',
  'ecran.integration.parametres-produits': 'Paramètres produits',
  'ecran.integration.modes-de-collecte': 'Modes de collecte',
  'ecran.integration.mode': 'Mode',
  'ecran.integration.contrat-d-integration-indisponible': "Contrat d'intégration indisponible pour l'instant.",
  'ecran.integration.la-description-complete-de-l-interface':
    "La description complète de l'interface de programmation est engendrée depuis les contrôleurs — elle ne peut donc pas dériver du code.",
  'ecran.integration.explorateur-swagger-ui': 'Explorateur Swagger UI',
  'ecran.integration.essayer-les-adresses-depuis-le-navigateur': '— essayer les adresses depuis le navigateur',
  'ecran.integration.description-openapi-json': 'Description OpenAPI (JSON)',
  'ecran.integration.a-charger-dans-postman-insomnia':
    '— à charger dans Postman, Insomnia ou un générateur de client',
  'ecran.integration.elle-n-est-pas-publique-elle-cartographie':
    "Elle n'est pas publique : elle cartographie des adresses qui manipulent des renseignements de santé. Seules les habilitations",
  'ecran.integration.y-accedent-celles-qui-integrent': 'y accèdent — celles qui intègrent.',
  'ecran.integration.jeton-d-anti-rejeu': "jeton d'anti-rejeu",
} as const;
