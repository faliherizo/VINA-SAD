/**
 * L'interface intégrée du signataire de VinaSign (VS-055, VS-ADR-004, ADR-0126) : le contrat de `@vinasign/embed`,
 * reproduit ici faute de paquet publié, et resserré. L'iframe n'est créée que sur l'origine configurée pour
 * l'établissement, en https (http seulement sur le poste du développeur), à l'adresse `/integre/{jeton}`; seuls sont
 * écoutés les avis venus de cette origine **et** de l'iframe créée, au format `{ source: 'vinasign', avis }`. Aucun
 * avis ne porte de donnée personnelle; aucun n'est cru sur parole : la conclusion relit l'état chez VinaSign.
 */

/** Avis émis par l'interface du signataire. */
export type AvisVinaSign = 'ready' | 'signed' | 'declined' | 'error' | 'closed';

const AVIS: ReadonlySet<string> = new Set(['ready', 'signed', 'declined', 'error', 'closed']);

/** L'adresse de session n'est pas celle d'une session intégrée sur l'origine attendue. */
export class AdresseDeSessionRefusee extends Error {}

export interface OptionsDIntegration {
  /** L'adresse rendue par le serveur de Télésoin (session de cinq minutes, à usage unique). */
  readonly adresse: string;
  /** L'origine de VinaSign configurée pour l'établissement : la seule admise. */
  readonly origine: string;
  readonly conteneur: HTMLElement;
  /** Titre accessible de l'iframe, dans la langue de la page (WCAG 4.1.2). */
  readonly titre: string;
  readonly surAvis: (avis: AvisVinaSign) => void;
}

export interface IntegrationVinaSign {
  readonly iframe: HTMLIFrameElement;
  /** Retire l'iframe et cesse d'écouter. */
  retirer(): void;
}

/** L'origine de l'adresse, si elle est celle attendue et une session intégrée; sinon, refus. */
export function verifierLAdresse(adresse: string, origine: string): string {
  let lue: URL;
  try {
    lue = new URL(adresse);
  } catch {
    throw new AdresseDeSessionRefusee('Adresse de session illisible.');
  }
  const poste = lue.protocol === 'http:' && ['localhost', '127.0.0.1'].includes(lue.hostname);
  if ((lue.protocol !== 'https:' && !poste) || lue.origin !== origine || !/^\/integre\/[A-Za-z0-9_-]+$/.test(lue.pathname)) {
    throw new AdresseDeSessionRefusee('Adresse de session hors de l’origine de VinaSign configurée.');
  }
  return lue.origin;
}

export function integrer(options: OptionsDIntegration): IntegrationVinaSign {
  const origine = verifierLAdresse(options.adresse, options.origine);
  const page = options.conteneur.ownerDocument;
  const iframe = page.createElement('iframe');
  iframe.src = options.adresse;
  iframe.title = options.titre;
  // L'interface du signataire lit l'origine de la page parente dans le référent quand ancestorOrigins manque.
  iframe.referrerPolicy = 'origin';
  iframe.allow = '';
  iframe.className = 'ts-integration-vinasign';
  const ecouter = (evenement: MessageEvent): void => {
    const donnees = evenement.data as { source?: unknown; avis?: unknown } | null;
    if (evenement.origin !== origine || evenement.source !== iframe.contentWindow || donnees?.source !== 'vinasign'
      || !AVIS.has(String(donnees.avis))) {
      return;
    }
    options.surAvis(donnees.avis as AvisVinaSign);
  };
  const fenetre = page.defaultView as Window;
  fenetre.addEventListener('message', ecouter);
  options.conteneur.appendChild(iframe);
  return {
    iframe,
    retirer() {
      fenetre.removeEventListener('message', ecouter);
      iframe.remove();
    },
  };
}
