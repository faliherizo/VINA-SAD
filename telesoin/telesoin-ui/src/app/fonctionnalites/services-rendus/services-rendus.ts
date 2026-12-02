import {
  ChangeDetectionStrategy,
  Component,
  ElementRef,
  Injector,
  afterNextRender,
  computed,
  effect,
  inject,
  input,
  signal,
  untracked,
  viewChild,
} from '@angular/core';
import { Router, RouterLink, RouterLinkActive } from '@angular/router';

import { ContexteUtilisateur } from '../../noyau/contexte-utilisateur';
import { libellesDeLEcran } from '../../noyau/libelles';
import { Notifications } from '../../noyau/notifications';
import { FacturesDesPrestataires } from '../facturation/factures-des-prestataires';
import { CorrectionsAApprouver } from './corrections-a-approuver';
import { FileDesEcarts } from './file-des-ecarts';
import { LIBELLES_DES_SERVICES_RENDUS } from './libelles-des-services-rendus';
import { OccurrenceARendreEcran } from './occurrence-a-rendre';
import { CorrectionAApprouver, ServiceServicesRendus } from './service-services-rendus';
import { SuiviDesInterventionsEcran } from './suivi-des-interventions';

/** Les vues de la page, chacune à son adresse (maquette E12 ③). */
export type VueDesServicesRendus = 'file' | 'corrections' | 'suivi' | 'factures';

/**
 * Page « Services rendus » (critères 5.6, 7.1 à 7.6 et 9.1 du Devis; US-577, maquette E12) : l'en-tête, puis quatre
 * vues à leur adresse — la file des écarts (`/services-rendus`), les corrections à approuver
 * (`/services-rendus/corrections`), le suivi des interventions (`/services-rendus/suivi-des-interventions`) et les
 * factures des prestataires (`/services-rendus/factures-des-prestataires`).
 *
 * <p>Les vues sont des liens de navigation, non un `tablist` (même choix que la page Demandes, ADR-0181 note 7); une
 * vue dont la permission manque n'est pas offerte. Dans la file, « Voir l'occurrence du … » ouvre le panneau de
 * l'occurrence choisie dans le flux — à côté du tableau au large, dessous à l'étroit, jamais par-dessus —, inscrit
 * l'occurrence dans l'adresse (`?occurrence=`) et porte le focus au titre du panneau; « Fermer » le rend au bouton
 * de la rangée d'origine.
 */
