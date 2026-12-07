/**
 * Les documents à cosigner ou à approuver, sur le téléphone de l'intervenante (US-591, ADR-0193; Devis 4.8, 4.2).
 *
 * <p>Le circuit de signature se configure au serveur (ADR-0041, ADR-0173) : la file ne contient que les documents dont
 * l'étape ouverte revient à la personne, et chaque document dit les actes qu'elle peut faire (`actions`). L'application
 * n'en décide aucun; elle prépare l'acte et rend le refus du serveur lisible.
 *
 * <p>Chaque acte consomme une preuve d'identité fraîche (ADR-0025, ADR-0041) : le mot de passe — et le code du second
 * facteur s'il est actif — est redemandé à chaque signature. C'est pourquoi un acte de signature exige le réseau : la
 * preuve se vérifie au serveur, et une signature gardée sur l'appareil ne prouverait pas qui l'a donnée.
 */

export type EtapeDeSignature = 'SIGNATURE' | 'COSIGNATURE' | 'APPROBATION';
export type ActionDeSignature = 'SIGNER' | 'COSIGNER' | 'APPROUVER';
export type EtapeRefusable = 'COSIGNATURE' | 'APPROBATION';

/** Un document de `GET /api/signatures/a-traiter`, réduit à ce que le téléphone montre. */
export interface DocumentATraiter {
  readonly usager: string;
  readonly nomDeLUsager: string;
  readonly type: string;
  readonly libelleDuType: string;
  readonly document: string;
  readonly titre: string;
  readonly auteur: string;
  /** La signature de l'auteur, au calendrier et au fuseau de l'établissement. */
  readonly signeLeLocal: string;
  readonly etape: EtapeRefusable;
  readonly role: { readonly libelle: string };
  readonly rang: number;
}

/** Un acte déjà consigné sur le document. */
export interface ActeConsigne {
  readonly etape: EtapeDeSignature;
  readonly issue: string;
  readonly nom: string;
  readonly leLocal: string;
  readonly motif: string | null;
}

/** `GET /api/signatures/usagers/{usager}/documents/{type}/{document}`, réduit à ce que le téléphone montre. */
export interface DocumentDeSignature {
  readonly libelleDuType: string;
  readonly titre: string;
  readonly auteur: string;
  readonly empreinte: string | null;
  /** Vrai si le contenu relu a toujours l'empreinte signée; absent avant la signature. */
  readonly integre: boolean | null;
  readonly actes: readonly ActeConsigne[];
  readonly actions: readonly ActionDeSignature[];
  /** ADR-0126 : une signature personnelle chez le fournisseur, que le téléphone n'ouvre pas. */
  readonly signaturePersonnelle?: { readonly exigee: boolean } | null;
}

/** Ce qui désigne un document dans les adresses du serveur. */
export interface CleDuDocument {
  readonly usager: string;
  readonly type: string;
  readonly document: string;
}

export interface PreuveDIdentite {
  readonly motDePasse: string;
  readonly code?: string;
}

/** Les adresses de la signature, telles que l'écran web les emploie déjà. */
export interface PortDesSignatures {
  aTraiter(): Promise<readonly DocumentATraiter[]>;
  document(cle: CleDuDocument): Promise<DocumentDeSignature>;
  reauthentifier(preuve: PreuveDIdentite): Promise<void>;
  agir(cle: CleDuDocument, action: ActionDeSignature): Promise<void>;
  refuser(cle: CleDuDocument, etape: EtapeRefusable, motif: string): Promise<void>;
}

/** Ce que le téléphone offre de faire sur un document. */
export type Geste =
  | { readonly nature: 'acte'; readonly action: ActionDeSignature }
  | { readonly nature: 'refus'; readonly etape: EtapeRefusable };

/** Les motifs d'un refus comptent au plus 1000 caractères, comme au serveur (`ActeDeSignature.LONGUEUR_DU_MOTIF`). */
export const LONGUEUR_DU_MOTIF = 1000;

const ETAPE_DE_L_ACTION: Readonly<Record<ActionDeSignature, EtapeRefusable | null>> = {
  SIGNER: null,
  COSIGNER: 'COSIGNATURE',
  APPROUVER: 'APPROBATION',
};

export function cleDe(document: DocumentATraiter): CleDuDocument {
  return { usager: document.usager, type: document.type, document: document.document };
}

