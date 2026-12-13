/**
 * Le déroulement d'un appel sur l'application installée (US-634, ADR-0251) : l'explication avant la demande de
 * permissions, le repli audio, la reconnexion, la fin.
 *
 * <p>Sans React ni LiveKit : la salle native (`composants/SalleDAppel.tsx`) traduit les événements du serveur média en
 * {@link Evenement} et affiche ce que rend {@link suivant}. La décision s'éprouve sous Node.
 */

export type Phase =
  | 'explication'
  | 'permissions'
  | 'connexion'
  | 'en-attente'
  | 'en-cours'
  | 'reconnexion'
  | 'echec'
  | 'fin';

export interface EtatDeLAppel {
  readonly phase: Phase;
  /** La caméra est refusée, absente ou en panne : l'appel continue en audio, et l'écran le dit. */
  readonly audioSeul: boolean;
  /** Le micro est refusé : l'équipe ne vous entendra pas, et l'écran le dit. */
  readonly sansMicro: boolean;
}

/** Ce que l'appareil a accordé, après l'explication. */
export interface Accords {
  readonly camera: boolean;
  readonly micro: boolean;
}

export type Evenement =
  | { readonly type: 'explication-lue' }
  | { readonly type: 'permissions'; readonly accords: Accords }
  | { readonly type: 'camera-indisponible' }
  | { readonly type: 'connecte'; readonly autres: number }
  | { readonly type: 'participant-arrive' }
  | { readonly type: 'participant-parti'; readonly autres: number }
  | { readonly type: 'reconnexion' }
  | { readonly type: 'reconnecte'; readonly autres: number }
  | { readonly type: 'echec' }
  | { readonly type: 'deconnecte' };

/**
 * L'état initial. L'explication ne précède que la première demande : si l'appareil a déjà tout accordé, on ne la
 * relit pas à chaque appel — mais un appel vidéo avec la caméra jamais demandée l'affiche.
 */
export function etatInitial(avecVideo: boolean, dejaAccordes: Accords): EtatDeLAppel {
  const aDemander = !dejaAccordes.micro || (avecVideo && !dejaAccordes.camera);
  return { phase: aDemander ? 'explication' : 'connexion', audioSeul: !avecVideo, sansMicro: false };
}

/** Le texte lu avant la demande du système : pourquoi, et ce qui arrive si l'on refuse. */
export function explication(avecVideo: boolean): string {
  return avecVideo
    ? 'Pour que votre équipe vous voie et vous entende, le téléphone va vous demander l’accès à la caméra et au '
      + 'micro. Si vous refusez la caméra, l’appel se fera en audio seulement. Rien n’est enregistré.'
    : 'Pour que votre équipe vous entende, le téléphone va vous demander l’accès au micro. Rien n’est enregistré.';
}

function autresPresents(autres: number): Phase {
  return autres > 0 ? 'en-cours' : 'en-attente';
}

/** L'état qui suit un événement. Une fois l'appel fini ou échoué, plus rien ne le rouvre. */
export function suivant(etat: EtatDeLAppel, evenement: Evenement): EtatDeLAppel {
  if (etat.phase === 'fin') {
    return etat;
  }
  switch (evenement.type) {
    case 'explication-lue':
      return { ...etat, phase: 'permissions' };
    case 'permissions':
      return {
        phase: 'connexion',
        audioSeul: etat.audioSeul || !evenement.accords.camera,
        sansMicro: !evenement.accords.micro,
      };
    case 'camera-indisponible':
      return { ...etat, audioSeul: true };
    case 'connecte':
    case 'reconnecte':
    case 'participant-parti':
      return { ...etat, phase: autresPresents(evenement.autres) };
    case 'participant-arrive':
      return { ...etat, phase: 'en-cours' };
    case 'reconnexion':
      return { ...etat, phase: 'reconnexion' };
    case 'echec':
      return { ...etat, phase: 'echec' };
    case 'deconnecte':
      return { ...etat, phase: 'fin' };
  }
}

/** Les pistes à publier : le micro s'il est accordé, la caméra si l'appel est vidéo et qu'elle l'est aussi. */
export function pistesAPublier(etat: EtatDeLAppel): { readonly micro: boolean; readonly camera: boolean } {
  return { micro: !etat.sansMicro, camera: !etat.audioSeul };
}

const LIBELLES: Record<Phase, string> = {
  explication: 'Avant de répondre',
  permissions: 'Autorisations demandées…',
  connexion: 'Connexion à l’appel…',
  'en-attente': 'En attente de votre équipe…',
  'en-cours': 'Appel en cours',
  reconnexion: 'Réseau perdu : reconnexion…',
  echec: 'L’appel n’a pas pu s’établir. Votre équipe vous rappellera.',
  fin: 'Appel terminé',
};

/** Le libellé de la phase, lu par le lecteur d'écran à chaque changement. */
export function libelleDeLaPhase(phase: Phase): string {
  return LIBELLES[phase];
}

/** Les avis à afficher sous l'état : repli audio, micro refusé. Le dire vaut mieux qu'un écran noir. */
export function avis(etat: EtatDeLAppel, avecVideo: boolean): readonly string[] {
  const textes: string[] = [];
  if (avecVideo && etat.audioSeul) {
    textes.push('Caméra indisponible ou refusée : l’appel continue en audio.');
  }
  if (etat.sansMicro) {
    textes.push('Micro refusé : votre équipe ne vous entendra pas. Vous pouvez l’autoriser dans les réglages.');
  }
  return textes;
}
