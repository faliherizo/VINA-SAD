import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { LecturesDesMessages } from '../../noyau/lectures-des-messages';
import { SignalDesCompteurs } from '../../noyau/signal-des-compteurs';
import { ARRIERE_PLAN } from '../../noyau/session';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_MESSAGERIE } from './libelles-service-messagerie';

export interface Conversation {
  readonly usager: string;
  readonly nomAffichage: string;
  readonly messagesNonLus: number;
  readonly dernierMessageA: string;
  readonly dernierAuteur?: string;
  /** Ce qui se lit du dernier auteur; absent d'un serveur antérieur, l'identifiant en tient lieu. */
  readonly nomDernierAuteur?: string;
  readonly apercu?: string;
}

interface ResumeDeMessagerie {
  readonly messagesNonLus: number;
  readonly conversationsAvecDuNonLu: number;
  readonly conversations: readonly Conversation[];
}

/**
 * Ma messagerie : ce qui m'attend, tous fils confondus.
 *
 * <p>Le compte est <strong>relevé périodiquement</strong> plutôt que poussé par la voie temps réel,
 * et ce choix mérite d'être expliqué : la voie montante s'abonne au fil d'<em>un</em> usager, celui
 * dont l'écran est ouvert. Un compte global, lui, doit vivre même quand aucun dossier n'est ouvert —
 * et surtout continuer de fonctionner en mode dégradé, quand un mandataire d'établissement refuse
 * la montée en WebSocket. Un relevé toutes les minutes coûte une requête et ne tombe jamais.
 *
 * <p>Le compte est aussi rafraîchi à la demande, à l'ouverture d'un fil : attendre la minute
 * suivante y laisserait une pastille déjà traitée, et une pastille qui persiste après lecture cesse
 * d'être crue. L'<strong>envoi</strong>, lui, n'appelle aucun rafraîchissement — ses propres
 * messages ne comptent jamais dans son propre non-lu, donc rien n'a changé pour l'expéditeur.
 */
@Injectable({ providedIn: 'root' })
export class ServiceMessagerie {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_MESSAGERIE);
  /** Une minute : assez pour qu'un message se sache, assez rare pour ne rien coûter. */
  private static readonly PERIODE_MS = 60_000;

  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);
  private readonly lectures = inject(LecturesDesMessages);
  private readonly ailleurs = inject(SignalDesCompteurs);

  constructor() {
    // Un fil vient d'être lu : le compte de l'en-tête est relevé tout de suite, non au prochain relevé.
    effect(() => {
      if (this.lectures.consignees() > 0) {
        untracked(() => void this.rafraichir());
      }
    });
    // Lu dans un autre onglet, ou arrivé pendant l'absence (US-632) : relu au retour, si le relevé tourne.
    effect(() => {
      if (this.ailleurs.relances() > 0 && this.minuterie !== null) {
        untracked(() => void this.rafraichir());
      }
    });
  }

  private readonly resume = signal<ResumeDeMessagerie | null>(null);
  /**
   * Compte connu au relevé précédent.
   *
   * <p>`null` au premier relevé, et c'est délibéré : annoncer « 4 nouveaux messages » à la
   * connexion, pour des messages reçus la semaine dernière, ferait passer l'avis pour du bruit dès
   * le deuxième jour. On n'annonce que ce qui vient d'arriver.
   */
  private dernierCompte: number | null = null;
  private readonly chargementEnCours = signal(false);
  private minuterie: ReturnType<typeof setInterval> | null = null;

  readonly conversations = computed(() => this.resume()?.conversations ?? []);
  readonly messagesNonLus = computed(() => this.resume()?.messagesNonLus ?? 0);
  readonly conversationsAvecDuNonLu = computed(
    () => this.resume()?.conversationsAvecDuNonLu ?? 0,
  );
  readonly enChargement = this.chargementEnCours.asReadonly();

  /** Démarre le relevé. Sans effet s'il tourne déjà : deux minuteries doubleraient les requêtes. */
  demarrer(): void {
    void this.rafraichir();
    if (this.minuterie === null) {
      this.minuterie = setInterval(() => void this.rafraichir(), ServiceMessagerie.PERIODE_MS);
    }
  }

  arreter(): void {
    if (this.minuterie !== null) {
      clearInterval(this.minuterie);
      this.minuterie = null;
    }
    this.resume.set(null);
    this.dernierCompte = null;
  }

  /**
   * Annonce les messages arrivés depuis le relevé précédent, et conduit au fil.
   *
   * <p>L'avis nomme la personne quand un seul fil a bougé : « Nouveau message de Louise Tremblay »
   * se traite ; « Vous avez des messages » oblige à aller voir de qui.
   */
  private annoncerLesArrivees(releve: ResumeDeMessagerie): void {
    const precedent = this.dernierCompte;
    this.dernierCompte = releve.messagesNonLus;
    if (precedent === null || releve.messagesNonLus <= precedent) {
      return;
    }

    const arrivees = releve.messagesNonLus - precedent;
    const filsConcernes = releve.conversations.filter((fil) => fil.messagesNonLus > 0);
    const detail =
      filsConcernes.length === 1
        ? this.t('ecran.service-messagerie.de', { nomAffichage: filsConcernes[0].nomAffichage })
        : this.t('ecran.service-messagerie.dans-conversations', { filsConcernes: filsConcernes.length });

    this.notifications.information(
      arrivees === 1 ? this.t('ecran.service-messagerie.nouveau-message') : this.t('ecran.service-messagerie.nouveaux-messages', { arrivees }),
      detail,
      { chemin: '/messagerie', libelle: this.t('ecran.service-messagerie.aller-le-lire') },
    );
  }

  async rafraichir(): Promise<void> {
    this.chargementEnCours.set(true);
    try {
      const releve = await firstValueFrom(
        // Relevé de fond : il ne compte pas comme activité pour le délai d'inactivité (18.14).
        this.http.get<ResumeDeMessagerie>(urlApi('/api/communication/mes-conversations'), {
          headers: ARRIERE_PLAN,
        }),
      );
      this.annoncerLesArrivees(releve);
      this.resume.set(releve);
    } catch {
      /*
       * Silencieux, à dessein.
       *
       * Ce relevé tourne en fond, toutes les minutes. Un profil sans correspondance reçoit un
       * refus, et une coupure réseau une erreur : signaler l'un ou l'autre ferait apparaître une
       * bannière toutes les minutes sur un écran qui fonctionne par ailleurs.
       */
    } finally {
      this.chargementEnCours.set(false);
    }
  }
}
