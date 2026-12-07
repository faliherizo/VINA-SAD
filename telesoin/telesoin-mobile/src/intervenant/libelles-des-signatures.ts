import { ActionDeSignature, ChampDeLaSignature, DocumentATraiter, EchecDuGeste, Geste } from './signatures';

/** Libellés de l'écran « Documents à signer » de l'intervenante (M07) : l'écran n'écrit aucune phrase lui-même. */
export const libellesDesSignatures = {
  titre: 'Documents à signer',
  retour: 'Retour à ma journée',
  chargement: 'Chargement des documents…',
  aucun: 'Aucun document en attente de votre signature.',
  echec: "Les documents à signer n'ont pas pu être lus. Ils exigent le réseau.",
  reessayer: 'Réessayer',
  pour: (libelleDuType: string, nom: string) => `${libelleDuType} · ${nom}`,
  signePar: (auteur: string, le: string) => `Signé par ${auteur} le ${le}`,
  attendu: (role: string) => `Attendu de : ${role}`,
  lire: (titre: string) => `Lire « ${titre} »`,
  fermer: 'Fermer le document',
  documentIllisible: "Le document n'a pas pu être lu.",
  empreinte: (empreinte: string) => `Empreinte : ${empreinte}`,
  integre: 'Contenu intact depuis la signature.',
  altere: 'Le contenu a changé depuis la signature : ne signez pas.',
  actes: 'Actes déjà consignés',
  lireAuPoste:
    "Ce document exige votre signature personnelle chez le fournisseur : ouvrez-le sur le poste pour le signer.",
  aucunGeste: "Aucun acte de signature n'est attendu de vous sur ce document.",
  geste: 'Ce que vous décidez',
  choisi: 'choisi',
  lu: "J'ai lu le document en entier",
  motif: 'Motif du refus (exigé, transmis à l’auteur)',
  motDePasse: 'Votre mot de passe (chaque signature le redemande)',
  code: 'Code du second facteur, si votre compte en a un',
  confirmer: 'Confirmer',
  enCours: 'Envoi…',
  reussi: (geste: string) => `${geste} : c’est fait.`,
} as const;

const ACTIONS: Readonly<Record<ActionDeSignature, string>> = {
  SIGNER: 'Signer',
  COSIGNER: 'Cosigner',
  APPROUVER: 'Approuver',
};

const ETAPES: Readonly<Record<DocumentATraiter['etape'], string>> = {
  COSIGNATURE: 'Cosignature',
  APPROBATION: 'Approbation',
};

/** « Cosignature attendue (étape 2) » : ce qu'on attend de la personne, avec le rang quand le circuit en a plusieurs. */
export function etapeAttendue(document: DocumentATraiter): string {
  const attendue = `${ETAPES[document.etape]} attendue`;
  return document.rang > 0 ? `${attendue} (étape ${document.rang})` : attendue;
}

export function libelleDuGeste(geste: Geste): string {
  return geste.nature === 'acte' ? ACTIONS[geste.action] : `Refuser la ${ETAPES[geste.etape].toLowerCase()}`;
}

const CORRECTIONS: Readonly<Record<ChampDeLaSignature, string>> = {
  lecture: 'Cochez « J’ai lu le document en entier » : on ne signe pas un document sans l’avoir lu.',
  motif: 'Dites pourquoi vous refusez (1000 caractères au plus) : l’auteur le lira.',
  motDePasse: 'Entrez votre mot de passe : chaque signature confirme votre identité.',
};

export function correctionDeLaSignature(champ: ChampDeLaSignature): string {
  return CORRECTIONS[champ];
}

const ECHECS: Readonly<Record<EchecDuGeste, string>> = {
  identite:
    'Identité non confirmée : mot de passe ou code refusé. Une session ouverte par votre établissement se confirme sur '
    + 'le poste.',
  'document-change': 'Le document a changé depuis son ouverture : relisez-le avant de décider.',
  indisponible: 'La signature électronique ne répond pas. Rien n’a été consigné : réessayez plus tard.',
  'hors-ligne':
    'Pas de réseau : une signature confirme votre identité au serveur et ne peut pas attendre sur l’appareil. '
    + 'Réessayez au retour du réseau.',
  refuse: 'Le serveur a refusé cet acte. Rien n’a été consigné.',
};

export function phraseDeLEchec(echec: EchecDuGeste): string {
  return ECHECS[echec];
}
