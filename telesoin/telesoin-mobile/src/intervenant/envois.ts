import { PaquetDeTournee } from './contrats';
import { TraceDeSaisie } from './file-de-saisies';
import { dossierDe } from './tournee';

/**
 * Le témoin et l'écran des envois de l'intervenante (US-593, M10, ADR-0193; Devis 6.8, 6.9, 16.11).
 *
 * <p>Le témoin dit en une ligne, sur chaque écran, ce que l'appareil n'a pas encore remis au serveur; l'écran détaille
 * ce qui attend, ce qui est à trancher et ce que l'appareil garde. Un conflit se tranche par la réconciliation du
 * serveur (ADR-0084) : l'appareil n'écrase rien sans décision.
 */

export interface EtatDesEnvois {
  readonly enLigne: boolean;
  readonly enAttente: readonly TraceDeSaisie[];
  readonly aTrancher: readonly TraceDeSaisie[];
  readonly refusees: readonly TraceDeSaisie[];
}

export function etatDesEnvois(traces: readonly TraceDeSaisie[], enLigne: boolean): EtatDesEnvois {
  return {
    enLigne,
    enAttente: traces.filter((trace) => trace.etat === 'en-attente'),
    aTrancher: traces.filter((trace) => trace.etat === 'en-conflit'),
    refusees: traces.filter((trace) => trace.etat === 'refusee'),
  };
}

/** Le ton du témoin : il appelle l'œil quand une décision attend, et le dit toujours en mots. */
export type TonDuTemoin = 'calme' | 'attente' | 'decision';

export interface Temoin {
  /** Le texte du témoin, lu tel quel par le lecteur d'écran après « État des envois : ». */
  readonly texte: string;
  readonly ton: TonDuTemoin;
}

const pluriel = (nombre: number, singulier: string, plurielle: string) => (nombre > 1 ? plurielle : singulier);

export function temoinDes(etat: EtatDesEnvois): Temoin {
  const enAttente = etat.enAttente.length;
  const aTrancher = etat.aTrancher.length;
  const parties: string[] = [];
  if (!etat.enLigne) {
    parties.push('hors ligne');
  }
  if (aTrancher > 0) {
    parties.push(`${aTrancher} à trancher`);
  }
  if (enAttente > 0) {
    parties.push(`${enAttente} ${pluriel(enAttente, 'saisie en attente', 'saisies en attente')}`);
  }
  if (parties.length === 0) {
    return { texte: 'tout est envoyé', ton: 'calme' };
  }
  if (aTrancher > 0) {
    return { texte: parties.join(' · '), ton: 'decision' };
  }
  return { texte: enAttente === 0 ? 'hors ligne, rien en attente' : parties.join(' · '), ton: 'attente' };
}

/** Pour qui et quand : la personne et l'heure de la visite, d'après le paquet; rien d'inventé si elle n'y est plus. */
export function pourQuiEtQuand(trace: TraceDeSaisie, paquet: PaquetDeTournee | null): string | null {
  const visite = paquet?.visites.find((candidate) => candidate.occurrence === trace.occurrence);
  if (!paquet || !visite) {
    return null;
  }
  const nom = dossierDe(paquet, visite)?.nom;
  return [nom, `${visite.jour} ${visite.debut}`].filter(Boolean).join(', ');
}

/** Un champ comparé, nommé en mots par le serveur. */
export interface ChampCompare {
  readonly libelle: string;
  readonly valeur: string | null;
}

/** `GET /api/terrain/reconciliations/{tache}`, réduit à ce que le téléphone montre. */
export interface Reconciliation {
  readonly tache: string;
  readonly libelleNature: string;
  readonly motifDuConflit: string | null;
  readonly saisie: readonly ChampCompare[];
  readonly serveur: readonly ChampCompare[];
  readonly versionActuelle: number;
  /** Faux si la saisie ne peut plus qu'être écartée (visite supprimée, service clos). */
  readonly rejouable: boolean;
  readonly decision: { readonly sens: string } | null;
}

export interface PortDesReconciliations {
  consulter(tache: string): Promise<Reconciliation>;
  /** Garde la saisie de l'appareil, sous la version du service lue. */
  appliquer(tache: string, versionLue: number): Promise<void>;
  ecarter(tache: string, motif: string): Promise<void>;
}

/** Ce que la file retient d'une décision : la trace n'est plus « à trancher ». */
export interface ConsignationDesDecisions {
  consignerLaDecision(identifiantClient: string, etat: 'envoyee' | 'refusee', motif: string | null): Promise<void>;
}

export type Decision =
  | { readonly sens: 'garder'; readonly versionLue: number }
  | { readonly sens: 'ecarter'; readonly motif: string };

export type IssueDeLaDecision = 'consignee' | 'version-changee' | 'non-permise' | 'hors-ligne' | 'refusee';

export const LONGUEUR_DU_MOTIF_D_ECART = 1000;

/** Vérifie le motif d'un écart avant l'envoi : exigé, borné comme au serveur. */
export function motifDEcartValide(motif: string): boolean {
  const rogne = motif.trim();
  return rogne.length > 0 && rogne.length <= LONGUEUR_DU_MOTIF_D_ECART;
}

function issueDe(erreur: unknown): IssueDeLaDecision {
  const statut = (erreur as { statut?: unknown } | null)?.statut;
  if (typeof statut !== 'number') {
    return 'hors-ligne';
  }
  if (statut === 409) {
    return 'version-changee';
  }
  return statut === 401 || statut === 403 ? 'non-permise' : 'refusee';
}

/**
 * Tranche un conflit au serveur, puis le consigne dans la file de l'appareil. Une version changée depuis la lecture
 * (409) se relit avant de décider : rien n'est consigné.
 */
export async function trancher(
  port: PortDesReconciliations,
  file: ConsignationDesDecisions,
  trace: TraceDeSaisie & { readonly tache: string },
  decision: Decision,
): Promise<IssueDeLaDecision> {
  try {
    if (decision.sens === 'garder') {
      await port.appliquer(trace.tache, decision.versionLue);
      await file.consignerLaDecision(trace.identifiantClient, 'envoyee', null);
    } else {
      const motif = decision.motif.trim();
      await port.ecarter(trace.tache, motif);
      await file.consignerLaDecision(trace.identifiantClient, 'refusee', `Écartée : ${motif}`);
    }
    return 'consignee';
  } catch (erreur) {
    return issueDe(erreur);
  }
}