@Component({
  selector: 'ts-services-rendus',
  changeDetection: ChangeDetectionStrategy.OnPush,
  imports: [
    CorrectionsAApprouver,
    FacturesDesPrestataires,
    FileDesEcarts,
    OccurrenceARendreEcran,
    RouterLink,
    RouterLinkActive,
    SuiviDesInterventionsEcran,
  ],
  styles: `
    :host {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-4);
      min-width: 0;
    }

    .vues ul {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      margin: 0;
      padding: 0;
      list-style: none;
      border-bottom: 1px solid var(--ts-bordure);
    }

    .vues a {
      display: inline-flex;
      align-items: center;
      min-height: var(--ts-cible-min);
      padding: 0 var(--ts-espace-3);
      color: var(--ts-texte-attenue);
      text-decoration: none;
      border-bottom: 3px solid transparent;
    }

    .vues a:hover {
      color: var(--ts-texte);
      background: var(--ts-surface-survol);
    }

    /* La vue active se reconnaît à sa graisse et à son trait, non à sa seule couleur (WCAG 1.4.1). */
    .vues a.vue--active {
      color: var(--ts-accent-fort);
      font-weight: var(--ts-graisse-forte);
      border-bottom-color: var(--ts-accent);
    }

    .file-et-panneau {
      display: grid;
      grid-template-columns: minmax(0, 1fr);
      gap: var(--ts-espace-4);
      align-items: start;
    }

    @media (min-width: 80rem) {
      .file-et-panneau--ouvert {
        grid-template-columns: minmax(0, 3fr) minmax(0, 2fr);
      }
    }

    .panneau {
      display: flex;
      flex-direction: column;
      gap: var(--ts-espace-3);
      min-width: 0;
      padding: var(--ts-espace-4);
      border: 1px solid var(--ts-bordure-forte);
      border-radius: var(--ts-rayon-m);
      background: var(--ts-surface);
    }

    .panneau__entete {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
      align-items: center;
      justify-content: space-between;
    }

    .panneau__entete h2 {
      margin: 0;
    }

    .panneau__gestes {
      display: flex;
      flex-wrap: wrap;
      gap: var(--ts-espace-2);
    }

    .panneau__gestes a {
      display: inline-flex;
      align-items: center;
    }
  `,
  template: `
    <header class="ts-entete-page">
      <div class="ts-entete-page__titre">
        <h1 tabindex="-1">{{ t('ecran.services-rendus.titre') }}</h1>
        <p class="ts-entete-page__precision">{{ t('ecran.services-rendus.precision') }}</p>
      </div>
    </header>

    <p class="ts-lecteur-ecran" role="status">{{ annonce() }}</p>

    <nav class="vues" [attr.aria-label]="t('ecran.services-rendus.vues')">
      <ul>
        <li>
          <a routerLink="/services-rendus" routerLinkActive="vue--active" [routerLinkActiveOptions]="{ exact: true }" ariaCurrentWhenActive="page">{{ t('ecran.services-rendus.file') }}</a>
        </li>
        @if (peutApprouver()) {
          <li>
            <a routerLink="/services-rendus/corrections" routerLinkActive="vue--active" ariaCurrentWhenActive="page">{{ t('ecran.services-rendus.vue.corrections', { nombre: corrections().length }) }}</a>
          </li>
        }
        @if (peutSuivre()) {
          <li>
            <a routerLink="/services-rendus/suivi-des-interventions" routerLinkActive="vue--active" ariaCurrentWhenActive="page">{{ t('ecran.services-rendus.vue.suivi') }}</a>
          </li>
        }
        @if (peutRapprocher()) {
          <li>
            <a routerLink="/services-rendus/factures-des-prestataires" routerLinkActive="vue--active" ariaCurrentWhenActive="page">{{ t('ecran.services-rendus.vue.factures') }}</a>
          </li>
        }
      </ul>
    </nav>

    @switch (vue()) {
      @case ('corrections') {
        <ts-corrections-a-approuver [corrections]="corrections()" (decidee)="apresUneDecision($event)" />
      }
      @case ('suivi') {
        <ts-suivi-des-interventions [integree]="true" />
      }
      @case ('factures') {
        <ts-factures-des-prestataires [integree]="true" />
      }
      @default {
        <div class="file-et-panneau" [class.file-et-panneau--ouvert]="choisie() !== null">
          <ts-file-des-ecarts [choisie]="choisie()" (voir)="ouvrir($event)" />
          @if (choisie(); as occurrence) {
            <section class="panneau" aria-labelledby="titre-panneau-occurrence">
              <div class="panneau__entete">
                <h2 id="titre-panneau-occurrence" tabindex="-1" #titrePanneau>{{ t('ecran.services-rendus.panneau') }}</h2>
                <div class="panneau__gestes">
                  <a class="ts-bouton" routerLink="/agenda" [queryParams]="{ occurrence }">{{ t('ecran.services-rendus.ouvrir-dans-l-agenda') }}</a>
                  <button type="button" class="ts-bouton ts-bouton--discret" [attr.aria-label]="t('ecran.services-rendus.fermer-le-panneau')" (click)="fermer()">
                    {{ t('ecran.services-rendus.fermer') }}
                  </button>
                </div>
              </div>
              <ts-occurrence-a-rendre [occurrence]="occurrence" [integree]="true" (modifiee)="apresUnGeste()" />
            </section>
          }
        </div>
      }
    }
  `,
})
export class ServicesRendus {
  protected readonly t = libellesDeLEcran(LIBELLES_DES_SERVICES_RENDUS);
  private readonly service = inject(ServiceServicesRendus);
  private readonly contexte = inject(ContexteUtilisateur);
  private readonly notifications = inject(Notifications);
  private readonly routeur = inject(Router);
  private readonly injecteur = inject(Injector);
  private readonly hote = inject<ElementRef<HTMLElement>>(ElementRef);

