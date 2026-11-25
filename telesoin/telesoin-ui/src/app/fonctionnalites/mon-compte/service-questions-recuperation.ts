import { HttpClient } from '@angular/common/http';
import { Injectable, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_QUESTIONS_RECUPERATION } from './libelles-service-questions-recuperation';

export interface EtatDesQuestions {
  readonly definies: boolean;
  readonly nombre: number;
}

export interface Redaction {
  readonly enonce: string;
  readonly reponse: string;
}

/**
 * Questions de récupération : les siennes, et rien que les siennes.
 *
 * <p>L'adresse de rédaction ne porte aucun identifiant de compte — elle ne peut désigner que celui
 * de la session. Écrire les questions de quelqu'un d'autre reviendrait à choisir le gage qu'on
 * vérifiera ensuite soi-même.
 *
 * <p>Aucune réponse n'est jamais relue : le serveur n'en conserve que l'empreinte, et rien ici ne
 * les garde après l'envoi.
 */
@Injectable({ providedIn: 'root' })
export class ServiceQuestionsDeRecuperation {
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_QUESTIONS_RECUPERATION);
  private readonly http = inject(HttpClient);

  private readonly etatCourant = signal<EtatDesQuestions | null>(null);
  private readonly echecCourant = signal<string | null>(null);
  private readonly succesCourant = signal<string | null>(null);
  private readonly enCoursCourant = signal(false);

  readonly etat = this.etatCourant.asReadonly();
  readonly echec = this.echecCourant.asReadonly();
  readonly succes = this.succesCourant.asReadonly();
  readonly enCours = this.enCoursCourant.asReadonly();

  async charger(): Promise<void> {
    this.etatCourant.set(
      await firstValueFrom(
        this.http.get<EtatDesQuestions>(urlApi('/api/questions-de-recuperation')),
      ),
    );
  }

  async definir(questions: readonly Redaction[]): Promise<boolean> {
    this.enCoursCourant.set(true);
    this.echecCourant.set(null);
    this.succesCourant.set(null);
    try {
      await firstValueFrom(
        this.http.put(urlApi('/api/questions-de-recuperation'), { questions }),
      );
      await this.charger();
      this.succesCourant.set(this.t('ecran.service-questions-recuperation.vos-questions-sont-enregistrees'));
      return true;
    } catch {
      this.echecCourant.set(
        this.t('ecran.service-questions-recuperation.redigez-trois-questions-au-moins'),
      );
      return false;
    } finally {
      this.enCoursCourant.set(false);
    }
  }

  async retirer(): Promise<void> {
    this.enCoursCourant.set(true);
    this.echecCourant.set(null);
    this.succesCourant.set(null);
    try {
      await firstValueFrom(this.http.delete(urlApi('/api/questions-de-recuperation')));
      await this.charger();
    } catch {
      this.echecCourant.set(this.t('ecran.service-questions-recuperation.l-operation-n-a-pas-abouti-reessayez'));
    } finally {
      this.enCoursCourant.set(false);
    }
  }
}
