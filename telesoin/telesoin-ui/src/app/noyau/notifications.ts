import { Injectable, signal } from '@angular/core';

import { CodeDeLangue } from './langues';

export type TonNotification = 'succes' | 'information' | 'avertissement' | 'erreur';

export interface Notification {
  readonly identifiant: number;
  readonly ton: TonNotification;
  readonly titre: string;
  readonly detail?: string;
  /**
   * Où aller pour agir sur ce message.
   *
   * <p>Un avis qui annonce quelque chose sans y mener oblige à chercher soi-même l'écran concerné —
   * et, le plus souvent, à ne rien faire. Le chemin est interne à l'application : la notification
   * ne conduit jamais hors de la plateforme.
   */
  readonly lien?: string;
  /** La langue du titre, quand le message vient de la coquille et non de l'écran affiché (ADR-0108). */
  readonly langue?: CodeDeLangue;
  /** Ce que le lien propose de faire, écrit à l'impératif. */
  readonly libelleDuLien?: string;
}

/**
 * Durée d'affichage maximale, quel que soit le ton (signalé le 2026-12-14).
 *
 * <p>Un message qui ne part qu'à la main finit par masquer ce qu'il recouvre, et oblige à le fermer
 * avant de continuer. Trois secondes suffisent à le lire ; qui a besoin de plus — lire un détail,
 * suivre un lien — garde le message affiché en le survolant ou en y plaçant le focus (critère 2.2.1
 * des WCAG : le délai se suspend), et le compte repart quand on le quitte.
 */
export const DUREE_D_AFFICHAGE_MS = 3_000;

/**
 * Au-delà, la pile couvre le coin de l'écran et ce qui s'y trouve.
 *
 * <p>Trois messages tiennent sans masquer les commandes ; le quatrième chasse le plus ancien. Sans
 * ce plafond, une suite d'actions empilait des messages qui ne partaient jamais — et le bouton
 * qu'ils recouvraient devenait inatteignable, ce qu'aucun contrôle de mise en page ne voyait
 * puisqu'il examine des écrans au repos.
 */
const PILE_MAXIMALE = 3;

/**
 * File des messages présentés à l'utilisateur.
 *
 * Équivalent moderne de l'`AlertStore` du socle existant : même rôle, mais l'état est un signal et
 * les messages portent un ton sémantique plutôt qu'un code de type.
 */
@Injectable({ providedIn: 'root' })
export class Notifications {
  private compteur = 0;
  private readonly file = signal<readonly Notification[]>([]);
  private readonly minuteries = new Map<number, ReturnType<typeof setTimeout>>();

  readonly messages = this.file.asReadonly();

  publier(
    ton: TonNotification,
    titre: string,
    detail?: string,
    lien?: { chemin: string; libelle: string },
    langue?: CodeDeLangue,
  ): void {
    const notification: Notification = {
      identifiant: ++this.compteur,
      ton,
      titre,
      detail,
      lien: lien?.chemin,
      libelleDuLien: lien?.libelle,
      langue,
    };
    this.file.update((messages) => [...messages, notification].slice(-PILE_MAXIMALE));
    this.reprendre(notification.identifiant);
  }

  /** Le lecteur s'attarde sur le message (survol, focus) : il reste tant qu'il est lu. */
  suspendre(identifiant: number): void {
    clearTimeout(this.minuteries.get(identifiant));
    this.minuteries.delete(identifiant);
  }

  /** Le lecteur a quitté le message : le compte repart, entier. */
  reprendre(identifiant: number): void {
    if (!this.messages().some((message) => message.identifiant === identifiant)) {
      return;
    }
    this.suspendre(identifiant);
    // `setTimeout` et non un signal temporisé : le message doit partir même si l'écran qui l'a
    // publié a été quitté entre-temps.
    this.minuteries.set(identifiant, setTimeout(() => this.fermer(identifiant), DUREE_D_AFFICHAGE_MS));
  }

  succes(titre: string, detail?: string): void {
    this.publier('succes', titre, detail);
  }

  /**
   * Un avis qui mène quelque part.
   *
   * <p>C'est la forme qu'attend une arrivée de message : annoncer, puis conduire. Il porte le ton
   * d'un avertissement ; le survoler pour suivre son lien suspend sa fermeture.
   */
  information(titre: string, detail: string, lien: { chemin: string; libelle: string }): void {
    this.publier('avertissement', titre, detail, lien);
  }

  erreur(titre: string, detail?: string, langue?: CodeDeLangue): void {
    this.publier('erreur', titre, detail, undefined, langue);
  }

  /**
   * Ce qui s'est mal passé sans empêcher de poursuivre — une caméra absente pendant un appel qui,
   * lui, fonctionne. Le présenter comme une erreur ferait croire à un échec là où il n'y en a pas.
   */
  avertissement(titre: string, detail?: string): void {
    this.publier('avertissement', titre, detail);
  }

  fermer(identifiant: number): void {
    this.suspendre(identifiant);
    this.file.update((messages) => messages.filter((message) => message.identifiant !== identifiant));
  }
}
