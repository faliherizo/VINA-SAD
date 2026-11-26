/**
 * Ce que le serveur dit de la session (critères 16.11 et 23.9 du Devis, ADR-0118). Une session **révoquée** — compte
 * désactivé ou détruit, établissement suspendu — fait effacer ce que l'appareil garde. Une session seulement échue ou
 * inactive se rouvre : les saisies qui attendent le réseau restent chiffrées. Sans réseau, on ne conclut rien.
 */
export type EtatDeSession = 'ouverte' | 'fermee' | 'revoquee' | 'inconnue';

/** En-tête et code par lesquels le serveur distingue une révocation d'une simple échéance. */
const ENTETE = 'X-Telesoin-Session';
const REVOCATION = 'revocation';

export interface ReponseDuServeur {
  readonly ok: boolean;
  readonly status: number;
  readonly headers: { get(nom: string): string | null };
}

export function estUneRevocation(reponse: ReponseDuServeur): boolean {
  return reponse.status === 401 && reponse.headers.get(ENTETE) === REVOCATION;
}

/** `null` : le serveur n'a pas répondu. */
export function etatDeSession(reponse: ReponseDuServeur | null): EtatDeSession {
  if (reponse === null || reponse.status >= 500) {
    return 'inconnue';
  }
  if (reponse.ok) {
    return 'ouverte';
  }
  return estUneRevocation(reponse) ? 'revoquee' : 'fermee';
}

/**
 * Efface tout ce que l'appareil garde. Une étape qui échoue n'empêche pas les suivantes : le reste s'efface quand même.
 *
 * @returns vrai si tout a été effacé
 */
export async function effacerLAppareil(etapes: readonly (() => Promise<unknown>)[]): Promise<boolean> {
  const issues = await Promise.allSettled(etapes.map(async (etape) => etape()));
  return issues.every((issue) => issue.status === 'fulfilled');
}

/** Dit à ceux qui l'écoutent que le serveur a révoqué la session — une seule fois jusqu'à la session suivante. */
export class VeilleDeRevocation {
  private dite = false;
  private ecoute: (() => void) | null = null;

  ecouter(ecoute: () => void): () => void {
    this.ecoute = ecoute;
    return () => {
      this.ecoute = null;
    };
  }

  /** Une session nouvelle s'ouvre : une révocation à venir se dira. */
  sessionOuverte(): void {
    this.dite = false;
  }

  observer<T extends ReponseDuServeur>(reponse: T): T {
    if (estUneRevocation(reponse) && !this.dite) {
      this.dite = true;
      this.ecoute?.();
    }
    return reponse;
  }
}
