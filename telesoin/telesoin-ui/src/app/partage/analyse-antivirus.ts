import { Traduction, livre } from '../noyau/libelles';
import { LIBELLES_ANALYSE_ANTIVIRUS } from './libelles-analyse-antivirus';

/**
 * Le verdict de l'analyse antivirus d'un fichier reçu (critères 3.7 et 8.4, ADR-0094), tel que le serveur le rend :
 * une menace n'entre jamais (le dépôt est refusé); un fichier non analysé — aucun analyseur, service indisponible,
 * délai dépassé — n'entre que si la plateforme l'admet, et le dit.
 */
export type EtatDAnalyse = 'NON_ANALYSE' | 'SAIN' | 'MENACE';

export const LIBELLES_D_ANALYSE = (traduire: Traduction<keyof typeof LIBELLES_ANALYSE_ANTIVIRUS> = livre(LIBELLES_ANALYSE_ANTIVIRUS)): Readonly<Record<EtatDAnalyse, string>> => ({
  get NON_ANALYSE() { return traduire('ecran.analyse-antivirus.non-analyse'); },
  get SAIN() { return traduire('ecran.analyse-antivirus.aucune-menace-detectee'); },
  get MENACE() { return traduire('ecran.analyse-antivirus.menace-detectee'); },
});

/** « Antivirus : <verdict> — <détail> », lisible sans couleur. */
export function libelleDAnalyse(etat: EtatDAnalyse, detail: string | null | undefined, traduire: Traduction<keyof typeof LIBELLES_ANALYSE_ANTIVIRUS> = livre(LIBELLES_ANALYSE_ANTIVIRUS)): string {
  const verdict = traduire('ecran.analyse-antivirus.antivirus', { NON_ANALYSE: LIBELLES_D_ANALYSE(traduire)[etat] ?? LIBELLES_D_ANALYSE(traduire).NON_ANALYSE });
  return detail ? `${verdict} — ${detail}` : verdict;
}
