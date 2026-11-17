import { Injectable, computed, signal } from '@angular/core';

/** Rôles applicatifs du télésuivi, alignés sur ceux du serveur. */
export type Role =
  | 'ROLE_TS_INTERVENANT'
  | 'ROLE_TS_INSCRIPTION'
  | 'ROLE_TS_PILOTAGE'
  | 'ROLE_TS_PARC'
  | 'ROLE_TS_EXTRACTION'
  | 'ROLE_TS_MILIEU_VIE'
  | 'ROLE_TS_PROCHE'
  /** Usager suivi, dans son propre espace : ni alerte, ni protocole, ni seuil. */
  | 'ROLE_TS_USAGER'
  /** Administration des comptes de son établissement. Aucune donnée de santé. */
  | 'ROLE_TS_ADMINISTRATION'
  /** Exploitant de la plateforme : le registre des locataires, et rien d'autre. */
  | 'ROLE_TS_SUPER_ADMIN';

export interface Utilisateur {
  readonly identifiant: string;
  readonly nomAffichage: string;
  readonly etablissement: string;
  readonly nomEtablissement: string;
  readonly roles: readonly Role[];
}

/**
 * Identité et habilitations de l'utilisateur courant.
 *
 * Reprend la fonction de `AuthenticationService` et `AuthenticationUtils` du socle existant, mais
 * l'état vit dans un signal plutôt que dans `sessionStorage` : la vue se recalcule seule, et les
 * habilitations ne peuvent pas être altérées depuis la console du navigateur. Le serveur revérifie
 * de toute façon chaque appel — le refus par défaut s'applique des deux côtés.
 */
@Injectable({ providedIn: 'root' })
export class ContexteUtilisateur {
  private readonly utilisateurCourant = signal<Utilisateur | null>(null);

  readonly utilisateur = this.utilisateurCourant.asReadonly();
  readonly estAuthentifie = computed(() => this.utilisateurCourant() !== null);
  readonly etablissement = computed(() => this.utilisateurCourant()?.etablissement ?? null);

  definir(utilisateur: Utilisateur): void {
    this.utilisateurCourant.set(utilisateur);
  }

  effacer(): void {
    this.utilisateurCourant.set(null);
  }

  possedeUnDes(...roles: readonly Role[]): boolean {
    if (roles.length === 0) {
      return true;
    }
    const detenus = this.utilisateurCourant()?.roles ?? [];
    return roles.some((role) => detenus.includes(role));
  }

}
