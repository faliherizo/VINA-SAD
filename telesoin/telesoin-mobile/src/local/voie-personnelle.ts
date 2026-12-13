/**
 * Voie individuelle du téléphone (US-633, ADR-0238) : « relisez, il s'est passé quelque chose dans votre dossier ».
 *
 * <p>Le téléphone relevait messages et appels toutes les trente secondes : un appel de l'infirmière sonnait jusqu'à
 * une demi-minute après avoir été lancé, et un message ne paraissait qu'au relevé suivant. Le serveur signale
 * désormais chaque message écrit ou lu, et chaque appel, sur la file de la personne ({@code /user/queue/signaux}) :
 * la voie ne fait que déclencher le relevé existant. Coupée — un passage du Wi-Fi au réseau mobile, l'ordinaire d'un
 * téléphone au domicile —, elle se reprend après un délai qui double jusqu'à une minute, et le relevé périodique
 * demeure le filet. Elle ne porte jamais le contenu d'un message.
 *
 * <p>Un client STOMP minimal plutôt qu'une bibliothèque : trois trames suffisent (CONNECT, SUBSCRIBE, MESSAGE), et
 * tout se joue sans réseau ni React — la prise réseau, l'horloge et la reprise sont injectées.
 */

export type NatureDuSignal = 'MESSAGE' | 'LECTURE' | 'APPEL';

export interface SignalPersonnel {
  readonly nature: NatureDuSignal;
  readonly usager: string;
}

/** Ce que la voie exige d'une prise réseau : le sous-ensemble de {@code WebSocket} qu'elle emploie. */
export interface Prise {
  onopen: (() => void) | null;
  onmessage: ((evenement: { readonly data: unknown }) => void) | null;
  onclose: (() => void) | null;
  onerror: (() => void) | null;
  send(trame: string | Uint8Array): void;
  close(): void;
}

export interface Dependances {
  readonly ouvrirUnePrise: (adresse: string) => Prise;
  readonly attendre: (rappel: () => void, delaiMs: number) => unknown;
  readonly annulerLAttente: (attente: unknown) => void;
  /** Le codage des trames envoyées; absent, elles partent en texte (voir {@link codageDesTrames}). */
  readonly coder?: (trame: string) => string | Uint8Array;
}

export const FILE_DES_SIGNAUX = '/user/queue/signaux';
export const DELAI_INITIAL_MS = 2_000;
export const DELAI_MAXIMAL_MS = 60_000;
const FIN_DE_TRAME = '\u0000';

/** L'adresse de la voie : celle de l'API, en {@code ws:} ou {@code wss:}, sur le point d'entrée du temps réel. */
export function adresseDeLaVoie(racineApi: string): string {
  return `${racineApi.replace(/^http/, 'ws').replace(/\/+$/, '')}/ws/telesoin`;
}

/**
 * Le codage des trames montantes selon la plateforme (US-634). Sur l'application installée, React Native coupe une
 * chaîne au premier octet nul en la passant au module natif : la trame CONNECT partait sans sa fin, le serveur
 * l'attendait toujours, et la voie restait ouverte sans jamais rien recevoir — l'appel de l'infirmière ne sonnait
 * qu'au relevé de trente secondes. En binaire, l'octet nul passe; STOMP accepte les deux. Le navigateur garde le texte.
 */
export function codageDesTrames(plateforme: string): ((trame: string) => string | Uint8Array) | undefined {
  return plateforme === 'web' ? undefined : (trame) => new TextEncoder().encode(trame);
}

/** Les trames reçues d'un bloc : chacune finit par un octet nul; un battement de cœur n'est qu'une fin de ligne. */
export function lireLesTrames(bloc: string): readonly { commande: string; corps: string }[] {
  return bloc
    .split(FIN_DE_TRAME)
    .map((trame) => trame.replace(/^[\r\n]+/, ''))
    .filter((trame) => trame.length > 0)
    .map((trame) => {
      const separation = trame.indexOf('\n\n');
      const entete = separation < 0 ? trame : trame.slice(0, separation);
      return { commande: entete.split('\n')[0] ?? '', corps: separation < 0 ? '' : trame.slice(separation + 2) };
    });
}

/** Un signal lisible, ou {@code null} : un corps étranger est ignoré plutôt que de rompre la voie. */
export function lireLeSignal(corps: string): SignalPersonnel | null {
  try {
    const lu = JSON.parse(corps) as Partial<SignalPersonnel>;
    const natures: readonly unknown[] = ['MESSAGE', 'LECTURE', 'APPEL'];
    return natures.includes(lu.nature) && typeof lu.usager === 'string'
      ? { nature: lu.nature as NatureDuSignal, usager: lu.usager }
      : null;
  } catch {
    return null;
  }
}

/** Ouvre la voie; rend de quoi la fermer. Chaque signal reçu est remis à {@code surSignal}. */
export function ouvrirLaVoie(
  adresse: string,
  surSignal: (signal: SignalPersonnel) => void,
  dependances: Dependances,
): { readonly fermer: () => void } {
  let prise: Prise | null = null;
  let attente: unknown = null;
  let delai = DELAI_INITIAL_MS;
  let fermee = false;

  const reprendre = (perdue: Prise) => {
    if (fermee || prise !== perdue) {
      return;
    }
    prise = null;
    const cetteFois = delai;
    delai = Math.min(delai * 2, DELAI_MAXIMAL_MS);
    attente = dependances.attendre(() => {
      attente = null;
      etablir();
    }, cetteFois);
  };

  const envoyer = (prise: Prise, trame: string) => prise.send(dependances.coder ? dependances.coder(trame) : trame);

  const recevoir = (donnees: unknown, active: Prise) => {
    for (const trame of lireLesTrames(String(donnees))) {
      if (trame.commande === 'CONNECTED') {
        delai = DELAI_INITIAL_MS;
        envoyer(active, `SUBSCRIBE\nid:signaux\ndestination:${FILE_DES_SIGNAUX}\n\n${FIN_DE_TRAME}`);
      } else if (trame.commande === 'MESSAGE') {
        const signal = lireLeSignal(trame.corps);
        if (signal) {
          surSignal(signal);
        }
      } else if (trame.commande === 'ERROR') {
        active.close();
        reprendre(active);
      }
    }
  };

  const etablir = () => {
    const nouvelle = dependances.ouvrirUnePrise(adresse);
    prise = nouvelle;
    nouvelle.onopen = () => envoyer(nouvelle, `CONNECT\naccept-version:1.2\nheart-beat:0,0\n\n${FIN_DE_TRAME}`);
    nouvelle.onmessage = (evenement) => recevoir(evenement.data, nouvelle);
    nouvelle.onclose = () => reprendre(nouvelle);
    nouvelle.onerror = () => reprendre(nouvelle);
  };

  etablir();
  return {
    fermer: () => {
      fermee = true;
      if (attente !== null) {
        dependances.annulerLAttente(attente);
        attente = null;
      }
      prise?.close();
      prise = null;
    },
  };
}