  /** La vue affichée, alimentée par les données de la route (`withComponentInputBinding()`). */
  readonly vue = input<VueDesServicesRendus>('file');
  /** L'occurrence nommée par l'adresse (`?occurrence=`) : un lien gardé, une correction, un avis. */
  readonly occurrence = input<string | undefined>(undefined);

  protected readonly choisie = signal<string | null>(null);
  protected readonly corrections = signal<readonly CorrectionAApprouver[]>([]);
  protected readonly annonce = signal('');
  private readonly titrePanneau = viewChild<ElementRef<HTMLElement>>('titrePanneau');
  private readonly file = viewChild(FileDesEcarts);

  protected readonly peutApprouver = computed(() =>
    this.contexte.possedeLaPermission('services-rendus.corrections.approuver', 'ROLE_TS_PILOTAGE'),
  );
  protected readonly peutSuivre = computed(() =>
    this.contexte.possedeLaPermission('services-rendus.interventions.suivre', 'ROLE_TS_PILOTAGE'),
  );
  protected readonly peutRapprocher = computed(() =>
    this.contexte.possedeLaPermission('facturation.factures.rapprocher', 'ROLE_TS_PILOTAGE'),
  );

  constructor() {
    effect(() => {
      const demandee = this.occurrence() ?? null;
      untracked(() => {
        if (demandee !== this.choisie()) {
          this.choisie.set(demandee);
          if (demandee) this.focaliserLePanneau();
        }
      });
    });
    void this.chargerLesCorrections();
  }

  /** « Voir l'occurrence du … » : le panneau s'ouvre, l'adresse la nomme, le focus va à son titre. */
  protected ouvrir(occurrence: string): void {
    this.choisie.set(occurrence);
    this.inscrireDansLAdresse(occurrence);
    this.focaliserLePanneau();
  }

  /** Ferme le panneau et rend le focus au bouton de la rangée d'origine, ou au titre de la page. */
  protected fermer(): void {
    const fermee = this.choisie();
    this.choisie.set(null);
    this.inscrireDansLAdresse(null);
    afterNextRender(() => {
      const racine = this.hote.nativeElement;
      const bouton = fermee ? racine.querySelector<HTMLElement>(`[data-occurrence="${CSS.escape(fermee)}"]`) : null;
      (bouton ?? racine.querySelector<HTMLElement>('h1'))?.focus();
    }, { injector: this.injecteur });
  }

  /** Un service confirmé, corrigé ou tranché dans le panneau : la file et les corrections se relisent. */
  protected async apresUnGeste(): Promise<void> {
    await Promise.all([this.file()?.lire(), this.chargerLesCorrections()]);
  }

  protected async apresUneDecision(message: string): Promise<void> {
    this.notifications.succes(message);
    this.annonce.set(message);
    await this.chargerLesCorrections();
  }

  private inscrireDansLAdresse(occurrence: string | null): void {
    void this.routeur.navigate(['/services-rendus'], { queryParams: occurrence ? { occurrence } : {}, replaceUrl: true });
  }

  private focaliserLePanneau(): void {
    afterNextRender(() => this.titrePanneau()?.nativeElement.focus(), { injector: this.injecteur });
  }

  private async chargerLesCorrections(): Promise<void> {
    if (!this.peutApprouver()) {
      return;
    }
    try {
      this.corrections.set(await this.service.corrections());
    } catch {
      this.corrections.set([]);
    }
  }
}
