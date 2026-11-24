import { HttpClient, HttpResponse } from '@angular/common/http';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';

export type PorteeDeLaDestruction = 'USAGER' | 'ETABLISSEMENT' | 'PIECES_JOINTES';
export type SituationDeLInstruction = 'A_EXECUTER' | 'ECHEANCE_DEPASSEE' | 'EXECUTEE_DANS_LE_DELAI' | 'EXECUTEE_HORS_DELAI';

/** Ce qui a été effacé d'une table : lignes, empreinte SHA-256 du contenu, recomptage après coup. */
export interface VueOperation {
  readonly table: string;
  readonly lignes: number;
  readonly empreinte: string;
  readonly restantes: number;
}

export interface VueConservation {
  readonly table: string;
  readonly motif: string;
}

/** Journal d'effacement (annexe 10.23.06 A), conservé au moins 3 ans. */
export interface VueExecution {
  readonly executeePar: string;
  readonly debut: string;
  readonly fin: string;
  readonly lignesEffacees: number;
  readonly conserverJusquAu: string;
  readonly methode: string;
  readonly operations: readonly VueOperation[];
  readonly conservations: readonly VueConservation[];
}

/** Instruction de destruction de l'organisme (Contrat 10.23.06 a) et b)). */
export interface VueInstructionDeDestruction {
  readonly identifiant: string;
  readonly etablissement: string;
  readonly portee: PorteeDeLaDestruction;
  readonly usager: string | null;
  readonly donneePar: string;
  readonly recueLe: string;
  readonly echeance: string;
  readonly finDuContrat: string | null;
  readonly consigneePar: string;
  readonly consigneeA: string;
  readonly situation: SituationDeLInstruction;
  readonly joursRestants: number;
  readonly execution: VueExecution | null;
  /** Pièces jointes effacées, pour une destruction de portée PIECES_JOINTES seulement (ADR-0091). */
  readonly pieces?: readonly string[];
}

export function libellePortee(instruction: VueInstructionDeDestruction): string {
  switch (instruction.portee) {
    case 'USAGER':
      return `Usager ${instruction.usager} (en cours de contrat, 10.23.06 a)`;
    case 'PIECES_JOINTES':
      return `${instruction.pieces?.length ?? 0} pièce(s) jointe(s) de l’usager ${instruction.usager}, et elles seules `
        + '(épuration selon le calendrier de conservation, 16.19)';
    default:
      return `Tout l’établissement (fin du contrat, 10.23.06 b)`;
  }
}

export function libelleSituation(instruction: VueInstructionDeDestruction): string {
  switch (instruction.situation) {
    case 'A_EXECUTER':
      return instruction.joursRestants === 0
        ? 'À exécuter — échéance aujourd’hui'
        : `À exécuter — ${instruction.joursRestants} jour(s) restant(s)`;
    case 'ECHEANCE_DEPASSEE':
      return `Échéance dépassée de ${-instruction.joursRestants} jour(s)`;
    case 'EXECUTEE_DANS_LE_DELAI':
      return 'Exécutée dans le délai';
    case 'EXECUTEE_HORS_DELAI':
      return 'Exécutée hors délai';
  }
}

export function classeSituation(situation: SituationDeLInstruction): string {
  switch (situation) {
    case 'A_EXECUTER':
      return 'ts-badge--vigilance';
    case 'ECHEANCE_DEPASSEE':
      return 'ts-badge--critique';
    case 'EXECUTEE_DANS_LE_DELAI':
      return 'ts-badge--succes';
    case 'EXECUTEE_HORS_DELAI':
      return 'ts-badge--urgente';
  }
}

/**
 * Télécharge l'attestation (ou le compte rendu) en PDF et rend le nom du fichier enregistré.
 *
 * <p>Par le client HTTP, non par un simple lien : la requête doit porter la session et le jeton
 * anti-rejeu comme toutes les autres, et une erreur doit passer par l'intercepteur qui la dit.
 */
export async function telechargerLAttestation(http: HttpClient, chemin: string): Promise<string> {
  const reponse: HttpResponse<Blob> = await firstValueFrom(
    http.get(urlApi(chemin), { responseType: 'blob', observe: 'response' }),
  );
  const disposition = reponse.headers.get('Content-Disposition') ?? '';
  const nom = /filename="([^"]+)"/.exec(disposition)?.[1] ?? 'attestation-destruction.pdf';
  const url = URL.createObjectURL(reponse.body!);
  try {
    const lien = document.createElement('a');
    lien.href = url;
    lien.download = nom;
    lien.click();
  } finally {
    URL.revokeObjectURL(url);
  }
  return nom;
}
