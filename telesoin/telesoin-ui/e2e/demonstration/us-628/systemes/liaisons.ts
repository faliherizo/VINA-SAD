import type { Liaison } from './console';

/** Comment Télésoin se connecte à chaque système externe, et ce qui change avec le système réel de l'organisme. */

const EN_PRODUCTION = 'En production';
const MLLP_EN_TLS = 'adresse et certificats de l’organisme, TLS mutuel';

export const ENGIN_ICLSC: Liaison = {
  cle: 'iclsc-mllp', nom: 'I-CLSC simulé', remplace: 'l’engin d’intégration de l’organisme, devant I-CLSC', sens: 'envoi',
  protocole: 'Messages HL7 v2 sur MLLP',
  faits: {
    'Ce qui part': 'les interventions réalisées et leurs corrections, une seule fois chacune',
    'Accusé attendu': 'AA : accepté; AE ou AR : gardé en erreur, avec l’explication, puis repris',
    Format: 'hypothèse de Télésoin, réglable, en attendant la spécification d’I-CLSC',
    [EN_PRODUCTION]: MLLP_EN_TLS,
  },
};

export const FICHIERS_ICLSC: Liaison = {
  cle: 'iclsc-sftp', nom: 'Dépôt de fichiers I-CLSC simulé', remplace: 'le serveur de fichiers de l’organisme', sens: 'envoi',
  protocole: 'Fichier de messages par SFTP',
  faits: {
    'Quand il sert': 'l’engin d’intégration ne répond pas : rien n’est perdu, les messages partent en un fichier',
    'Serveur vérifié': 'par l’empreinte de sa clé; un autre serveur ne reçoit rien',
    [EN_PRODUCTION]: 'serveur, compte et clé de l’organisme',
  },
};

export const LOTS_ICLSC: Liaison = {
  cle: 'iclsc-entrant', nom: 'I-CLSC simulé', remplace: 'I-CLSC, système source des demandes et des épisodes', sens: 'reception',
  protocole: 'Lots de faits par SFTP',
  faits: {
    'Qui commence': 'I-CLSC dépose un lot; Télésoin le relève à heure fixe',
    Contrôles: 'nombre de lignes et empreinte SHA-256; un lot altéré est rejeté en entier',
    'Ce qui est appliqué d’office': 'rien : l’équipe accepte ou écarte chaque fait',
    [EN_PRODUCTION]: 'serveur, compte et format de l’organisme',
  },
};

export const HOPITAL: Liaison = {
  cle: 'hopital', nom: 'Hôpital simulé', remplace: 'le système d’admission d’un centre hospitalier', sens: 'reception',
  protocole: 'Messages HL7 v2 ADT sur MLLP',
  faits: {
    'Qui commence': 'l’hôpital, à chaque admission, congé ou annulation',
    'Émetteurs admis': 'seulement ceux que l’organisme a inscrits',
    [EN_PRODUCTION]: MLLP_EN_TLS,
  },
};

export const DOSSIER_CLINIQUE: Liaison = {
  cle: 'dossier-clinique', nom: 'Dossier clinique simulé', remplace: 'le DCI de l’organisme', sens: 'envoi',
  protocole: 'Documents HL7 v2 MDM sur MLLP',
  faits: {
    'Ce qui part': 'chaque note d’intervention consignée, et chaque note rectifiée',
    'Sans réponse': 'la note reste en attente et repart au passage suivant',
    [EN_PRODUCTION]: MLLP_EN_TLS,
  },
};

export const INDEX_PATIENT: Liaison = {
  cle: 'index-patient', nom: 'Index patient simulé', remplace: 'l’index patient maître de l’organisme', sens: 'echange',
  protocole: 'Requête HL7 QBP, réponse RSP, sur MLLP',
  faits: {
    Profil: 'IHE PDQ : recherche d’identité par numéro, ou par nom et prénom',
    'Qui décide': 'la personne à l’inscription; l’index propose, rien n’est fusionné d’office',
    [EN_PRODUCTION]: MLLP_EN_TLS,
  },
};

export const ANNUAIRE: Liaison = {
  cle: 'annuaire', nom: 'Annuaire du personnel simulé', remplace: 'le service d’identité de l’organisme, à la forme d’Entra ID', sens: 'echange',
  protocole: 'OpenID Connect, code et PKCE',
  faits: {
    'Mot de passe': 'jamais vu ni gardé par Télésoin',
    'Attributs demandés': 'l’identifiant institutionnel seulement',
    'Second facteur': 'exigé de l’annuaire, et vérifié dans sa réponse',
    [EN_PRODUCTION]: 'locataire et certificat de l’organisme',
  },
};

export const COURRIER: Liaison = {
  cle: 'courriel-et-texto', nom: 'Relais de courriels et de textos simulé', remplace: 'le relais de courriels de l’organisme et son fournisseur de textos',
  sens: 'envoi', protocole: 'Courriel par SMTP; texto remis à la même boîte',
  faits: {
    'Ce que le message contient': 'une invitation à se connecter; aucun renseignement de santé',
    [EN_PRODUCTION]: 'relais de l’organisme en TLS; fournisseur de textos à retenir',
  },
};

export const NOTIFICATIONS: Liaison = {
  cle: 'notifications', nom: 'Passerelle de notifications simulée', remplace: 'les services de notification d’Apple et de Google', sens: 'envoi',
  protocole: 'Appel HTTP et reçu de livraison',
  faits: {
    'Ce que l’avis contient': 'un titre et l’écran à ouvrir; aucun nom, aucun renseignement de santé',
    [EN_PRODUCTION]: 'comptes Apple et Google de l’organisme, en HTTPS',
  },
};

export const CARTES: Liaison = {
  cle: 'cartographie', nom: 'Services de cartographie', remplace: 'le service cartographique que l’organisme retiendra', sens: 'echange',
  protocole: 'Adresse, puis trajets, puis ordre des visites, en HTTP',
  faits: {
    Géocodeur: 'une adresse devient un point sur la carte',
    'Moteur d’itinéraires': 'distances et durées par la route',
    Optimiseur: 'ordre des visites selon les heures et les compétences',
    Données: 'OpenStreetMap, hébergées avec Télésoin : aucune adresse ne sort',
  },
};

export const ANTIVIRUS: Liaison = {
  cle: 'antivirus', nom: 'Antivirus', remplace: 'l’antivirus de l’organisme', sens: 'echange', protocole: 'Analyse ClamAV, lien chiffré',
  faits: {
    'Ce qui est analysé': 'chaque fichier reçu, avant d’être gardé',
    'Fichier d’essai': 'la signature EICAR, inoffensive, que tout antivirus reconnaît',
    [EN_PRODUCTION]: 'produit et signatures de l’organisme',
  },
};

export const VINASIGN: Liaison = {
  cle: 'vinasign', nom: 'VinaSign et VINA Time', remplace: 'le service de signature de l’organisme; VinaSign est un produit de VINA, ici sur un bac à sable',
  sens: 'echange', protocole: 'Empreinte SHA-256 par HTTP; jeton signé par la clé de Télésoin',
  faits: {
    'Ce que VinaSign reçoit': 'l’empreinte du document, jamais son texte ni le nom de l’usager',
    'Ce qu’il rend': 'un sceau électronique, horodaté par une autorité selon la norme RFC 3161',
    'Sans VinaSign': 'la signature interne de Télésoin reste offerte; l’organisme choisit',
    [EN_PRODUCTION]: 'VinaSign en HTTPS, certificats de confiance de l’organisme',
  },
};
