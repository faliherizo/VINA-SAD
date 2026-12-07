/**
 * Les messages de l'équipe sur le téléphone de l'intervenante (US-592, ADR-0193, ADR-0182; Devis 10.1, 6.5).
 *
 * <p>Les fils et leurs membres se décident au serveur : groupe de l'équipe, groupe transverse, fil à deux. Seuls leurs
 * membres les lisent; l'application montre ce que le serveur lui sert et n'en garde rien, sauf la réponse écrite sans
 * réseau : elle attend, chiffrée au coffre, et part au retour du réseau (6.8, 6.9).
 */

export type NatureDuFil = 'EQUIPE' | 'TRANSVERSE' | 'A_DEUX';

/** Une discussion de `GET /api/echanges`, réduite à ce que le téléphone montre. */
export interface DiscussionDEquipe {
  readonly identifiant: string;
  readonly nature: NatureDuFil;
  readonly nom: string;
  readonly nonLus: number;
  /** Instant ISO-8601 du dernier message; absent pour un fil sans message. */
  readonly dernierMessageLe: string | null;
  readonly dernierAuteur: string | null;
  readonly apercu: string | null;
  readonly archive: boolean;
}

export interface DiscussionsDeLEquipe {
  readonly discussions: readonly DiscussionDEquipe[];
  readonly nonLus: number;
}

export interface MessageDuFil {
  readonly identifiant: string;
  readonly auteur: string;
  readonly nomAuteur: string;
  readonly texte: string | null;
  readonly envoyeLe: string;
  readonly modification?: { readonly supprime: boolean } | null;
  readonly destination?: { readonly priveA: string | null; readonly nomPriveA: string | null } | null;
}

/** `GET /api/echanges/fils/{fil}`, réduit à ce que le téléphone montre. */
export interface FilDEchange {
  readonly identifiant: string;
  readonly nom: string;
  readonly archive: boolean;
  /** Le compte de la personne connectée, tel que le fil le nomme. */
  readonly moi: string;
  readonly messages: readonly MessageDuFil[];
  readonly droits: { readonly ecrire: boolean };
}

export interface PortDesEchanges {
  discussions(): Promise<DiscussionsDeLEquipe>;
  fil(fil: string): Promise<FilDEchange>;
  marquerLu(fil: string): Promise<void>;
  envoyer(fil: string, texte: string): Promise<void>;
}

const ORDRE_DES_NATURES: Readonly<Record<NatureDuFil, number>> = { EQUIPE: 0, TRANSVERSE: 1, A_DEUX: 2 };

const instant = (iso: string | null) => (iso ? Date.parse(iso) : 0);

/**
 * Les fils dans l'ordre de M09 : ceux qui ont des non-lus en tête, puis le groupe de l'équipe avant les groupes
 * transverses et les fils à deux, puis le plus récent d'abord. Un fil archivé ne se montre pas sur le téléphone.
 */
export function rangerLesDiscussions(discussions: readonly DiscussionDEquipe[]): readonly DiscussionDEquipe[] {
  return discussions
    .filter((discussion) => !discussion.archive)
    .slice()
    .sort((a, b) => Number(b.nonLus > 0) - Number(a.nonLus > 0)
      || ORDRE_DES_NATURES[a.nature] - ORDRE_DES_NATURES[b.nature]
      || instant(b.dernierMessageLe) - instant(a.dernierMessageLe));
}

/** Un message compte au plus 4000 caractères, comme au serveur (`DemandeMessageDEchange`). */
export const LONGUEUR_DU_MESSAGE = 4000;

export type Verdict =
  | { readonly valide: true; readonly texte: string }
  | { readonly valide: false; readonly raison: 'vide' | 'trop-long' };

export function preparerLeMessage(saisie: string): Verdict {
  const texte = saisie.trim();
  if (texte.length === 0) {
    return { valide: false, raison: 'vide' };
  }
  return texte.length > LONGUEUR_DU_MESSAGE ? { valide: false, raison: 'trop-long' } : { valide: true, texte };
}

/** Une réponse écrite sans réseau, qui attend son envoi. */
export interface ReponseEnAttente {
  readonly fil: string;
  readonly texte: string;
  /** Instant ISO-8601 de l'écriture, sur l'horloge de l'appareil. */
  readonly ecriteLe: string;
}

/** Ce que les échanges demandent au coffre de la tournée. */
export interface RangementDesReponses {
  lire<T>(entree: 'reponsesEnAttente'): Promise<T | null>;
  ecrire(entree: 'reponsesEnAttente', donnees: unknown): Promise<void>;
}

export async function reponsesEnAttente(coffre: RangementDesReponses): Promise<readonly ReponseEnAttente[]> {
  return (await coffre.lire<readonly ReponseEnAttente[]>('reponsesEnAttente')) ?? [];
}

export async function garderEnAttente(coffre: RangementDesReponses, reponse: ReponseEnAttente): Promise<void> {
  await coffre.ecrire('reponsesEnAttente', [...(await reponsesEnAttente(coffre)), reponse]);
}

/** Une erreur qui porte le code HTTP du serveur; sans code, la requête n'est pas partie. */
function sansReseau(erreur: unknown): boolean {
  return typeof (erreur as { statut?: unknown } | null)?.statut !== 'number';
}

export type IssueDeLEnvoi = 'envoye' | 'en-attente' | 'refuse';

/**
 * Envoie la réponse; sans réseau, la garde au coffre. Un refus du serveur (fil fermé, droit retiré) n'est pas gardé :
 * le renvoyer n'y changerait rien.
 */
export async function envoyerOuGarder(
  port: PortDesEchanges,
  coffre: RangementDesReponses,
  reponse: ReponseEnAttente,
): Promise<IssueDeLEnvoi> {
  try {
    await port.envoyer(reponse.fil, reponse.texte);
    return 'envoye';
  } catch (erreur) {
    if (!sansReseau(erreur)) {
      return 'refuse';
    }
    await garderEnAttente(coffre, reponse);
    return 'en-attente';
  }
}

export interface BilanDesReponses {
  readonly envoyees: number;
  readonly refusees: number;
  readonly enAttente: number;
}

/**
 * Envoie les réponses en attente, dans l'ordre où elles ont été écrites. Au premier échec réseau, la suite attend :
 * envoyer la troisième avant la deuxième changerait le sens de la conversation.
 */
export async function envoyerLesReponsesEnAttente(
  port: PortDesEchanges,
  coffre: RangementDesReponses,
): Promise<BilanDesReponses> {
  const file = await reponsesEnAttente(coffre);
  let envoyees = 0;
  let refusees = 0;
  let rang = 0;
  for (; rang < file.length; rang += 1) {
    const reponse = file[rang] as ReponseEnAttente;
    try {
      await port.envoyer(reponse.fil, reponse.texte);
      envoyees += 1;
    } catch (erreur) {
      if (sansReseau(erreur)) {
        break;
      }
      refusees += 1;
    }
  }
  const restantes = file.slice(rang);
  if (restantes.length !== file.length) {
    await coffre.ecrire('reponsesEnAttente', restantes);
  }
  return { envoyees, refusees, enAttente: restantes.length };
}
