import { CanalDeRemise } from './service-portail-de-l-usager';

/** Un canal admis pour le code : tous, sauf le courriel. */
export type CanalDuCode = Exclude<CanalDeRemise, 'COURRIEL'>;

/** Les canaux du lien, dans l'ordre où l'écran les propose : en main propre d'abord. */
export const CANAUX_DU_LIEN: readonly CanalDeRemise[] = ['EN_PERSONNE', 'LETTRE', 'COURRIEL', 'TEXTO'];

/** Les canaux d'une invitation de proche : en main propre seulement, la fiche ne porte pas ses coordonnées. */
export const CANAUX_EN_MAIN_PROPRE: readonly CanalDeRemise[] = ['EN_PERSONNE', 'LETTRE'];

/** Vrai si le canal voyage par un tiers (relais de courriel, opérateur de textos). */
export function estADistance(canal: CanalDeRemise): boolean {
  return canal === 'COURRIEL' || canal === 'TEXTO';
}

/**
 * Les canaux admis pour le code, selon celui du lien (US-644, ADR-0244) : le serveur fait foi, l'écran ne propose que
 * ce qu'il acceptera. Un lien à distance laisse son code voyager ailleurs, jamais par courriel; un lien remis en main
 * propre emporte son code.
 */
export function canauxDuCode(lien: CanalDeRemise): readonly CanalDuCode[] {
  switch (lien) {
    case 'COURRIEL':
      return ['EN_PERSONNE', 'LETTRE', 'TEXTO'];
    case 'TEXTO':
      return ['EN_PERSONNE', 'LETTRE'];
    default:
      return [lien];
  }
}
