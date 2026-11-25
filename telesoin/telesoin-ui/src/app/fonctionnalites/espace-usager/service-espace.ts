import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { Notifications } from '../../noyau/notifications';
import { Parametre } from '../../partage/modeles';
import { Espace } from '../../partage/modeles-espace';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_ESPACE } from './libelles-service-espace';

/** Chargement et alimentation de l'espace d'un usager. */
@Injectable({ providedIn: 'root' })
export class ServiceEspace {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_ESPACE);
  private readonly http = inject(HttpClient);
  private readonly notifications = inject(Notifications);

  private readonly espaceCourant = signal<Espace | null>(null);
  private readonly chargementEnCours = signal(false);
  private readonly envoiEnCours = signal(false);
  private readonly indisponible = signal(false);
  private readonly nonAutorise = signal(false);

  readonly espace = this.espaceCourant.asReadonly();
  readonly enChargement = this.chargementEnCours.asReadonly();
  readonly enEnvoi = this.envoiEnCours.asReadonly();
  readonly estIndisponible = this.indisponible.asReadonly();

  /**
   * Le dossier existe, mais cette personne n'y a pas accès.
   *
   * <p>Distinct de l'indisponibilité, et la distinction se voit à l'écran : un service en panne
   * s'attend, un dossier qu'on n'accompagne pas ne s'attendra jamais. Les confondre fait patienter
   * devant un écran qui ne changera pas.
   */
  readonly estNonAutorise = this.nonAutorise.asReadonly();

  async charger(identifiantUsager: string): Promise<void> {
    this.chargementEnCours.set(true);
    this.indisponible.set(false);
    this.nonAutorise.set(false);
    try {
      this.espaceCourant.set(
        await firstValueFrom(this.http.get<Espace>(urlApi(`/api/espace-usager/${identifiantUsager}`))),
      );
    } catch (erreur) {
      /*
       * Un refus d'accès n'est pas une panne, et l'écran doit le dire autrement.
       *
       * Arriver sur le dossier de quelqu'un qu'on n'accompagne pas — par une adresse conservée, un
       * lien reçu, un signet — produisait un bandeau rouge « Accès refusé » et un écran vide. On y
       * lit une application cassée, non une portée d'accès. Le cas est d'autant plus courant chez
       * le personnel d'un milieu de vie, dont la liste de résidents change.
       */
      this.espaceCourant.set(null);
      const refuse = erreur instanceof HttpErrorResponse
        && (erreur.status === 403 || erreur.status === 404);
      this.nonAutorise.set(refuse);
      this.indisponible.set(!refuse);
    } finally {
      this.chargementEnCours.set(false);
    }
  }

  async transmettreUneMesure(
    identifiantUsager: string,
    parametre: Parametre,
    valeur: number,
  ): Promise<boolean> {
    return this.envoyer(
      `/api/espace-usager/${identifiantUsager}/mesures`,
      { parametre, valeur },
      identifiantUsager,
      this.t('ecran.service-espace.merci-votre-mesure-est-transmise'),
    );
  }

  async transmettreUnQuestionnaire(
    identifiantUsager: string,
    codeQuestionnaire: string,
    reponses: Record<string, string>,
  ): Promise<boolean> {
    return this.envoyer(
      `/api/espace-usager/${identifiantUsager}/questionnaires/${codeQuestionnaire}`,
      { reponses },
      identifiantUsager,
      this.t('ecran.service-espace.merci-vos-reponses-sont-transmises'),
    );
  }

  private async envoyer(
    chemin: string,
    corps: unknown,
    identifiantUsager: string,
    confirmation: string,
  ): Promise<boolean> {
    this.envoiEnCours.set(true);
    try {
      await firstValueFrom(this.http.post(urlApi(chemin), corps));
      this.notifications.succes(confirmation);
      await this.charger(identifiantUsager);
      return true;
    } catch {
      // L'intercepteur d'erreurs a déjà présenté un message ; on rend la main sans vider l'écran.
      return false;
    } finally {
      this.envoiEnCours.set(false);
    }
  }
}
