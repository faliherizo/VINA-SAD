import { HttpClient, HttpContext, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { Defi, resoudre } from './preuve-de-travail';

/** Un établissement qui reçoit les demandes d'accès : son code et son nom, tels que l'usager les reconnaît. */
export interface EtablissementOuvert {
  readonly code: string;
  readonly nom: string;
}

/** Ce que l'usager saisit (US-650). Le courriel n'est jamais celui où part le lien : c'est celui de la fiche. */
export interface SaisieDeLaDemande {
  readonly etablissement: string;
  readonly prenom: string;
  readonly nom: string;
  readonly dateDeNaissance: string;
  readonly courriel: string;
  readonly accord: boolean;
  readonly langue: 'fr-CA' | 'en-CA';
  /** Le pot de miel : vide pour une personne, qui ne le voit ni ne l'atteint. */
  readonly siteWeb: string;
}

/** Pourquoi l'envoi a échoué, en ce que la personne peut y faire. */
export type MotifDEchec = 'saisie' | 'trop-d-essais' | 'injoignable';

/** Le motif d'un échec d'après la réponse : 400 dit la saisie, 429 le frein, le reste l'injoignable. */
export function motifDEchec(erreur: unknown): MotifDEchec {
  if (erreur instanceof HttpErrorResponse && erreur.status === 400) return 'saisie';
  if (erreur instanceof HttpErrorResponse && erreur.status === 429) return 'trop-d-essais';
  return 'injoignable';
}

/**
 * Les trois adresses publiques de la demande d'accès au portail (US-650, ADR-0244). Aucune n'est annoncée par
 * l'intercepteur : l'écran dit lui-même quoi faire. La réponse au dépôt est toujours la même, qu'une fiche concorde ou
 * non : l'écran n'a rien d'autre à en lire.
 */
@Injectable({ providedIn: 'root' })
export class ServiceDemandeDAcces {
  private readonly http = inject(HttpClient);
  private readonly contexte = new HttpContext().set(SANS_ANNONCE, true);

  etablissements(): Promise<readonly EtablissementOuvert[]> {
    return firstValueFrom(
      this.http.get<readonly EtablissementOuvert[]>(urlApi('/api/demandes-d-acces/etablissements'), {
        context: this.contexte,
      }),
    );
  }

  /** Demande un défi, le résout, puis dépose la demande avec sa preuve. */
  async deposer(saisie: SaisieDeLaDemande): Promise<void> {
    const defi = await firstValueFrom(
      this.http.get<Defi>(urlApi('/api/demandes-d-acces/defi'), { context: this.contexte }),
    );
    const preuve = await resoudre(defi);
    await firstValueFrom(
      this.http.post(urlApi('/api/demandes-d-acces'), { ...saisie, defi: defi.defi, preuve }, { context: this.contexte }),
    );
  }
}
