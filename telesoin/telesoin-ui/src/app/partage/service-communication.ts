import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { ContexteUtilisateur } from '../noyau/contexte-utilisateur';
import { LecturesDesMessages } from '../noyau/lectures-des-messages';
import { Page, pageVide } from './modeles-pagination';
import { PaginationServeur } from './pagination-serveur';
import { LIGNES_PAR_PAGE } from './pagination-locale';

export interface VueRappel {
  readonly occurrence: string;
  readonly parametre: string;
  readonly libelle: string;
  readonly echeance: string;
  readonly enRetard: boolean;
  readonly message: string;
}

export interface VueMessage {
  readonly identifiant: string;
  readonly auteur: string;
  /** Ce qui se lit de l'auteur; l'identifiant, lui, sert à reconnaître ses propres messages. Absent d'un serveur antérieur. */
  readonly nomAuteur?: string;
  readonly roleAuteur: 'INTERVENANT' | 'USAGER' | 'PROCHE_AIDANT' | 'PERSONNEL_MILIEU_VIE';
  readonly libelleRoleAuteur: string;
  readonly contenu: string;
  readonly envoyeA: string;
  readonly lu: boolean;
}

/** L'usager et son proche écrivent d'un côté du fil; l'équipe, le milieu de vie compris, de l'autre (US-633). */
export function duCoteDeLUsager(roleAuteur: VueMessage['roleAuteur']): boolean {
  return roleAuteur === 'USAGER' || roleAuteur === 'PROCHE_AIDANT';
}

/**
 * Rappels et messagerie d'un usager (lots D et F).
 *
 * <p>Fourni au niveau du composant, non à la racine : deux dossiers ouverts côte à côte auraient
 * sinon partagé un même fil, avec le risque d'afficher les messages d'un usager sous le nom d'un
 * autre.
 */
@Injectable()
export class ServiceCommunication {
  private readonly http = inject(HttpClient);
  private readonly lectures = inject(LecturesDesMessages);
  private readonly contexte = inject(ContexteUtilisateur);
  /** Une seule consignation à la fois : le fil relu par la première ne doit pas en relancer une seconde. */
  private lectureEnCours = false;

  private readonly usagerCourant = signal<string | null>(null);
  private readonly rappelsCourants = signal<readonly VueRappel[]>([]);
  private readonly messagesCharges = signal<readonly VueMessage[]>([]);
  private readonly dernierePage = signal<Page<VueMessage>>(pageVide<VueMessage>());
  private readonly chargementEnCours = signal(false);
  private readonly envoiEnCours = signal(false);

  readonly rappels = this.rappelsCourants.asReadonly();
  readonly messages = this.messagesCharges.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly enEnvoi = this.envoiEnCours.asReadonly();

  readonly total = computed(() => this.dernierePage().total);
  /** ADR-0205 — dix lignes par page, chaque page demandée au serveur. */
  readonly pages = new PaginationServeur(this.dernierePage.asReadonly(), (rang: number) => this.chargerLesMessages(rang));
  /** Ce qui reste à lire pour ce lecteur : les messages non lus de l'autre côté du fil, jamais les siens. */
  readonly nonLus = computed(() => this.messagesCharges().filter((message) => this.aLire(message)).length);
  readonly rappelsEnRetard = computed(
    () => this.rappelsCourants().filter((rappel) => rappel.enRetard).length,
  );

  /**
   * Ce message est-il à lire pour la personne connectée ?
   *
   * <p>Le drapeau « lu » dit que <strong>l'autre côté</strong> a lu (US-633) : le message d'une collègue n'est pas à
   * lire pour l'équipe, celui du proche ne l'est pas pour l'usager. Le serveur ignore d'ailleurs une telle lecture.
   */
  aLire(message: VueMessage): boolean {
    const lecteur = this.contexte.utilisateur()?.identifiant;
    return !message.lu && message.auteur !== lecteur
      && duCoteDeLUsager(message.roleAuteur) !== this.contexte.possedeUnDes('ROLE_TS_USAGER', 'ROLE_TS_PROCHE');
  }

