import { HttpClient, HttpContext, HttpParams } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { SANS_ANNONCE } from '../../noyau/sans-annonce';
import { NotificationsPoussees } from '../../partage/notifications-poussees';
import type { VueChangement } from '../interfaces/service-interfaces';
import type { Portail } from '../partenaires/service-partenaires';
import type { AvisDAffectation } from '../planification/avis-d-affectation';
import type { CorrectionAApprouver } from '../services-rendus/service-services-rendus';
import { ServiceTaches } from '../taches/service-taches';
import { AvisReuni, LecturesDAvis, composerLesAvis } from './composer-les-avis';
import { SourcesDAvis } from './offre-des-messages';

/** Les sources qu'on relit au serveur; les notifications poussées arrivent déjà par la coquille. */
export type SourceLue = Exclude<keyof SourcesDAvis, 'notifications'>;

const AVIS_D_AFFECTATION = '/api/planification/mes-avis-d-affectation';

/**
 * Les avis réunis de la personne connectée (US-580, maquette E16 ⑤; Q-E16-1) : cinq lectures existantes, faites
 * en parallèle, chacune seulement si sa source est offerte, et la file des notifications poussées que la coquille
 * reçoit déjà. Aucune adresse nouvelle.
 *
 * <p>Une lecture en panne n'annonce rien (`SANS_ANNONCE`) : la vue dit elle-même quelles sources n'ont pu être
 * lues, et une source muette ne couvre pas l'écran de messages d'erreur pour une colonne d'avis.
 */
@Injectable({ providedIn: 'root' })
export class ServiceDesAvis {
  private readonly http = inject(HttpClient);
  private readonly taches = inject(ServiceTaches);
  private readonly notifications = inject(NotificationsPoussees);

  private readonly lectures = signal<LecturesDAvis>({});
  private readonly notificationsOffertes = signal(false);
  private readonly lectureEnCours = signal(false);
  private readonly pannes = signal<readonly SourceLue[]>([]);

  readonly enLecture = this.lectureEnCours.asReadonly();
  /** Les sources qui n'ont pu être lues à la dernière lecture. */
  readonly enPanne = this.pannes.asReadonly();

  readonly avis = computed<readonly AvisReuni[]>(() =>
    composerLesAvis({
      ...this.lectures(),
      taches: this.lectures().taches === undefined ? undefined : this.taches.compteurs(),
      notifications: this.notificationsOffertes() ? this.notifications.visibles() : [],
    }),
  );

  /** Ce qui demande un geste : le nombre de la vue « Avis ». */
  readonly aTraiter = computed(() => this.avis().filter((un) => un.actionRequise).length);

  /** Relit chaque source offerte; les autres sont oubliées. */
  async relire(sources: SourcesDAvis): Promise<void> {
    this.notificationsOffertes.set(sources.notifications);
    this.lectureEnCours.set(true);
    const pannes: SourceLue[] = [];
    const lire = async <T>(source: SourceLue, lecture: () => Promise<T>): Promise<T | undefined> => {
      if (!sources[source]) {
        return undefined;
      }
      try {
        return await lecture();
      } catch {
        pannes.push(source);
        return undefined;
      }
    };
    const [affectations, changements, corrections, portail] = await Promise.all([
      lire('affectations', () => this.lire<AvisDAffectation[]>(AVIS_D_AFFECTATION)),
      lire('changements', () =>
        this.lire<VueChangement[]>('/api/interfaces/changements-de-situation', new HttpParams().set('aDecider', true))),
      lire('corrections', () => this.lire<CorrectionAApprouver[]>('/api/services-rendus/corrections')),
      lire('portail', async () => (await this.lire<Portail>('/api/portail-partenaire')).avis),
      lire('taches', () => this.taches.rafraichirLesCompteurs()),
    ]);
    this.lectures.set({ affectations, changements, corrections, portail, taches: sources.taches ? null : undefined });
    this.pannes.set(pannes);
    this.lectureEnCours.set(false);
  }

  /** Prend connaissance d'un avis d'affectation (critère 6.5); le refus remonte à l'appelant, annoncé par l'intercepteur. */
  async prendreConnaissance(identifiant: string): Promise<void> {
    const mis = await firstValueFrom(this.http.post<AvisDAffectation>(
      urlApi(`${AVIS_D_AFFECTATION}/${encodeURIComponent(identifiant)}/prise-de-connaissance`), {}));
    this.lectures.update((lues) => ({
      ...lues,
      affectations: lues.affectations?.map((un) => (un.identifiant === mis.identifiant ? mis : un)),
    }));
  }

  private lire<T>(adresse: string, params = new HttpParams()): Promise<T> {
    return firstValueFrom(this.http.get<T>(urlApi(adresse), {
      params, context: new HttpContext().set(SANS_ANNONCE, true),
    }));
  }
}
