/**
 * Le verdict de l'analyse antivirus d'un fichier reçu (critères 3.7 et 8.4, ADR-0094), tel que le serveur le rend :
 * une menace n'entre jamais (le dépôt est refusé); un fichier non analysé — aucun analyseur, service indisponible,
 * délai dépassé — n'entre que si la plateforme l'admet, et le dit.
 */
export type EtatDAnalyse = 'NON_ANALYSE' | 'SAIN' | 'MENACE';

export const LIBELLES_D_ANALYSE: Readonly<Record<EtatDAnalyse, string>> = {
  NON_ANALYSE: 'non analysé',
  SAIN: 'aucune menace détectée',
  MENACE: 'menace détectée',
};

/** « Antivirus : <verdict> — <détail> », lisible sans couleur. */
export function libelleDAnalyse(etat: EtatDAnalyse, detail: string | null | undefined): string {
  const verdict = `Antivirus : ${LIBELLES_D_ANALYSE[etat] ?? LIBELLES_D_ANALYSE.NON_ANALYSE}`;
  return detail ? `${verdict} — ${detail}` : verdict;
}
