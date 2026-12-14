import qrcode from 'qrcode-generator';

import { LangueDeLaRemise, libellesDeLaRemise } from './libelles-de-la-remise';

/**
 * Remettre l'invitation au portail en personne, depuis l'application de l'intervenante (US-644, ADR-0244, ADR-0265) :
 * à la visite, l'intervenante émet l'invitation de l'usager et lui montre <strong>une seule fois</strong> le code de
 * remise et le code QR du lien d'activation, que l'usager lit avec son propre téléphone. C'est le canal « en personne »
 * de l'écran web, par le même point d'entrée (`POST /api/registre-usagers/{usager}/portail/invitations`) : le serveur
 * décide des droits (permission `usager.comptes.inviter`, rôles inscription et intervenant), du consentement
 * « portail », et journalise l'acte `INVITER_AU_PORTAIL` avec ses canaux, jamais le jeton ni le code.
 *
 * <p>Sans React Native : le serveur est un port, ce qui rend ces règles vérifiables par les essais Node. Rien n'est
 * écrit sur l'appareil : ni le jeton, ni le code, ni l'image du code QR. Hors ligne, rien ne s'émet : l'invitation est
 * un acte du serveur, et un secret gardé en file attendrait sur l'appareil.
 */

/** Comment une part de l'invitation parvient à l'usager (le même vocabulaire que le serveur, US-644). */
export type CanalDeRemise = 'COURRIEL' | 'TEXTO' | 'LETTRE' | 'EN_PERSONNE';

export type EtatDInvitation = 'ACTIVE' | 'ECHUE' | 'REVOQUEE' | 'CONSOMMEE';

/** L'invitation, sans aucun de ses secrets (VueInvitation du serveur). */
export interface InvitationAuPortail {
  readonly identifiant: string;
  readonly etat: EtatDInvitation;
  readonly echeance: string;
}

/** Le compte de l'usager vu du personnel : son état seulement. */
export interface CompteDuPortail {
  readonly actif: boolean;
  readonly suspension: { readonly motif: string; readonly depuis: string } | null;
}

/** L'accès au portail autour de la fiche (`GET …/portail`), réduit à ce que la remise en personne consulte. */
export interface VuePortail {
  readonly compte?: CompteDuPortail | null;
  readonly invitationDeLUsager: InvitationAuPortail | null;
}

/** Ce que le serveur reçoit : les deux parts en personne, et la langue (sans effet en personne, gardée pour l'acte). */
export interface DemandeDeRemise {
  readonly canalDuLien: CanalDeRemise;
  readonly canalDuCode: CanalDeRemise;
  readonly langue: LangueDeLaRemise;
}

/** L'invitation remise : le code et le lien relatif, rendus une seule fois par le serveur. */
export interface InvitationRemise {
  readonly invitation: InvitationAuPortail;
  readonly codeDeRemise: string | null;
  readonly lienDActivation: string | null;
  readonly remise: { readonly lien: CanalDeRemise; readonly code: CanalDeRemise };
}

/** Port du serveur du portail, vu du personnel. */
export interface PortailEnLigne {
  lire(usager: string): Promise<VuePortail>;
  inviter(usager: string, demande: DemandeDeRemise): Promise<InvitationRemise>;
  reemettre(usager: string, demande: DemandeDeRemise): Promise<InvitationRemise>;
}

/** Le geste que la fiche permet : inviter, réémettre (l'invitation active est révoquée), ou rien. */
export type GesteDeRemise = 'inviter' | 'reemettre' | 'suspendu';

/**
 * Le geste qui convient à l'état du portail : un compte suspendu ne se rouvre pas par une invitation (US-645); un
 * compte ouvert ou une invitation encore active se remplacent par une réémission, qui révoque la précédente.
 */
export function gesteDeRemise(vue: VuePortail): GesteDeRemise {
  const compte = vue.compte ?? null;
  if (compte?.suspension) {
    return 'suspendu';
  }
  if (compte?.actif || vue.invitationDeLUsager?.etat === 'ACTIVE') {
    return 'reemettre';
  }
  return 'inviter';
}

