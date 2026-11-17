import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';

/** Une section du mode d'emploi, telle que le serveur la publie. */
export interface SectionDAide {
  readonly titre: string;
  readonly pourQui: string;
  readonly roles: readonly Role[];
  readonly contenu: string;
}

/** Ce que le guide rend. Trois issues, dont une qui refuse. */
export interface ReponseDUsage {
  readonly texte: string;
  readonly sources: readonly string[];
  readonly issue: 'EXPLIQUEE' | 'INTROUVABLE' | 'HORS_SUJET_CLINIQUE';
  readonly signature: string;
}

/**
 * Mode d'emploi et guide d'usage.
 *
 * <p>Le corpus vient du serveur, et non plus du composant qui l'affiche. Tant que seul l'écran le
 * lisait, l'avoir ici tenait ; dès qu'un guide automatisé a dû répondre à partir de lui, deux
 * corpus se seraient formés — celui qu'on lit et celui qui répond. Rien n'aurait signalé leur
 * divergence, sinon un guide affirmant des choses que l'aide ne dit plus.
 */
@Injectable({ providedIn: 'root' })
export class ServiceAide {
  private readonly http = inject(HttpClient);
  private readonly contexte = inject(ContexteUtilisateur);

  private readonly sectionsLues = signal<readonly SectionDAide[]>([]);
  private readonly reponseCourante = signal<ReponseDUsage | null>(null);
  private readonly interrogationEnCours = signal(false);
  private readonly echecCourant = signal<string | null>(null);

  readonly sections = this.sectionsLues.asReadonly();
  readonly reponse = this.reponseCourante.asReadonly();
  readonly enCours = this.interrogationEnCours.asReadonly();
  readonly echec = this.echecCourant.asReadonly();

  /** Le guide de son propre métier, en premier — c'est celui qu'on est venu chercher. */
  readonly sectionsDuMetier = computed(() =>
    this.sectionsLues().filter(
      (section) => section.roles.length > 0 && this.contexte.possedeUnDes(...section.roles),
    ),
  );

  readonly autresSections = computed(() =>
    this.sectionsLues().filter(
      (section) => section.roles.length > 0 && !this.contexte.possedeUnDes(...section.roles),
    ),
  );

  /** Les questions courantes ne portent aucun rôle : elles valent pour tout le monde. */
  readonly questionsCourantes = computed(() =>
    this.sectionsLues().filter((section) => section.roles.length === 0),
  );

  async charger(): Promise<void> {
    this.sectionsLues.set(
      await firstValueFrom(this.http.get<SectionDAide[]>(urlApi('/api/aide'))),
    );
  }

  async poser(question: string): Promise<void> {
    this.interrogationEnCours.set(true);
    this.echecCourant.set(null);
    this.reponseCourante.set(null);
    try {
      this.reponseCourante.set(
        await firstValueFrom(
          this.http.post<ReponseDUsage>(urlApi('/api/aide/questions'), {
            question: question.trim(),
          }),
        ),
      );
    } catch (erreur) {
      /*
       * Le guide qui ne répond pas ne laisse personne sans issue : le mode d'emploi reste sous les
       * yeux, juste en dessous. C'est la différence avec l'assistant du domicile, où l'issue était
       * d'écrire à l'équipe.
       */
      const tropLongue = erreur instanceof HttpErrorResponse && erreur.status === 400;
      this.echecCourant.set(
        tropLongue
          ? 'Votre question est trop longue. Reformulez-la en une phrase.'
          : 'Le guide ne répond pas en ce moment. Le mode d’emploi ci-dessous reste consultable.',
      );
    } finally {
      this.interrogationEnCours.set(false);
    }
  }

  oublier(): void {
    this.reponseCourante.set(null);
    this.echecCourant.set(null);
  }
}
