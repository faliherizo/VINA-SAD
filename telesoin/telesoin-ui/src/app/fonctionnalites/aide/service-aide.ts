import { HttpClient, HttpErrorResponse } from '@angular/common/http';
import { Injectable, computed, inject, signal } from '@angular/core';
import { firstValueFrom } from 'rxjs';

import { urlApi } from '../../noyau/configuration';
import { ContexteUtilisateur, Role } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { LIBELLES_SERVICE_AIDE } from './libelles-service-aide';

/**
 * Une section du mode d'emploi, telle que le serveur la publie (FONC-S10).
 *
 * <p>Le serveur ne sert que les sections des modules actifs de l'établissement et des écrans que la
 * personne peut ouvrir : l'interface n'a pas à refaire ce filtre, seulement à classer.
 */
export interface SectionDAide {
  readonly titre: string;
  readonly pourQui: string;
  readonly roles: readonly Role[];
  readonly contenu: string;
  /** Module documenté. */
  readonly module: string;
  /** Surface de l'écran documenté ; absente pour un parcours ou une question courante. */
  readonly surface: 'WEB' | 'MOBILE' | null;
  /** Chemin web ou onglet mobile documenté ; absent pour un parcours ou une question courante. */
  readonly ecran: string | null;
  /**
   * Langue du texte servi (critère 1.2, ADR-0122) : celle que l'interface a demandée, ou le français pour une page
   * qui n'est pas traduite.
   */
  readonly langue: string;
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
  private readonly t = libellesDeLEcran(LIBELLES_SERVICE_AIDE);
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

  /** Parcours et questions courantes : ce qui ne documente pas un écran précis. */
  private readonly horsEcrans = computed(() =>
    this.sectionsLues().filter((section) => section.ecran === null),
  );

  /** Le guide de son propre métier, en premier — c'est celui qu'on est venu chercher. */
  readonly sectionsDuMetier = computed(() =>
    this.horsEcrans().filter(
      (section) => section.roles.length > 0 && this.contexte.possedeUnDes(...section.roles),
    ),
  );

  readonly autresSections = computed(() =>
    this.horsEcrans().filter(
      (section) => section.roles.length > 0 && !this.contexte.possedeUnDes(...section.roles),
    ),
  );

  /** Les questions courantes ne portent aucun rôle : elles valent pour tout le monde. */
  readonly questionsCourantes = computed(() =>
    this.horsEcrans().filter((section) => section.roles.length === 0),
  );

  /** Une section par écran web ouvert à la personne, dans l'ordre du plan de navigation. */
  readonly ecransWeb = computed(() =>
    this.sectionsLues().filter((section) => section.surface === 'WEB'),
  );

  /** La section d'un écran web, pour l'aide contextuelle ; absente s'il n'est pas documenté. */
  sectionDeLEcran(chemin: string | undefined): SectionDAide | undefined {
    return this.ecransWeb().find((section) => section.ecran === chemin);
  }

  /** Lit le mode d'emploi dans la langue de l'interface, jointe à la requête (`Accept-Language`, ADR-0121). */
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
        this.t(tropLongue ? 'ecran.service-aide.votre-question-est-trop-longue-reformulez' : 'ecran.service-aide.le-guide-ne-repond-pas-en-ce-moment-le-mode'),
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
