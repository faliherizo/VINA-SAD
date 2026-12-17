import { IssueDeLaDecision } from './envois';
import { echeanceDite } from './libelles-de-la-remise';

/** Libellés du témoin et de l'écran « Envois et hors ligne » (M10) : l'écran n'écrit aucune phrase lui-même. */
export const libellesDesEnvois = {
  titre: 'Envois et hors ligne',
  temoin: (texte: string) => `État des envois : ${texte}`,
  retour: 'Retour',
  enLigne: 'En ligne : vos saisies partent dès qu’elles sont enregistrées.',
  horsLigne: 'Hors ligne : la tournée reste lisible et vos saisies se gardent sur l’appareil.',
  enAttente: (nombre: number) => `En attente sur l'appareil (${nombre})`,
  rienEnAttente: 'Rien n’attend sur l’appareil.',
  reessayer: 'Réessayer maintenant',
  repartDeLuiMeme: 'L’envoi repart de lui-même au retour du réseau : ce bouton n’est qu’un raccourci.',
  aTrancher: (nombre: number) => `À trancher (${nombre})`,
  rienATrancher: 'Aucune saisie à trancher.',
  pourquoiTrancher:
    'Le bureau a modifié la même visite pendant votre saisie. Les deux versions sont gardées : rien n’est écrasé sans '
    + 'votre décision.',
  voir: (nature: string) => `Voir le conflit : ${nature}`,
  fermer: 'Fermer le conflit',
  conflitIllisible: 'Le conflit n’a pas pu être lu. Il exige le réseau.',
  votreSaisie: 'Votre saisie',
  auServeur: 'Au serveur',
  garder: 'Garder la mienne',
  ecarter: 'Écarter ma saisie',
  motifDEcart: "Motif de l'écart (exigé)",
  motifManquant: 'Dites pourquoi vous écartez votre saisie (1000 caractères au plus).',
  nonRejouable: 'Cette saisie ne peut plus qu’être écartée : la visite a changé de façon définitive.',
  refusees: (nombre: number) => `Refusées par le serveur (${nombre})`,
  garde: "Ce que garde l'appareil",
  chiffre: 'La tournée, les brouillons et les saisies en attente sont chiffrés; la clé reste dans le trousseau du système.',
  memoireSeule: 'Cet appareil n’offre pas de trousseau sécurisé : rien n’est écrit sur l’appareil, tout reste en mémoire.',
  effacement: (expireA: string, fuseau?: string) => `Effacement le ${echeanceDite(expireA, 'fr-CA', fuseau)}, réseau ou non.`,
} as const;

const ISSUES: Readonly<Record<IssueDeLaDecision, string>> = {
  consignee: 'Décision consignée.',
  'version-changee': 'La visite a encore changé depuis votre lecture : relisez le conflit avant de décider.',
  'non-permise': 'Votre établissement confie cette décision au bureau : elle s’y prendra.',
  'hors-ligne': 'Pas de réseau : une décision se prend au serveur. Réessayez au retour du réseau.',
  refusee: 'Le serveur a refusé cette décision. Rien n’a changé.',
};

export function phraseDeLaDecision(issue: IssueDeLaDecision): string {
  return ISSUES[issue];
}