/** Lien et code remis par la même main : la seule remise que l'application de l'intervenante fait. */
export function demandeEnPersonne(langue: LangueDeLaRemise): DemandeDeRemise {
  return { canalDuLien: 'EN_PERSONNE', canalDuCode: 'EN_PERSONNE', langue };
}

/** Une rangée du code QR en segments consécutifs : moins de vues à dessiner qu'un carré par module. */
export interface SegmentDuCodeQr {
  readonly sombre: boolean;
  readonly longueur: number;
}

/** Le code QR, prêt à dessiner : son côté en modules (zone de silence comprise) et ses rangées. */
export interface CodeQr {
  readonly cote: number;
  readonly rangees: readonly (readonly SegmentDuCodeQr[])[];
}

/** La zone de silence que la norme exige autour du symbole, en modules : sans elle, les lecteurs hésitent. */
const ZONE_DE_SILENCE = 4;

/**
 * Le code QR du lien, calculé sur l'appareil : aucun service extérieur ne voit le jeton. Correction « M », comme à
 * l'écran web : lisible sur un écran terni ou par un téléphone tenu de biais, sans grossir le symbole.
 */
export function codeQrDe(texte: string): CodeQr {
  const symbole = qrcode(0, 'M');
  symbole.addData(texte, 'Byte');
  symbole.make();
  const modules = symbole.getModuleCount();
  const cote = modules + 2 * ZONE_DE_SILENCE;
  const sombre = (rangee: number, colonne: number) => {
    const r = rangee - ZONE_DE_SILENCE;
    const c = colonne - ZONE_DE_SILENCE;
    return r >= 0 && c >= 0 && r < modules && c < modules && symbole.isDark(r, c);
  };
  const rangees = Array.from({ length: cote }, (_, rangee) => {
    const segments: SegmentDuCodeQr[] = [];
    for (let colonne = 0; colonne < cote; colonne++) {
      const courant = sombre(rangee, colonne);
      const dernier = segments[segments.length - 1];
      if (dernier && dernier.sombre === courant) {
        segments[segments.length - 1] = { sombre: courant, longueur: dernier.longueur + 1 };
      } else {
        segments.push({ sombre: courant, longueur: 1 });
      }
    }
    return segments;
  });
  return { cote, rangees };
}

/**
 * Le tracé SVG des modules sombres, en unités de module (`viewBox` de 0 à `cote`) : un rectangle par segment, pour le
 * rendu web, où le symbole est une seule image vectorielle plutôt que des centaines de boîtes.
 */
export function cheminDuCodeQr(symbole: CodeQr): string {
  const traits: string[] = [];
  symbole.rangees.forEach((rangee, y) => {
    let x = 0;
    for (const segment of rangee) {
      if (segment.sombre) {
        traits.push(`M${x} ${y}h${segment.longueur}v1h-${segment.longueur}z`);
      }
      x += segment.longueur;
    }
  });
  return traits.join('');
}

/** La taille d'un module, en points : le symbole tient dans la place donnée, jamais sous 3 points par module. */
export function tailleDuModule(cote: number, placeDisponible: number): number {
  return Math.max(3, Math.floor(Math.min(placeDisponible, 320) / cote));
}

const ADRESSE = /^(https?):\/\/([A-Za-z0-9.-]+)(:\d{1,5})?(\/.*)?$/;
const HOTES_DU_POSTE: readonly string[] = ['localhost', '127.0.0.1', '10.0.2.2'];

/** Le lien relatif ou absolu ne mène pas à la page d'activation d'une origine admise : il n'est pas montré. */
export class LienDActivationRefuse extends Error {
  constructor() {
    super('LienDActivationRefuse');
    this.name = 'LienDActivationRefuse';
  }
}

/**
 * Le lien complet que l'usager joindra : le serveur rend un lien relatif (`/activation#jeton=…`), que le navigateur
 * du personnel complète sur sa propre origine; ici, sur l'origine de la plateforme que l'application joint — l'API et
 * l'interface web y sont servies ensemble. En https, sauf sur le poste du développeur.
 */
