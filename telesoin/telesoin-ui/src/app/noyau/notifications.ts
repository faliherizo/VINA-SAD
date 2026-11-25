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
 * Durée d'affichage, par ton.
 *
 * <p>Un message de succès a été lu au moment où il apparaît : le garder plus longtemps encombre
 * l'écran sans rien apprendre. Une erreur, elle, demande souvent une action, et disparaître avant
 * d'avoir été lue serait pire que d'encombrer — elle reste donc jusqu'à ce qu'on la ferme.
 */
const DUREES_MS: Readonly<Record<TonNotification, number | null>> = {
  succes: 6_000,
  information: 6_000,
  avertissement: 12_000,
  erreur: null,
};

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

    const duree = DUREES_MS[ton];
    if (duree !== null) {
      // `setTimeout` et non un signal temporisé : le message doit partir même si l'écran qui l'a
      // publié a été quitté entre-temps.
      setTimeout(() => this.fermer(notification.identifiant), duree);
    }
  }

  succes(titre: string, detail?: string): void {
    this.publier('succes', titre, detail);
  }

  /**
   * Un avis qui mène quelque part.
   *
   * <p>C'est la forme qu'attend une arrivée de message : annoncer, puis conduire. Sa durée
   * d'affichage est celle d'un avertissement — un avis actionnable qui s'efface en six secondes
   * disparaît avant qu'on ait décidé d'agir.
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
    this.file.update((messages) => messages.filter((message) => message.identifiant !== identifiant));
  }
}
