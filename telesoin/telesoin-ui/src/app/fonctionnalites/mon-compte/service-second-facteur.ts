import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_SECOND_FACTEUR } from './libelles-service-second-facteur';

export interface EtatDuFacteur {
  readonly configure: boolean;
  readonly actif: boolean;
  readonly codesDeSecoursRestants: number;
}

/** Ce que rend l'amorce : le secret, et l'adresse que lit une application d'authentification. */
export interface Amorce {
  readonly secret: string;
  readonly adresseOtpauth: string;
}

/**
 * Second facteur du compte : l'inscrire, le confirmer, le retirer.
 *
 * <p>Le secret n'est rendu qu'une fois, à l'amorce, et n'est jamais relu ensuite : le relire
 * reviendrait à distribuer la clef du facteur à quiconque emprunte une session ouverte — un poste
 * laissé déverrouillé suffirait. Il n'est donc pas conservé côté écran au-delà de l'inscription en
 * cours.
 */
@Injectable({ providedIn: 'root' })
export class ServiceSecondFacteur {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_SECOND_FACTEUR);
  private readonly http = inject(HttpClient);

  private readonly etatCourant = signal<EtatDuFacteur | null>(null);
  private readonly amorceCourante = signal<Amorce | null>(null);
  private readonly codesRemis = signal<readonly string[] | null>(null);
  private readonly echecCourant = signal<string | null>(null);
  private readonly enCoursCourant = signal(false);

  readonly etat = this.etatCourant.asReadonly();
  readonly amorce = this.amorceCourante.asReadonly();
  readonly codesDeSecours = this.codesRemis.asReadonly();
  readonly echec = this.echecCourant.asReadonly();
  readonly enCours = this.enCoursCourant.asReadonly();

  async charger(): Promise<void> {
    this.etatCourant.set(
      await firstValueFrom(this.http.get<EtatDuFacteur>(urlApi('/api/second-facteur'))),
    );
  }

  async amorcer(): Promise<void> {
    await this.tenter(async () => {
      this.codesRemis.set(null);
      this.amorceCourante.set(
        await firstValueFrom(this.http.post<Amorce>(urlApi('/api/second-facteur'), {})),
      );
    });
  }

  async confirmer(code: string): Promise<void> {
    await this.tenter(async () => {
      this.codesRemis.set(
        await firstValueFrom(
          this.http.post<string[]>(urlApi('/api/second-facteur/confirmation'), {
            code: code.trim(),
          }),
        ),
      );
      // Le secret disparaît de l'écran dès qu'il est confirmé : il a fait son office.
      this.amorceCourante.set(null);
      await this.charger();
    }, this.t('ecran.service-second-facteur.ce-code-ne-correspond-pas-verifiez-l-heure'));
  }

  async renouvelerLesCodesDeSecours(): Promise<void> {
    await this.tenter(async () => {
      this.codesRemis.set(
        await firstValueFrom(
          this.http.post<string[]>(urlApi('/api/second-facteur/codes-de-secours'), {}),
        ),
      );
      await this.charger();
    });
  }

  async retirer(): Promise<void> {
    await this.tenter(async () => {
      await firstValueFrom(this.http.delete(urlApi('/api/second-facteur')));
      this.amorceCourante.set(null);
      this.codesRemis.set(null);
      await this.charger();
    });
  }

  /** Les codes ne se relisent pas : une fois refermés, seul un renouvellement en rend d'autres. */
  oublierLesCodes(): void {
    this.codesRemis.set(null);
  }

  /**
   * @param messageDuRefus message d'un refus métier (422) — un code qui ne correspond pas. Toute autre erreur
   *                       (session expirée, panne) dit seulement que l'opération n'a pas abouti : l'attribuer au code
   *                       ferait chercher la faute au mauvais endroit.
   */
  private async tenter(action: () => Promise<void>, messageDuRefus?: string): Promise<void> {
    this.enCoursCourant.set(true);
    this.echecCourant.set(null);
    try {
      await action();
    } catch (echec) {
      const refusMetier = echec instanceof HttpErrorResponse && echec.status === 422;
      this.echecCourant.set(
        refusMetier && messageDuRefus
          ? messageDuRefus
          : this.t('ecran.service-second-facteur.l-operation-n-a-pas-abouti-reessayez'),
      );
    } finally {
      this.enCoursCourant.set(false);
    }
  }
}
