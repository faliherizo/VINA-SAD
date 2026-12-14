import { DOCUMENT } from '@angular/common';
import { HttpClient, HttpContext, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';

/** Ce que l'usager, ou son proche, envoie pour ouvrir son compte (US-643). */
export interface DemandeDActivation {
  readonly jeton: string;
  readonly code: string;
  readonly dateDeNaissance: string;
  readonly motDePasse: string;
}

/** US-649 : ce que la personne prouve avant de s'authentifier par l'identité numérique, sans mot de passe. */
export type PreuveDeLInvitation = Omit<DemandeDActivation, 'motDePasse'>;

/**
 * L'issue d'une activation par l'identité numérique, que le serveur écrit dans l'adresse de retour
 * ({@code ?identite-numerique=…}) : un mot, jamais un motif. Toute autre valeur se lit comme un refus.
 */
export type IssueParLIdentiteNumerique = 'activee' | 'garantie-insuffisante' | 'deja-liee' | 'non-offerte' | 'refus';

export function issueParLIdentiteNumerique(valeur: string | null): IssueParLIdentiteNumerique | null {
  if (valeur === null) {
    return null;
  }
  return (['activee', 'garantie-insuffisante', 'deja-liee', 'non-offerte'] as const).find((issue) => issue === valeur)
    ?? 'refus';
}

/**
 * Le compte ouvert : l'identifiant attribué, et si le second facteur est imposé ou seulement proposé; « INSCRIT » pour
 * un compte repris par une invitation réémise (US-645) qui a déjà le sien : rien n'est à enrôler.
 */
export interface CompteActive {
  readonly identifiant: string;
  readonly nature: 'USAGER' | 'PROCHE';
  readonly secondFacteur: 'IMPOSE' | 'PROPOSE' | 'INSCRIT';
}

/** Le secret du second facteur, montré une seule fois, et l'adresse que lit le code QR. */
export interface AmorceDuSecondFacteur {
  readonly secret: string;
  readonly adresseOtpauth: string;
}

/**
 * Le plancher de la plateforme (`PolitiqueDesMotsDePasse`, borné à 12) : l'établissement peut exiger davantage, et
 * le serveur le dit à l'envoi. L'écran ne le devine pas : il ne sait pas encore de quel établissement relève le lien.
 */
export const LONGUEUR_MINIMALE = 12;

/** Pourquoi une étape a échoué, en ce que la personne peut y faire. */
export type MotifDEchec = 'refus' | 'politique' | 'trop-d-essais' | 'injoignable';

/**
 * Le jeton du fragment {@code #jeton=…}, ou rien s'il manque ou n'a pas la forme d'un jeton émis (base64url).
 * Le fragment n'est jamais envoyé au serveur par le navigateur : ni les journaux d'accès ni un mandataire ne le voient.
 */
export function jetonDuFragment(fragment: string): string | null {
  const jeton = new URLSearchParams(fragment.replace(/^#/, '')).get('jeton');
  return jeton !== null && /^[A-Za-z0-9_-]{16,64}$/.test(jeton) ? jeton : null;
}

/**
 * Vrai si le lien vient d'une demande d'accès de l'usager (US-650, `#jeton=…&demande=1`) : aucun code de remise n'a
 * été donné, et l'activation impose le second facteur à la place (ADR-0244). Le serveur en décide seul : ce marqueur
 * ne fait que retirer de l'écran un champ que personne ne pourrait remplir.
 */
export function demandeDuFragment(fragment: string): boolean {
  return new URLSearchParams(fragment.replace(/^#/, '')).get('demande') === '1';
}

/** Le motif d'un échec, d'après la réponse : seule la politique des mots de passe se dit en détail. */
export function motifDEchec(erreur: unknown): MotifDEchec {
  if (!(erreur instanceof HttpErrorResponse) || erreur.status === 0 || erreur.status >= 500) {
    return 'injoignable';
  }
  if (erreur.status === 429) {
    return 'trop-d-essais';
  }
  return erreur.status === 422 && typeof erreur.error?.detail === 'string' ? 'politique' : 'refus';
}

/**
 * Le lien d'activation tel que la page l'a reçu. Le jeton est lu une fois, puis effacé de l'adresse et de
 * l'historique : un retour arrière, un favori ou une capture d'écran ne le rendent plus.
 */
@Injectable({ providedIn: 'root' })
export class LienDActivation {
  private readonly document = inject(DOCUMENT);
  /** Lu avec le jeton : le lien vient-il d'une demande d'accès de l'usager, sans code de remise? */
  sansCode = false;

  prendreLeJeton(): string | null {
    const emplacement = this.document.location;
    const jeton = jetonDuFragment(emplacement.hash);
    this.sansCode = demandeDuFragment(emplacement.hash);
    const historique = this.document.defaultView?.history;
    if (emplacement.hash && historique) {
      historique.replaceState(historique.state, '', emplacement.pathname + emplacement.search);
    }
    return jeton;
  }
}

/**
 * Les trois adresses publiques de l'activation (US-643). Aucune n'est annoncée par l'intercepteur : l'écran dit
 * lui-même quoi corriger, sans révéler lequel des éléments saisis ne concordait pas.
 */
@Injectable({ providedIn: 'root' })
export class ServiceActivation {
  private readonly http = inject(HttpClient);
  private readonly contexte = new HttpContext().set(SANS_ANNONCE, true);

  activer(demande: DemandeDActivation): Promise<CompteActive> {
    return firstValueFrom(
      this.http.post<CompteActive>(urlApi('/api/activation'), demande, { context: this.contexte }),
    );
  }

  /**
   * US-649 (ADR-0264) : la preuve de l'invitation, sans mot de passe, et l'adresse où s'authentifier par l'identité
   * numérique. Rien n'est ouvert ici : le compte s'ouvre, lié à l'identité attestée, au retour du fournisseur.
   */
  async partirParLIdentiteNumerique(preuve: PreuveDeLInvitation): Promise<string> {
    const depart = await firstValueFrom(
      this.http.post<{ adresse: string }>(urlApi('/api/activation/identite-numerique'), preuve, {
        context: this.contexte,
      }),
    );
    return depart.adresse;
  }

  amorcerLeSecondFacteur(): Promise<AmorceDuSecondFacteur> {
    return firstValueFrom(
      this.http.post<AmorceDuSecondFacteur>(urlApi('/api/activation/second-facteur'), {}, { context: this.contexte }),
    );
  }

  confirmerLeSecondFacteur(code: string): Promise<readonly string[]> {
    return firstValueFrom(
      this.http.post<readonly string[]>(
        urlApi('/api/activation/second-facteur/confirmation'),
        { code },
        { context: this.contexte },
      ),
    );
  }
}
