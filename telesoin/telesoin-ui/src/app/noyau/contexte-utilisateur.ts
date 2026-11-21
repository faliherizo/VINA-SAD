import { Injectable, computed, signal } from '@angular/core';

/** Rôles applicatifs du télésuivi, alignés sur ceux du serveur. */
export type Role =
  | 'ROLE_TS_INTERVENANT'
  | 'ROLE_TS_INSCRIPTION'
  | 'ROLE_TS_PILOTAGE'
  | 'ROLE_TS_PARC'
  | 'ROLE_TS_EXTRACTION'
  | 'ROLE_TS_MILIEU_VIE'
  /** Personne d'un partenaire du réseau : son portail, et rien d'autre (ADR-0047). */
  | 'ROLE_TS_PARTENAIRE'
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
  /**
   * Permissions résolues par le serveur (ADR-0007), quand la session les rend.
   *
   * <p>Absentes, elles ne valent pas « aucune permission » : le serveur décide alors lui-même par
   * les rôles de départ, et l'interface doit en faire autant — sans quoi elle masquerait à un
   * magasinier le geste que le serveur lui accorde.
   */
  readonly permissions?: readonly string[];
  /**
   * Établissement dont le fournisseur d'identités a ouvert la session (ADR-0025).
   *
   * <p>Présent, il dit où se fait la réauthentification : chez ce fournisseur, et non par un mot
   * de passe local que la personne n'est pas censée gérer (devis 18.1).
   */
  readonly etablissementFederation?: string;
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

  /**
   * Même décision que {@code ContexteAutorisation.possedePermission} côté serveur (DYN-09).
   *
   * <p>Un geste réservé par permission se décide par la permission dès que la session la rend :
   * c'est ce qui offre le geste à un rôle personnalisé qui la porte, et le retire à un rôle de
   * départ dont l'établissement l'a ôtée. Les rôles de départ ne tranchent qu'en l'absence de
   * permissions résolues, exactement comme le serveur — l'écran ne propose donc jamais ce que la
   * requête refusera, ni ne cache ce qu'elle accepterait.
   *
   * @param rolesDeDepart rôles codés dont le modèle contient cette permission, recopiés de l'appel
   *                      {@code exigerPermission} du cas d'utilisation.
   */
  possedeLaPermission(permission: string, ...rolesDeDepart: readonly Role[]): boolean {
    const permissions = this.utilisateurCourant()?.permissions;
    if (permissions) {
      return permissions.includes(permission);
    }
    return rolesDeDepart.length > 0 && this.possedeUnDes(...rolesDeDepart);
  }
}
