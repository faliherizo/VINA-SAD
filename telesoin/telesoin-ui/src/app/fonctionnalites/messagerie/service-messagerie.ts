import { HttpClient } from '@angular/common/http';
import { Injectable, computed, effect, inject, signal, untracked } from '@angular/core';
import { takeUntilDestroyed } from '@angular/core/rxjs-interop';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { LecturesDesMessages } from '../../noyau/lectures-des-messages';
import { SignalDesCompteurs } from '../../noyau/signal-des-compteurs';
import { ARRIERE_PLAN } from '../../noyau/session';
import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { SignalPersonnel, VoiePersonnelle } from '../../partage/voie-personnelle';
import { VueAppel } from '../../partage/service-appels';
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
 * <p>Le compte est relevé aussitôt qu'un signal individuel l'annonce (US-633, ADR-0238), et
 * <strong>relevé périodiquement</strong> en tout état de cause, plutôt que seulement poussé par la voie temps réel,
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
  private readonly voie = inject(VoiePersonnelle);
  private readonly contexte = inject(ContexteUtilisateur);
  /** Appels déjà annoncés : un même appel est signalé à son ouverture puis à chaque entrée. */
  private readonly appelsAnnonces = new Set<string>();

  constructor() {
    this.voie.signaux.pipe(takeUntilDestroyed()).subscribe((signal) => this.annoncerUnAppel(signal));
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
    // Écrit ou lu dans un dossier suivi, signalé par la voie individuelle (US-633) : relu aussitôt, non à la minute.
    effect(() => {
      if (this.voie.arrivees() > 0 && this.minuterie !== null) {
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
    this.voie.demarrer();
    void this.rafraichir();
    if (this.minuterie === null) {
      this.minuterie = setInterval(() => void this.rafraichir(), ServiceMessagerie.PERIODE_MS);
    }
  }

  arreter(): void {
    this.voie.arreter();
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
        ? this.t('ecran.service-messagerie.de', { nomAffichage: this.quiEcrit(filsConcernes[0]) })
        : this.t('ecran.service-messagerie.dans-conversations', { filsConcernes: filsConcernes.length });

    this.notifications.information(
      arrivees === 1 ? this.t('ecran.service-messagerie.nouveau-message') : this.t('ecran.service-messagerie.nouveaux-messages', { arrivees }),
      detail,
      { chemin: '/messagerie', libelle: this.t('ecran.service-messagerie.aller-le-lire') },
    );
  }

  /**
   * Pour l'équipe, le fil porte le nom de la personne suivie : c'est lui qui se traite. La personne et ses proches
   * n'ont qu'un fil, à leur propre sujet : l'avis nomme alors qui leur écrit.
   */
  private quiEcrit(fil: Conversation): string {
    const deSonCote = this.contexte.possedeUnDes('ROLE_TS_USAGER', 'ROLE_TS_PROCHE');
    return (deSonCote ? fil.nomDernierAuteur : null) ?? fil.nomAffichage;
  }

  /**
   * Un usager appelle son équipe (nature « Demande de l'usager ») : l'avis paraît où que soit l'infirmière, et
   * conduit au dossier, où l'appel se rejoint (US-633). Sur son écran, le dossier ne sonnait que s'il était ouvert.
   *
   * <p>Seuls les appels ouverts par l'usager lui-même s'annoncent ici : ceux d'une collègue ne concernent pas toute
   * l'équipe, et les annoncer à chacune ferait de chaque appel un bruit.
   */
  private annoncerUnAppel(signal: SignalPersonnel): void {
    const appel = signal.appel;
    if (signal.nature !== 'APPEL' || !appel || !this.estAAnnoncer(appel)) {
      return;
    }
    this.appelsAnnonces.add(appel.identifiant);
    this.notifications.information(
      this.t(appel.avecVideo ? 'ecran.service-messagerie.un-usager-vous-appelle-en-video'
        : 'ecran.service-messagerie.un-usager-vous-appelle'),
      appel.libelleNature,
      { chemin: `/usagers/${appel.usager}/notes-et-formulaires`, libelle: this.t('ecran.service-messagerie.ouvrir-le-dossier-pour-repondre') },
    );
  }

  /** Un appel que l'usager vient d'ouvrir, que je n'ai pas rejoint, annoncé une seule fois, et à l'équipe seule. */
  private estAAnnoncer(appel: VueAppel): boolean {
    const moi = this.contexte.utilisateur()?.identifiant ?? '';
    const deLUsagerEnAttente = appel.etat === 'OUVERT' && appel.ouvertPar === appel.usager;
    return deLUsagerEnAttente && !appel.participants.includes(moi) && !this.appelsAnnonces.has(appel.identifiant)
      && !this.contexte.possedeUnDes('ROLE_TS_USAGER', 'ROLE_TS_PROCHE');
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