export function lienComplet(racine: string, lien: string): string {
  const absolu = lien.startsWith('/') ? `${origineDe(racine)}${lien}` : lien;
  const lu = ADRESSE.exec(absolu);
  if (!lu || !(lu[4] ?? '').startsWith('/activation#jeton=')) {
    throw new LienDActivationRefuse();
  }
  const hote = (lu[2] ?? '').toLowerCase();
  if (lu[1] === 'http' && !HOTES_DU_POSTE.includes(hote)) {
    throw new LienDActivationRefuse();
  }
  return absolu;
}

function origineDe(racine: string): string {
  const lue = ADRESSE.exec(racine.trim());
  if (!lue) {
    throw new LienDActivationRefuse();
  }
  return `${lue[1]}://${(lue[2] ?? '').toLowerCase()}${lue[3] ?? ''}`;
}

/** Huit caractères se lisent mieux en deux groupes de quatre, dictés ou recopiés. */
export function enGroupes(code: string): string {
  return code.length === 8 ? `${code.slice(0, 4)} ${code.slice(4)}` : code;
}

/** Ce que l'écran montre une seule fois : le code groupé, le lien complet et son code QR, l'échéance. */
export interface RemiseMontree {
  readonly code: string;
  readonly lien: string;
  readonly codeQr: CodeQr;
  readonly echeance: string;
  readonly reemise: boolean;
}

export type IssueDeLaRemise = { readonly montree: RemiseMontree } | { readonly erreur: string };

/** Ce que la remise en personne consulte et emploie : le serveur, la racine de la plateforme, la langue de l'écran. */
export interface ContexteDeLaRemise {
  readonly portail: PortailEnLigne;
  readonly racine: string;
  readonly langue: LangueDeLaRemise;
}

/**
 * Lit l'état du portail, puis invite ou réémet en personne. Le serveur doit rendre le code et le lien (remise en main
 * propre, les deux parts ensemble); sinon rien n'est montré. Un refus du serveur (consentement « portail » absent,
 * permission manquante) est rendu tel qu'il l'explique; un réseau absent, dit en clair.
 */
export async function remettreEnPersonne(contexte: ContexteDeLaRemise, usager: string): Promise<IssueDeLaRemise> {
  const libelles = libellesDeLaRemise(contexte.langue);
  try {
    const geste = gesteDeRemise(await contexte.portail.lire(usager));
    if (geste === 'suspendu') {
      return { erreur: libelles.compteSuspendu };
    }
    const demande = demandeEnPersonne(contexte.langue);
    const remise = geste === 'inviter' ? await contexte.portail.inviter(usager, demande)
      : await contexte.portail.reemettre(usager, demande);
    return { montree: montrer(remise, contexte.racine, geste === 'reemettre') };
  } catch (echec) {
    return { erreur: phraseDeLEchec(echec, contexte.langue) };
  }
}

function montrer(remise: InvitationRemise, racine: string, reemise: boolean): RemiseMontree {
  if (!remise.codeDeRemise || !remise.lienDActivation) {
    throw new LienDActivationRefuse();
  }
  const lien = lienComplet(racine, remise.lienDActivation);
  return { code: enGroupes(remise.codeDeRemise), lien, codeQr: codeQrDe(lien), echeance: remise.invitation.echeance,
    reemise };
}

/** La phrase d'un échec : le lien refusé, le réseau absent, ou l'explication du serveur. */
export function phraseDeLEchec(echec: unknown, langue: LangueDeLaRemise): string {
  const libelles = libellesDeLaRemise(langue);
  if (echec instanceof LienDActivationRefuse) {
    return libelles.lienRefuse;
  }
  if (echec instanceof TypeError || !(echec instanceof Error) || !echec.message) {
    return libelles.horsLigne;
  }
  return echec.message;
}

/**
 * L'état de l'application qui efface ce qui est montré : dès qu'elle quitte le premier plan, l'aperçu des
 * applications récentes ne doit pas garder le code à l'écran.
 */
export function effacerEnQuittant(etatDeLApplication: string): boolean {
  return etatDeLApplication !== 'active';
}