/**
 * Les gestes offerts, dans l'ordre des actions du serveur; un refus suit la cosignature ou l'approbation, jamais la
 * signature de l'auteur. Rien quand une signature personnelle est exigée : elle s'ouvre chez le fournisseur, sur le
 * poste.
 */
export function gestesOfferts(document: DocumentDeSignature): readonly Geste[] {
  if (document.signaturePersonnelle?.exigee) {
    return [];
  }
  const gestes: Geste[] = document.actions.map((action) => ({ nature: 'acte', action }));
  for (const action of document.actions) {
    const etape = ETAPE_DE_L_ACTION[action];
    if (etape) {
      gestes.push({ nature: 'refus', etape });
    }
  }
  return gestes;
}

export type ChampDeLaSignature = 'motDePasse' | 'motif' | 'lecture';

export interface SaisieDeLaSignature {
  readonly motDePasse: string;
  readonly code: string;
  readonly motif: string;
  /** « J'ai lu le document » : le geste ne part pas sans. */
  readonly lu: boolean;
}

export type Verdict<T> =
  | { readonly valide: true; readonly corps: T }
  | { readonly valide: false; readonly champ: ChampDeLaSignature };

export interface GestePrepare {
  readonly preuve: PreuveDIdentite;
  readonly geste: Geste;
  readonly motif: string | null;
}

/** Vérifie la saisie avant l'envoi : lecture déclarée, mot de passe, et motif d'un refus. */
export function preparerLeGeste(geste: Geste, saisie: SaisieDeLaSignature): Verdict<GestePrepare> {
  if (!saisie.lu) {
    return { valide: false, champ: 'lecture' };
  }
  const motif = saisie.motif.trim();
  if (geste.nature === 'refus' && (motif.length === 0 || motif.length > LONGUEUR_DU_MOTIF)) {
    return { valide: false, champ: 'motif' };
  }
  if (saisie.motDePasse.length === 0) {
    return { valide: false, champ: 'motDePasse' };
  }
  const code = saisie.code.trim();
  return {
    valide: true,
    corps: {
      preuve: code ? { motDePasse: saisie.motDePasse, code } : { motDePasse: saisie.motDePasse },
      geste,
      motif: geste.nature === 'refus' ? motif : null,
    },
  };
}

/** Pourquoi un geste n'a pas abouti, dans les termes de ce que la personne peut faire ensuite. */
export type EchecDuGeste = 'identite' | 'document-change' | 'indisponible' | 'hors-ligne' | 'refuse';

export type IssueDuGeste = { readonly reussi: true } | { readonly reussi: false; readonly echec: EchecDuGeste };

/** Une erreur qui porte le code HTTP du serveur; sans code, la requête n'est pas partie. */
interface AvecStatut {
  readonly statut?: unknown;
}

function statutDe(erreur: unknown): number | null {
  const statut = (erreur as AvecStatut | null)?.statut;
  return typeof statut === 'number' ? statut : null;
}

function echecDe(erreur: unknown, etape: 'preuve' | 'acte'): EchecDuGeste {
  const statut = statutDe(erreur);
  if (statut === null) {
    return 'hors-ligne';
  }
  if (statut >= 500) {
    return 'indisponible';
  }
  if (etape === 'preuve' || statut === 401 || statut === 403) {
    return 'identite';
  }
  return statut === 409 ? 'document-change' : 'refuse';
}

/**
 * Confirme l'identité, puis fait l'acte. La preuve est consommée par l'acte, qu'il aboutisse ou non : un nouvel essai
 * redemande le mot de passe (ADR-0041).
 */
export async function accomplirLeGeste(
  port: PortDesSignatures,
  cle: CleDuDocument,
  prepare: GestePrepare,
): Promise<IssueDuGeste> {
  try {
    await port.reauthentifier(prepare.preuve);
  } catch (erreur) {
    return { reussi: false, echec: echecDe(erreur, 'preuve') };
  }
  try {
    if (prepare.geste.nature === 'refus') {
      await port.refuser(cle, prepare.geste.etape, prepare.motif ?? '');
    } else {
      await port.agir(cle, prepare.geste.action);
    }
    return { reussi: true };
  } catch (erreur) {
    return { reussi: false, echec: echecDe(erreur, 'acte') };
  }
}