  /** Message de son propre côté du fil : il porte l'accusé de lecture de l'autre côté (US-633). */
  deMonCote(message: VueMessage): boolean {
    return duCoteDeLUsager(message.roleAuteur) === this.contexte.possedeUnDes('ROLE_TS_USAGER', 'ROLE_TS_PROCHE');
  }

  async ouvrir(identifiantUsager: string): Promise<void> {
    this.usagerCourant.set(identifiantUsager);
    this.messagesCharges.set([]);
    this.dernierePage.set(pageVide<VueMessage>());
    await Promise.all([this.chargerLesRappels(), this.chargerLesMessages(0)]);
  }


  async envoyer(contenu: string): Promise<boolean> {
    const usager = this.usagerCourant();
    if (!usager || contenu.trim().length === 0) {
      return false;
    }

    this.envoiEnCours.set(true);
    try {
      await firstValueFrom(
        this.http.post(urlApi(`/api/communication/usagers/${encodeURIComponent(usager)}/messages`), {
          contenu: contenu.trim(),
        }),
      );
      await this.chargerLesMessages(0);
      return true;
    } catch {
      return false;
    } finally {
      this.envoiEnCours.set(false);
    }
  }

  async marquerLu(identifiantMessage: string): Promise<void> {
    try {
      await this.consignerLaLecture(identifiantMessage);
      await this.pages.relire();
      this.lectures.signaler();
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    }
  }

  /**
   * Les messages reçus que le fil affiche sont lus : leur lecture est consignée d'un coup, le fil relu une fois, et
   * la pastille de l'en-tête prévenue. Seuls ceux de l'autre côté du fil se lisent ({@link aLire}).
   */
  async marquerCommeLus(): Promise<void> {
    const aLire = this.messagesCharges()
      .filter((message) => this.aLire(message))
      .map((message) => message.identifiant);
    if (aLire.length === 0 || this.lectureEnCours) {
      return;
    }
    this.lectureEnCours = true;
    try {
      const consignees = await Promise.allSettled(aLire.map((identifiant) => this.consignerLaLecture(identifiant)));
      if (consignees.some((consignee) => consignee.status === 'fulfilled')) {
        await this.pages.relire();
        this.lectures.signaler();
      }
    } finally {
      this.lectureEnCours = false;
    }
  }

  private async consignerLaLecture(identifiantMessage: string): Promise<void> {
    await firstValueFrom(
      this.http.post(urlApi(`/api/communication/messages/${encodeURIComponent(identifiantMessage)}/lecture`), {}),
    );
  }

  private async chargerLesRappels(): Promise<void> {
    const usager = this.usagerCourant();
    if (!usager) {
      return;
    }
    try {
      this.rappelsCourants.set(
        await firstValueFrom(
          this.http.get<readonly VueRappel[]>(
            urlApi(`/api/communication/usagers/${encodeURIComponent(usager)}/rappels`),
          ),
        ),
      );
    } catch {
      this.rappelsCourants.set([]);
    }
  }

  private async chargerLesMessages(numeroPage: number): Promise<void> {
    const usager = this.usagerCourant();
    if (!usager) {
      return;
    }

    this.chargementEnCours.set(true);
    try {
      const parametres = new HttpParams().set('page', numeroPage).set('taille', LIGNES_PAR_PAGE);

      const page = await firstValueFrom(
        this.http.get<Page<VueMessage>>(
          urlApi(`/api/communication/usagers/${encodeURIComponent(usager)}/messages`),
          { params: parametres },
        ),
      );

      this.dernierePage.set(page);
      this.messagesCharges.set(page.elements);
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    } finally {
      this.chargementEnCours.set(false);
    }
  }
}
