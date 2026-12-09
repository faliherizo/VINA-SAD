import { HttpClient, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../noyau/configuration';
import { Page, accumuler, aUnePageSuivante, pageVide } from './modeles-pagination';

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

/** Le fil est court et récent : vingt messages suffisent à situer un échange. */
const TAILLE_DU_FIL = 20;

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
  readonly nombreCharges = computed(() => this.messagesCharges().length);
  readonly resteACharger = computed(() => aUnePageSuivante(this.dernierePage()));
  readonly nonLus = computed(() => this.messagesCharges().filter((message) => !message.lu).length);
  readonly rappelsEnRetard = computed(
    () => this.rappelsCourants().filter((rappel) => rappel.enRetard).length,
  );

  async ouvrir(identifiantUsager: string): Promise<void> {
    this.usagerCourant.set(identifiantUsager);
    this.messagesCharges.set([]);
    this.dernierePage.set(pageVide<VueMessage>());
    await Promise.all([this.chargerLesRappels(), this.chargerLesMessages(0)]);
  }

  async chargerLaSuite(): Promise<void> {
    if (!this.resteACharger() || this.chargementEnCours()) {
      return;
    }
    await this.chargerLesMessages(this.dernierePage().numeroPage + 1);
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
      await firstValueFrom(
        this.http.post(
          urlApi(`/api/communication/messages/${encodeURIComponent(identifiantMessage)}/lecture`),
          {},
        ),
      );
      await this.chargerLesMessages(0);
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    }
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
      const parametres = new HttpParams().set('page', numeroPage).set('taille', TAILLE_DU_FIL);

      const page = await firstValueFrom(
        this.http.get<Page<VueMessage>>(
          urlApi(`/api/communication/usagers/${encodeURIComponent(usager)}/messages`),
          { params: parametres },
        ),
      );

      this.dernierePage.set(page);
      this.messagesCharges.update((dejaCharges) => accumuler(dejaCharges, page));
    } catch {
      // L'intercepteur d'erreurs a déjà informé l'utilisateur.
    } finally {
      this.chargementEnCours.set(false);
    }
  }
}
